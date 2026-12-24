# 《余烬列车》Ember Train v2 — Vue 3 + TypeScript + Spring Boot 全栈卡牌策略应用

> 面向前后端软件工程岗位的全栈作品集项目：服务端权威确定性状态机 + `@Valid` DTO 校验 + `@Version` 乐观锁与 Redis `SET NX EX` 幂等防重 + 定时过期清扫 + 纯函数悬停沙盒预演 + 2.5D Canvas 粒子动态渲染。

---

## 系统架构

```mermaid
flowchart LR
    subgraph FE["Frontend (Vue 3 + TS + Pinia + Canvas)"]
        UI["Title / Garage / Battle / Stats UI"]
        DRY["preview.ts\n纯函数本地 Dry-Run 悬停预演"]
        FX["Canvas 2.5D 视差 / 粒子 / 光束"]
        UI --> DRY
        UI --> FX
    end

    subgraph BE["Backend (Spring Boot 3.4 + Java 21)"]
        API["GameController\n(@Valid DTO + 统一异常处理)"]
        AUTH["PlayerAuthService\n(X-Player-Token 鉴权)"]
        GARAGE["GarageService\n(@Transactional + @Version + 幂等)"]
        RUN["RunService\n(actionSeq 防乱序 + 断点续玩)"]
        ENG["CombatEngine + SeededRng\n(确定性状态机 / Mulberry32)"]
        STATS["StatsService\n(全量聚合 + 近 12 局明细)"]
        CLEAN["IdempotencyCleanupTask\n(@Scheduled 24h 过期清扫)"]
        API --> AUTH
        API --> GARAGE
        API --> RUN
        API --> STATS
        RUN --> ENG
    end

    subgraph DATA["Storage & Cache"]
        DB[("MySQL 8 / H2\nplayer_accounts · game_runs\nrun_action_logs · run_telemetry\nidempotency_records")]
        REDIS[("Redis 7\nSET NX EX 幂等锁\nActiveRunCache (TTL 30m)")]
    end

    UI -- "HTTP /api/** (Nginx / Vite Proxy)" --> API
    GARAGE --> DB
    GARAGE --> REDIS
    RUN --> DB
    RUN --> REDIS
    STATS --> DB
    CLEAN --> DB
```

---

## 核心工程亮点

1. **服务端权威确定性状态机**：`CombatEngine` 与 `SeededRng`（Mulberry32）完全脱离框架封装，所有出牌、伤害结算与奖励生成均在服务端执行；客户端仅传意图参数（不接收 `hp`/`damage`/`cardId`），带 `actionSeq` 校验防并发乱序，并记录 `run_action_logs` 支持刷新断点续玩与同种子复现。
2. **事务一致性、乐观锁与防回滚脏缓存**：车库开包与模块升级采用 `@Transactional` + `PlayerAccount(@Version)` 乐观锁 + `X-Idempotency-Key`（生产用 Redis `SET NX EX`，本地用 JPA 表 + `@Scheduled` 24 小时自动清扫）；对局状态双写采用 `TransactionSynchronizationManager` 的 `afterCommit` 回调，确保仅在数据库事务真正提交后才更新/淘汰 `ActiveRunCache`，彻底杜绝事务回滚污染缓存。
3. **严格参数校验与跨语言规则防漂移契约**：所有写接口使用 Java Record DTO + `@Valid` 校验；12 张卡牌、3 个模块、3 场战斗配置全部由 `game-config.json` 下发；抽离 20 组边界黄金用例 `shared-contracts/golden-combat-cases.json`，同时被后端 JUnit 5（`CombatContractParityTest`）与前端 Node/TS（`npm run test:parity`）断言校验，根治前后端预演公式漂移风险；`/api/stats/overview` 提供全量 SQL 聚合统计与近 12 局明细。
4. **前端悬停沙盒预演与动态视觉**：`preview.ts` 在悬停手牌时零延迟本地推演新热量与全手牌联动伤害；Canvas 实现 2.5D 分层视差、单位呼吸、蒸汽/飘雪粒子与光束受击特效。
5. **自动化测试覆盖（后端 15 项 + 前端跨语言契约测试全绿）**：包含 8 项战斗引擎边界单测 + 20 组前后端黄金契约对照校验 + 6 项 MockMvc 全栈与 **5 线程并发抢扣物资 / 事务回滚不污染缓存集成测试**。

---

## 快速启动

### 方式一：Docker Compose 一键启动（MySQL 8 + Redis 7 + Spring Boot + Nginx）
```bash
docker compose up -d --build
```
启动后访问 http://localhost 即可体验完整生产架构。

### 方式二：本地开发与测试（无需预先安装 Maven，自带 `mvnw`）
```bash
# 1. 运行全部单元测试 + MockMvc 并发集成测试（Windows）
cd backend
.\mvnw.cmd test

# 2. 启动后端（端口 8080，默认 H2 文件库零配置启动）
.\mvnw.cmd spring-boot:run

# 3. 启动前端（端口 5173，已代理 /api 至 8080）
cd frontend
npm install
npm run dev
```
> Linux / macOS 将 `.\mvnw.cmd` 替换为 `./mvnw`。

---

## 核心 REST API 一览

| 方法与路径 | 说明 | 鉴权 / 关键 Header |
| --- | --- | --- |
| `GET /api/config` | 获取卡牌、模块、关卡与版本号配置 | 无 |
| `POST /api/auth/guest` | 一键创建游客账号（初始 3 物资），返回 `token` | 无 |
| `GET /api/garage` | 获取车库状态（物资、已解锁牌、模块等级、活跃残局 ID） | `X-Player-Token` |
| `PUT /api/garage/deck` | 保存 8 张起始牌组（强校验 3 武器/2 防御/3 锅炉）与装备模块 | `X-Player-Token` |
| `POST /api/garage/modules/{id}/upgrade` | 解锁（3 物资）或升 Lv2（4 物资）模块 | `X-Player-Token`, `X-Idempotency-Key` |
| `POST /api/garage/packs/open` | 消耗 3 物资开卡包永久解锁 1 张新牌 | `X-Player-Token`, `X-Idempotency-Key` |
| `POST /api/runs` | 开启新对局（可选传正整数 `seed`） | `X-Player-Token` |
| `GET /api/runs/{runId}` | 拉取当前残局状态（刷新断点续玩） | `X-Player-Token` |
| `POST /api/runs/{runId}/actions` | 提交操作（`PLAY_CARD` / `END_TURN` / `USE_CAPACITOR` / `PICK_REWARD` / `CHOOSE_REPAIR`） | `X-Player-Token` |
| `GET /api/stats/overview` | 全量通关率、平均回合、过热统计与近 12 局战绩明细 | 无 |
