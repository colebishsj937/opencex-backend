# OpenCEX — Production-Grade Crypto Exchange Core

> A real exchange engine, open-sourced. Built to handle millions of orders. Proven in production.

[![License: BSL 1.1](https://img.shields.io/badge/License-BSL_1.1-blue.svg)](./LICENSE)
[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.org/projects/jdk/17/)
[![Flutter](https://img.shields.io/badge/Flutter-3.x-blue.svg)](https://flutter.dev)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x-green.svg)](https://spring.io/projects/spring-boot)

**OpenCEX** is the open-source core of a centralized cryptocurrency exchange. This repository includes the matching engine, real-time WebSocket market data push, K-line data pipeline, and a full Flutter mobile app — all extracted from a production system.

---

## What's Inside

| Module | Description | Status |
|--------|-------------|--------|
| `backend/spot-match` | Matching engine — price-driven order matching with MQ settlement | ✅ Open |
| `backend/spot-ws` | WebSocket server — real-time market data push to clients | ✅ Open |
| `backend/spot-kline` | K-line pipeline — Binance feed → normalize → store → broadcast | ✅ Open |
| `backend/spot-data` | Trade settlement service — account balance, order lifecycle | ✅ Open |
| `backend/spot-api` | REST API — order placement, market data, account info | ✅ Open |
| `backend/user-api` | User service — auth, JWT, Google 2FA, KYC hook | ✅ Open |
| `app/` | Flutter mobile app — spot trading, futures, market data | ✅ Open |
| Hot/cold wallet integration | On-chain signing, withdrawal review, address generation | 🔒 Enterprise |
| Full risk control engine | Anti-wash trading, anomaly detection, rate limiting | 🔒 Enterprise |
| High-performance order book | Skip-list / red-black tree, sub-millisecond matching | 🔒 Enterprise |
| Admin management system | Back-office, user management, financial reconciliation | 🔒 Enterprise |

---

## 5-Minute Demo

### Prerequisites

- Docker & Docker Compose
- Java 17+
- Flutter 3.x (for the mobile app)

### Start the Backend

```bash
git clone https://github.com/your-org/opencex.git
cd opencex

# Start infrastructure (MySQL, Redis, RocketMQ, Nacos)
docker-compose up -d

# Wait ~30s for services to initialize, then check:
docker-compose ps
```

### Run a Service

```bash
cd backend/spot-ws
./mvnw spring-boot:run -Dspring-boot.run.arguments="--NACOS_ADDR=localhost:8848"
```

```bash
cd backend/spot-kline
./mvnw spring-boot:run -Dspring-boot.run.arguments="--NACOS_ADDR=localhost:8848"
```

```bash
cd backend/spot-match
./mvnw spring-boot:run -Dspring-boot.run.arguments="--NACOS_ADDR=localhost:8848"
```

### Run the Flutter App

```bash
cd app
flutter pub get
flutter run
```

Point the app to `http://localhost:8080` and you'll see live BTC/USDT price data flowing from the exchange engine to your mobile screen.

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                        Flutter App (iOS/Android)                 │
│              REST API  ◄────────────►  WebSocket (spot-ws)       │
└───────────────────────────┬─────────────────────────────────────┘
                            │ HTTP / WS
┌───────────────────────────▼─────────────────────────────────────┐
│                      API Gateway (Nginx)                          │
└─────┬───────────────────┬──────────────────────┬────────────────┘
      │                   │                       │
┌─────▼──────┐   ┌────────▼───────┐   ┌──────────▼──────────┐
│  spot-api  │   │   user-api     │   │     spot-ws          │
│  (Orders,  │   │  (Auth, KYC,  │   │  (WebSocket server,  │
│  Accounts) │   │   2FA, JWT)    │   │   session manager)   │
└─────┬──────┘   └────────────────┘   └──────────┬──────────┘
      │                                            │
      │         ┌──────────────────────────────────┘
      │         │
      ▼         ▼
┌─────────────────────────────────┐
│         RocketMQ Message Bus     │
└────┬─────────────┬──────────────┘
     │             │
┌────▼────┐  ┌─────▼───────┐   ┌────────────────┐
│spot-match│  │  spot-data  │   │  spot-kline    │
│(Matching │  │(Settlement, │   │(Binance feed,  │
│ Engine)  │  │ Balances)   │   │ K-line store)  │
└────┬─────┘  └─────────────┘   └────────────────┘
     │
     ▼
┌────────────────────────────────┐
│   MySQL + Redis + Nacos         │
└────────────────────────────────┘
```

See [ARCHITECTURE.md](./ARCHITECTURE.md) for a deep dive into each component.

---

## Key Technical Highlights

### Matching Engine (`spot-match`)

- **Price-driven matching**: orders match against the latest market price, decoupled from a traditional order book for lower latency at this scale
- **MQ-first settlement**: every match result is published to RocketMQ before any DB write — zero data loss on crashes
- **Idempotency filter**: `OrderProcessedFilter` prevents double-processing across restarts
- **Separate buy/sell caches**: `ConcurrentHashMap<String, List<ExOrder>>` keyed by `SYMBOL_SIDE`, allowing lock-free reads across threads

### WebSocket Server (`spot-ws`)

- **Multi-stream subscriptions**: a single connection can subscribe to depth, kline, trade, and ticker simultaneously
- **Flutter-aware**: detects `platform=flutter` query param and adjusts heartbeat/message format accordingly
- **Stateful session manager**: `ClientSessionManager` tracks subscriptions per session with atomic add/remove
- **RocketMQ consumer fan-out**: one MQ consumer, N WebSocket sessions — broadcast with `O(1)` topic lookup

### K-Line Pipeline (`spot-kline`)

- **Dual-rate-limiter**: separate `RateLimiter` instances for the record phase (trade dedup) and send phase (depth/ticker throttle)
- **Binance feed normalization**: maps Binance stream format to internal schema in `DataProcessService`
- **Multi-period support**: 1m, 5m, 15m, 1h, 4h, 1D generated from the same trade event stream

### Flutter App (`app/`)

- **Riverpod state management**: all providers are typed and testable
- **WebSocket with auto-reconnect**: `ws_client.dart` handles exponential backoff and subscription replay
- **Custom candlestick chart**: built with `CustomPainter` — no chart library dependency
- **Localization**: full EN/ZH support via `flutter_localizations`

---

## Project Structure

```
opencex/
├── backend/
│   ├── common/              # Shared utilities (Redis, MQ, logging, MyBatis)
│   ├── spot-entity/         # JPA entities and MQ message DTOs
│   ├── spot-match/          # Matching engine microservice
│   ├── spot-ws/             # WebSocket market data server
│   ├── spot-kline/          # K-line data processing pipeline
│   ├── spot-data/           # Trade settlement and account service
│   ├── spot-api/            # User-facing REST API
│   └── user-api/            # Authentication and user management
├── app/                     # Flutter mobile app
├── docs/                    # Architecture diagrams and API reference
├── docker-compose.yml       # One-command local stack
├── ARCHITECTURE.md
├── ROADMAP.md
└── CONTRIBUTING.md
```

---

## Enterprise Edition

The open-source version gives you a working exchange core. The Enterprise Edition adds:

- **Complete wallet integration**: hot/cold wallet routing, on-chain address generation (ETH/TRX/BTC), withdrawal review workflow, reconciliation
- **High-performance order book**: skip-list based `O(log n)` price-level management, supporting 100K+ orders/sec
- **Full risk control**: anti-wash-trading, velocity checks, anomaly detection, IP/device fingerprinting
- **Admin panel**: back-office UI, user management, financial reporting, manual KYC review
- **Deployment playbook**: Kubernetes manifests, Helm charts, multi-region setup guide
- **Production support**: dedicated Slack channel, SLA

Contact: **jason@example.com** | [Book a call](https://cal.com/your-link)

---

## License

[Business Source License 1.1](./LICENSE)

Free for non-commercial and evaluation use. Commercial use requires a license. See [LICENSE](./LICENSE) for details.

---

## Contributing

We welcome contributions to the open-source modules. See [CONTRIBUTING.md](./CONTRIBUTING.md) to get started.
