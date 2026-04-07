# OpenCEX — 生产级加密货币交易所核心

> 真实交易所引擎，开源版本。为百万级订单吞吐设计，已在生产环境验证。

[![License: BSL 1.1](https://img.shields.io/badge/License-BSL_1.1-blue.svg)](./LICENSE)
[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.org/projects/jdk/17/)
[![Flutter](https://img.shields.io/badge/Flutter-3.x-blue.svg)](https://flutter.dev)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x-green.svg)](https://spring.io/projects/spring-boot)

**OpenCEX** 是一个中心化加密货币交易所的开源核心系统。本仓库包含撮合引擎、实时 WebSocket 行情推送、K 线数据处理管道，以及完整的 Flutter 移动端 App——全部来自真实生产系统。

---

## 包含内容

| 模块 | 说明 | 状态 |
|------|------|------|
| `backend/spot-match` | 撮合引擎 — 基于最新价格的订单撮合 + MQ 结算 | ✅ 开源 |
| `backend/spot-ws` | WebSocket 服务 — 实时行情推送 | ✅ 开源 |
| `backend/spot-kline` | K 线管道 — 币安数据源 → 标准化 → 存储 → 广播 | ✅ 开源 |
| `backend/spot-data` | 成交结算服务 — 账户余额、订单生命周期 | ✅ 开源 |
| `backend/spot-api` | REST API — 下单、行情、账户查询 | ✅ 开源 |
| `backend/user-api` | 用户服务 — 认证、JWT、谷歌 2FA、KYC 接口 | ✅ 开源 |
| `app/` | Flutter 移动端 — 现货交易、合约、行情 | ✅ 开源 |
| 热冷钱包集成 | 链上签名、提币审核流、地址生成 | 🔒 企业版 |
| 完整风控引擎 | 反刷单、异常检测、限速 | 🔒 企业版 |
| 高性能撮合订单簿 | 跳表 / 红黑树，亚毫秒撮合 | 🔒 企业版 |
| 后台管理系统 | 运营后台、用户管理、财务对账 | 🔒 企业版 |

---

## 5 分钟跑起来

### 环境要求

- Docker & Docker Compose
- Java 17+
- Flutter 3.x（运行移动端）

### 启动后端基础设施

```bash
git clone https://github.com/your-org/opencex.git
cd opencex

# 启动 MySQL、Redis、RocketMQ、Nacos
docker-compose up -d

# 等待约 30 秒初始化完成，检查状态：
docker-compose ps
```

### 启动各服务

```bash
# WebSocket 行情服务
cd backend/spot-ws
./mvnw spring-boot:run -Dspring-boot.run.arguments="--NACOS_ADDR=localhost:8848"

# K 线数据服务
cd backend/spot-kline
./mvnw spring-boot:run -Dspring-boot.run.arguments="--NACOS_ADDR=localhost:8848"

# 撮合引擎
cd backend/spot-match
./mvnw spring-boot:run -Dspring-boot.run.arguments="--NACOS_ADDR=localhost:8848"
```

### 运行 Flutter App

```bash
cd app
flutter pub get
flutter run
```

将 App 指向 `http://localhost:8080`，即可看到 BTC/USDT 实时行情从撮合引擎推送到手机屏幕。

---

## 架构概览

```
┌─────────────────────────────────────────────────────────────────┐
│                    Flutter App（iOS / Android）                   │
│              REST API  ◄────────────►  WebSocket（spot-ws）       │
└───────────────────────────┬─────────────────────────────────────┘
                            │ HTTP / WS
┌───────────────────────────▼─────────────────────────────────────┐
│                      API 网关（Nginx）                             │
└─────┬───────────────────┬──────────────────────┬────────────────┘
      │                   │                       │
┌─────▼──────┐   ┌────────▼───────┐   ┌──────────▼──────────┐
│  spot-api  │   │   user-api     │   │     spot-ws          │
│（订单、账户）│   │（认证、KYC、2FA）│   │（WS 服务器、会话管理）│
└─────┬──────┘   └────────────────┘   └──────────┬──────────┘
      │                                            │
      └──────────────────┬─────────────────────────┘
                         │
              ┌──────────▼──────────┐
              │    RocketMQ 消息总线  │
              └────┬─────────┬───────┘
                   │         │
          ┌────────▼──┐  ┌───▼──────────┐   ┌────────────────┐
          │ spot-match │  │  spot-data   │   │  spot-kline    │
          │（撮合引擎）│  │（结算、余额）│   │（K 线数据处理）│
          └────────────┘  └──────────────┘   └────────────────┘
                                  │
                     ┌────────────▼───────────┐
                     │  MySQL + Redis + Nacos  │
                     └────────────────────────┘
```

完整技术细节请查看 [ARCHITECTURE_CN.md](./ARCHITECTURE_CN.md)。

---

## 核心技术亮点

### 撮合引擎（`spot-match`）

- **价格驱动撮合**：订单对比最新市场价成交，解耦传统订单簿，在此量级下延迟更低
- **MQ 优先结算**：每次撮合结果先发布到 RocketMQ，再由 `spot-data` 写库——崩溃不丢单
- **幂等过滤器**：`OrderProcessedFilter` 基于 Redis 防止重启后重复处理
- **买卖双缓存**：`ConcurrentHashMap<String, List<ExOrder>>` 以 `SYMBOL_SIDE` 为 key，无锁读

### WebSocket 服务（`spot-ws`）

- **多流订阅**：单连接可同时订阅深度、K 线、成交、Ticker
- **Flutter 感知**：检测 `platform=flutter` 参数，调整心跳频率和消息格式
- **有状态会话管理**：`ClientSessionManager` 原子维护每个 session 的订阅集合
- **RocketMQ 扇出广播**：一个 MQ consumer，N 个 WS session，基于倒排索引 `O(1)` topic 查找

### K 线管道（`spot-kline`）

- **双阶段限流器**：记录阶段和推送阶段各自独立的 `RateLimiter`，防止写入风暴
- **币安数据归一化**：`DataProcessService` 将币安 stream 格式映射到内部 schema
- **多周期支持**：同一笔 trade 事件派生出 1m / 5m / 15m / 1h / 4h / 1D 六个周期

### Flutter App（`app/`）

- **Riverpod 状态管理**：所有 provider 强类型，可独立测试
- **WS 自动重连**：`ws_client.dart` 实现指数退避 + 重连后订阅重放
- **自绘 K 线图**：基于 `CustomPainter`，无第三方图表库依赖
- **多语言**：通过 `flutter_localizations` 完整支持中英文

---

## 目录结构

```
opencex/
├── backend/
│   ├── common/          # 公共工具（Redis、MQ、日志、MyBatis）
│   ├── spot-entity/     # JPA 实体 + MQ 消息 DTO
│   ├── spot-match/      # 撮合引擎微服务
│   ├── spot-ws/         # WebSocket 行情服务
│   ├── spot-kline/      # K 线数据处理管道
│   ├── spot-data/       # 成交结算 + 账户服务
│   ├── spot-api/        # 用户侧 REST API
│   └── user-api/        # 认证 + 用户管理
├── app/                 # Flutter 移动端
├── docs/                # 架构图 + API 文档
├── docker-compose.yml   # 一键本地启动
├── ARCHITECTURE_CN.md
├── ROADMAP_CN.md
└── CONTRIBUTING_CN.md
```

---

## 开源协议

本项目使用 [Business Source License 1.1](./LICENSE)。

非商业用途及评估用途免费。商业用途需购买授权。详见 [LICENSE](./LICENSE)。
联系tg:@maotouying_cc
---

## 参与贡献

欢迎对开源模块贡献代码。请先阅读 [CONTRIBUTING_CN.md](./CONTRIBUTING_CN.md)。
