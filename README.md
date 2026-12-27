# 余烬列车 · Ember Train

卡牌策略游戏。你驾驶一列蒸汽机车穿过三场战斗。锅炉升到 **60%**，武器进入增压区。回合结束时若热量达到 **70%**，列车会受到无视格挡的损伤。每回合起手有 3 点能量，出牌顺序会改变战局。

**[浏览器快速试玩](https://annayun498-cyber.github.io/ember-train/)**　·　**[在线全栈版](https://ember-train.onrender.com/)**　·　**[看 28 秒实机演示](https://annayun498-cyber.github.io/ember-train/watch.html)**　·　[查看截图](https://annayun498-cyber.github.io/ember-train/watch.html#gallery)　·　[下载 MP4](https://github.com/annayun498-cyber/ember-train/raw/main/docs/media/ember-train.mp4)

[![全栈版实机画面。悬停在稳压器上，蒸汽炮的预计伤害从 11 变为 20。点击播放演示。](docs/media/preview.jpg)](https://annayun498-cyber.github.io/ember-train/watch.html)

| 入口 | 适合体验 | 进度 |
| --- | --- | --- |
| [全栈版 · Render](https://ember-train.onrender.com/) | Vue 3 + Spring Boot，游客开局、服务端结算、刷新续玩 | 同一浏览器可继续未完成的对局。演示服务使用临时 H2 文件库，实例重启或重新部署可能清空进度。 |
| [浏览器版 · GitHub Pages](https://annayun498-cyber.github.io/ember-train/) | 独立运行的早期原型，无需等待后端启动。初始配置和全栈版有差别。 | 战绩保存在当前浏览器，不请求后端，也不与全栈版同步。 |

> 建议用电脑体验。全栈版空闲后首次打开可能显示 Render 的加载页，通常会自动进入游戏。建议预留 1 到 2 分钟。想直接出牌，可以先玩浏览器版。

## 复现录像里的第一回合

1. 打开全栈版，以新游客进入车库。保持默认牌组、不装备模块，输入种子 `314159`，点击「点火发车」。
2. 鼠标停在「稳压器」上。热量预览从 50% 升到 60%，「蒸汽炮」从 11 伤变成 20 伤。移开鼠标，预览撤销。
3. 先打出「稳压器」，获得 4 点格挡。再打出「蒸汽炮」。增压使 11 点基础伤害乘以 1.5，四舍五入得到 17 点。上一张牌升温，连携再加 3 点。
4. 刷新页面，选择「继续上次残局」。检查敌方耐久是否为 **6 / 26**，手牌是否还剩 **3 张**。

<details>
<summary>查看主菜单、车库和战斗截图</summary>

| 主菜单 | 车库与发车配置 |
| --- | --- |
| ![主菜单](docs/media/title.jpg) | ![初始牌组、模块与种子设置](docs/media/garage.jpg) |

![战斗界面与手牌](docs/media/battle.jpg)

</details>

## 从一张牌读懂代码

`Vue 3` · `TypeScript` · `Pinia` · `Canvas` · `Java 21` · `Spring Boot 3.4` · `JPA`

| 操作 | 设计和源码 |
| --- | --- |
| 悬停预演 | [preview.ts](frontend/src/engine/preview.ts) 在浏览器中计算热量、格挡和其他手牌的伤害。预演只读当前状态，不发网络请求。 |
| 确认出牌 | [gameStore.ts](frontend/src/stores/gameStore.ts) 提交操作和预期序号。[RunService](backend/src/main/java/com/embertrain/service/RunService.java) 拒绝过期序号，[CombatEngine](backend/src/main/java/com/embertrain/domain/CombatEngine.java) 根据当前对局和种子计算结果。 |
| 刷新续玩 | 后端保存对局快照和操作日志。对局写入在事务提交后才更新或清除缓存，回滚时不会把失败的操作带进下一次读取。 |
| 开包与升级 | [GarageService](backend/src/main/java/com/embertrain/service/GarageService.java) 用幂等键处理同一请求的重试，用乐观锁防止并发操作重复扣费。 |

```mermaid
flowchart LR
    A["Vue 3 / Pinia"] -->|悬停| B["本地预演"]
    A -->|提交操作| C["Spring Boot API"]
    C --> D["RunService"]
    C --> E["GarageService"]
    D --> F["CombatEngine"]
    D --> G[("H2 或 MySQL")]
    E --> G
    D -->|事务提交后| H["活跃对局缓存"]
    E --> I["幂等记录"]
```

## 验证规则与并发行为

- **两端算得一样吗？** [20 组共享用例](shared-contracts/golden-combat-cases.json) 由 [Node 测试](frontend/scripts/test-combat-parity.mjs) 和 [JUnit 测试](backend/src/test/java/com/embertrain/domain/CombatContractParityTest.java) 分别读取，校验总伤害、增压、连携、暴露和锅炉损伤。
- **并发扣费会怎样？** [接口集成测试](backend/src/test/java/com/embertrain/integration/GameApiIntegrationTest.java) 让 5 个线程同时花费仅够一次解锁的物资，断言 1 个成功、4 个返回 HTTP 409。另有用例验证重复开包、事务回滚、续玩和输入校验。

后端共 15 项测试，包含 8 项战斗单测、1 项遍历共享用例的契约测试和 6 项接口集成测试。

## 本地运行

准备 JDK 21 和 Node.js 24。在仓库根目录分别打开两个终端。开发环境默认使用 H2，无需单独配置 MySQL 或 Redis。

**终端一 · 后端**（Windows PowerShell）

```powershell
cd backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

macOS 和 Linux 把 `.\mvnw.cmd` 换成 `sh ./mvnw`。后端就绪后可以打开 [游戏配置](http://localhost:8080/api/config)。

**终端二 · 前端**

```sh
cd frontend
npm ci
npm run test:parity
npm run build
npm run dev
```

打开 [本地游戏](http://localhost:5173/)。Vite 会把 `/api` 请求代理到 8080 端口。

**Docker Compose** 可在仓库根目录运行 `docker compose up -d --build`，通过 [Nginx 入口](http://localhost/) 访问。此配置使用 MySQL 8 和 Redis 7，具体端口见 [docker-compose.yml](docker-compose.yml)。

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
