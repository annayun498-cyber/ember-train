package com.embertrain.integration;

import com.embertrain.dto.ApiDtos.ActionRequest;
import com.embertrain.entity.IdempotencyRecord;
import com.embertrain.entity.PlayerAccount;
import com.embertrain.repository.IdempotencyRecordRepository;
import com.embertrain.repository.PlayerAccountRepository;
import com.embertrain.service.RunService;
import com.embertrain.service.cache.ActiveRunCache;
import com.embertrain.service.cache.IdempotencyCleanupTask;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full-stack Spring Boot MockMvc integration & multi-threaded concurrency tests.
 * Verifies:
 *  1) End-to-end REST flow + breakpoint resume (GET /api/runs/{id})
 *  2) X-Idempotency-Key deduplication on card pack purchase
 *  3) actionSeq strict ordering rejection on duplicate actions
 *  4) Multi-threaded concurrent supply spending protected by @Version optimistic lock (never goes negative)
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:ember_it_db;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "ember.redis.enabled=false"
})
class GameApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IdempotencyRecordRepository idemRepo;

    @Autowired
    private IdempotencyCleanupTask cleanupTask;

    @Autowired
    private PlayerAccountRepository playerRepo;

    @Autowired
    private RunService runService;

    @Autowired
    private ActiveRunCache activeRunCache;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private JsonNode createGuest(String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/guest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("nickname", name))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    @Test
    void testEndToEndRunFlowAndBreakpointResume() throws Exception {
        JsonNode guest = createGuest("IntegrationTester");
        String token = guest.get("token").asText();
        assertEquals(3, guest.get("supplies").asInt());

        // Start a deterministic run
        MvcResult startRes = mockMvc.perform(post("/api/runs")
                        .header("X-Player-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seed\": 777777}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionSeq").value(0))
                .andExpect(jsonPath("$.state.battle.hand.length()").value(5))
                .andReturn();
        JsonNode runNode = objectMapper.readTree(startRes.getResponse().getContentAsString());
        String runId = runNode.get("runId").asText();

        // End turn with expectedSeq=0 -> succeeds, actionSeq becomes 1
        mockMvc.perform(post("/api/runs/" + runId + "/actions")
                        .header("X-Player-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": \"END_TURN\", \"expectedSeq\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionSeq").value(1))
                .andExpect(jsonPath("$.state.battle.turn").value(2));

        // Duplicate stale expectedSeq=0 must be rejected with 409 Conflict
        mockMvc.perform(post("/api/runs/" + runId + "/actions")
                        .header("X-Player-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": \"END_TURN\", \"expectedSeq\": 0}"))
                .andExpect(status().isConflict());

        // Breakpoint resume via GET /api/runs/{runId}
        mockMvc.perform(get("/api/runs/" + runId)
                        .header("X-Player-Token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionSeq").value(1))
                .andExpect(jsonPath("$.state.battle.turn").value(2));
    }

    @Test
    void testIdempotencyKeyPreventsDoublePackCharge() throws Exception {
        JsonNode guest = createGuest("IdemTester");
        String token = guest.get("token").asText();
        String idemKey = "pack_idem_" + UUID.randomUUID();

        // First call: deducts 3 supplies (3 -> 0) and unlocks 1 card
        MvcResult first = mockMvc.perform(post("/api/garage/packs/open")
                        .header("X-Player-Token", token)
                        .header("X-Idempotency-Key", idemKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supplies").value(0))
                .andReturn();
        JsonNode firstBody = objectMapper.readTree(first.getResponse().getContentAsString());
        String unlockedCard = firstBody.get("unlockedCardId").asText();

        // Replay exact same request with same Idempotency-Key -> returns cached result, does NOT error or double-charge
        MvcResult second = mockMvc.perform(post("/api/garage/packs/open")
                        .header("X-Player-Token", token)
                        .header("X-Idempotency-Key", idemKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supplies").value(0))
                .andReturn();
        JsonNode secondBody = objectMapper.readTree(second.getResponse().getContentAsString());
        assertEquals(unlockedCard, secondBody.get("unlockedCardId").asText());
    }

    @Test
    void testConcurrentModuleUnlocksProtectedByOptimisticLock() throws Exception {
        JsonNode guest = createGuest("ConcurrencyTester");
        String token = guest.get("token").asText(); // Starts with 3 supplies (enough for at most 1 module unlock)

        int threads = 5;
        String[] modules = {"reinforced_hull", "pressurized_car", "condenser_car", "reinforced_hull", "pressurized_car"};
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final String modId = modules[i];
            final String uniqueKey = "conc_" + i + "_" + UUID.randomUUID();
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    MvcResult r = mockMvc.perform(post("/api/garage/modules/" + modId + "/upgrade")
                                    .header("X-Player-Token", token)
                                    .header("X-Idempotency-Key", uniqueKey))
                            .andReturn();
                    int code = r.getResponse().getStatus();
                    if (code == 200) {
                        successCount.incrementAndGet();
                    } else if (code == 409) {
                        conflictCount.incrementAndGet();
                    } else {
                        fail("Unexpected HTTP status under concurrency: " + code + " body=" + r.getResponse().getContentAsString());
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }
        pool.shutdown();

        // Exactly 1 thread must succeed; the other 4 must be rejected with 409 Conflict
        assertEquals(1, successCount.get(), "Exactly 1 concurrent unlock should succeed with 3 supplies");
        assertEquals(threads - 1, conflictCount.get(), "Remaining concurrent requests should fail with 409 Conflict");

        // Verify persisted supplies is strictly 0 (never negative)
        mockMvc.perform(get("/api/garage").header("X-Player-Token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supplies").value(0));
    }

    @Test
    void testDtoValidationRejectsInvalidInputsWith400() throws Exception {
        JsonNode guest = createGuest("ValidTester");
        String token = guest.get("token").asText();

        // Negative seed must fail @Valid @Min(1)
        mockMvc.perform(post("/api/runs")
                        .header("X-Player-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seed\": -5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());

        // Blank action type must fail @Valid @NotBlank
        mockMvc.perform(post("/api/runs/run_fake/actions")
                        .header("X-Player-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void testIdempotencyCleanupPurgesExpiredRecordsOnly() {
        IdempotencyRecord oldRec = new IdempotencyRecord();
        oldRec.setIdempotencyKey("expired_" + UUID.randomUUID());
        oldRec.setPlayerId("p_test");
        oldRec.setResponseJson("{}");
        oldRec.setCreatedAt(Instant.now().minus(48, ChronoUnit.HOURS));
        idemRepo.save(oldRec);

        IdempotencyRecord freshRec = new IdempotencyRecord();
        freshRec.setIdempotencyKey("fresh_" + UUID.randomUUID());
        freshRec.setPlayerId("p_test");
        freshRec.setResponseJson("{}");
        freshRec.setCreatedAt(Instant.now());
        idemRepo.save(freshRec);

        cleanupTask.purgeExpired();

        assertFalse(idemRepo.existsById(oldRec.getIdempotencyKey()));
        assertTrue(idemRepo.existsById(freshRec.getIdempotencyKey()));
    }

    @Test
    void testTransactionRollbackDoesNotPolluteActiveRunCache() throws Exception {
        JsonNode guest = createGuest("RollbackCacheTester");
        String token = guest.get("token").asText();
        String playerId = guest.get("playerId").asText();

        MvcResult startRes = mockMvc.perform(post("/api/runs")
                        .header("X-Player-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seed\": 654321}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionSeq").value(0))
                .andExpect(jsonPath("$.state.battle.turn").value(1))
                .andReturn();
        String runId = objectMapper.readTree(startRes.getResponse().getContentAsString()).get("runId").asText();

        // Confirm committed run is cached at turn 1
        String cachedBefore = activeRunCache.get(runId).orElseThrow();
        assertEquals(1, objectMapper.readTree(cachedBefore).get("battle").get("turn").asInt());

        // Execute END_TURN inside a transaction that rolls back -> afterCommit must NOT overwrite cache
        PlayerAccount acc = playerRepo.findById(playerId).orElseThrow();
        transactionTemplate.executeWithoutResult(status -> {
            runService.applyAction(acc, runId, new ActionRequest("END_TURN", 0, null, null, null, null));
            status.setRollbackOnly();
        });

        // Cache must still hold turn 1 (unpolluted by rolled-back turn 2 state)
        String cachedAfter = activeRunCache.get(runId).orElseThrow();
        assertEquals(1, objectMapper.readTree(cachedAfter).get("battle").get("turn").asInt());

        // GET /api/runs/{runId} must also return pre-rollback state (actionSeq=0, turn=1)
        mockMvc.perform(get("/api/runs/" + runId).header("X-Player-Token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionSeq").value(0))
                .andExpect(jsonPath("$.state.battle.turn").value(1));
    }
}
