package com.embertrain.repository;

import com.embertrain.entity.GameRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface GameRunRepository extends JpaRepository<GameRun, String> {
    Optional<GameRun> findFirstByPlayerIdAndStatusOrderByCreatedAtDesc(String playerId, String status);
}
