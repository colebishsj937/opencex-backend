# Roadmap

This roadmap covers planned work for the open-source core of OpenCEX. It is organized by milestone, not by calendar date — items move forward when they are ready, not on a fixed schedule.

Community input is welcome. Open an issue to propose changes or vote on priorities.

---

## Milestone 1 — Stable Core (current)

The initial open-source release. All items below are complete.

- [x] Matching engine with price-driven execution
- [x] RocketMQ-based order → match → settle pipeline
- [x] WebSocket server with per-session topic subscriptions
- [x] K-line pipeline from Binance feed normalization to MySQL storage
- [x] Trade settlement service with atomic balance adjustment
- [x] REST API for order placement and account queries
- [x] User service with JWT, Google 2FA, login history
- [x] Flutter app with spot trading, futures UI, market data screens
- [x] Candlestick chart built with CustomPainter (no chart library)
- [x] Docker Compose local development stack

---

## Milestone 2 — Developer Experience

Make it easy to run, test, and contribute.

- [ ] SQL init scripts for all tables (currently requires Nacos + existing DB)
- [ ] Standalone mode: replace Nacos config lookup with local `application.yml`
- [ ] Sample data seed script (mock users, trading pairs, price history)
- [ ] Integration test suite for the matching engine (happy path + edge cases)
- [ ] Flutter widget tests for order book and candlestick chart
- [ ] GitHub Actions CI pipeline (build + test on every PR)
- [ ] Postman / Bruno collection for the REST API

---

## Milestone 3 — Performance & Observability

Production-readiness improvements that are safe to open-source.

- [ ] Matching engine benchmark harness (orders/sec, P99 latency)
- [ ] Micrometer metrics export (Prometheus endpoint) for each service
- [ ] Structured JSON logging with correlation IDs across service calls
- [ ] Graceful shutdown: drain in-flight MQ messages before process exit
- [ ] WebSocket connection count and subscription metrics

---

## Milestone 4 — Protocol & Compatibility

- [ ] Standard WebSocket API compatible with common trading libraries
- [ ] REST API alignment with widely-used exchange API conventions
- [ ] WebSocket stream multiplexing (combine multiple symbols in one connection)
- [ ] Historical K-line REST endpoint (`GET /api/klines?symbol=BTCUSDT&interval=1m&limit=500`)

---

## Milestone 5 — Community Features

- [ ] Plugin interface for custom matching strategies (post-only, FOK, IOC order types)
- [ ] Risk rule framework: pluggable pre-trade checks (max order size, daily limit)
- [ ] Multi-language error messages (currently EN/ZH)
- [ ] Flutter web build support

---

## Out of Scope for Open Source

The following components are part of the commercial edition and are not planned for this repository:

- Hot/cold wallet integration and on-chain transaction management
- Withdrawal review workflow and fund operations console
- Anti-wash-trading and real-time fraud detection engine
- High-throughput order book (skip-list based, handles 100K+ orders/sec)
- Back-office admin system
- Kubernetes deployment manifests and production runbooks
