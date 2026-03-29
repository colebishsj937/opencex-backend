# Architecture Deep Dive

This document describes the internal design of each subsystem in OpenCEX. The goal is to give contributors and evaluators a complete mental model before reading the code.

---

## Table of Contents

1. [System Overview](#system-overview)
2. [Matching Engine](#matching-engine)
3. [WebSocket Server](#websocket-server)
4. [K-Line Pipeline](#k-line-pipeline)
5. [Trade Settlement](#trade-settlement)
6. [Message Bus Design](#message-bus-design)
7. [Data Model](#data-model)
8. [Flutter App Architecture](#flutter-app-architecture)

---

## System Overview

OpenCEX is a microservice system. Each service is independently deployable and communicates through two channels:

- **Synchronous**: REST (Feign clients) for request/response within the backend
- **Asynchronous**: RocketMQ for decoupled, durable event propagation

The following diagram shows the data flow for a single spot order from submission to WebSocket delivery:

```
User (Flutter App)
    │
    │ POST /api/order/place
    ▼
spot-api
    │ publish OrderMessage
    ▼
RocketMQ [SPOT_ORDER_TOPIC]
    │ consume
    ▼
spot-match  ──── match ────► TradeResult
    │                            │
    │ publish TradeResult         │
    ▼                            ▼
RocketMQ [SPOT_TRADE_RESULT]   RocketMQ [SOCKET_TOPIC]
    │                               │
    ▼                               ▼
spot-data                       spot-ws
(settle balances,            (broadcast to all
 update order status)         subscribed WS sessions)
```

Key design decisions:

1. **Match before write**: the matching engine does not write to the database. It only publishes a `TradeResult` message. The `spot-data` service owns all DB writes. This means matching throughput is never limited by DB latency.

2. **WS delivery is best-effort**: WebSocket broadcast happens through a separate MQ topic. A WS service crash does not affect order settlement — the two are fully decoupled.

3. **Nacos for configuration**: all runtime config (DB URLs, Redis, MQ addresses, trading pair config) is loaded from Nacos at startup. Services hold no hardcoded credentials.

---

## Matching Engine

**Module**: `backend/spot-match`

### Responsibilities

- Consume new orders from `SPOT_ORDER_TOPIC`
- Determine if an order can be matched against the current market price
- Publish `TradeResult` to settlement and notification topics

### Price-Driven Matching

The engine uses a **price-driven** model rather than a traditional order-book model. The reference price is the latest price published by the K-line service (via `SPOT_NEW_PRICE` topic), cached in memory via `PriceCache`.

For each incoming order:

```
OrderType == MARKET  →  execute immediately at latestPrice
OrderType == LIMIT
    BUY  and  orderPrice >= latestPrice  →  execute at latestPrice
    SELL and  orderPrice <= latestPrice  →  execute at latestPrice
    otherwise                           →  place in pending cache
```

Pending limit orders are stored per symbol+side in a sorted in-memory list. When a new price arrives (`SpotNewPriceListener`), the engine scans pending orders and re-evaluates them.

### In-Memory Order Cache

```java
// Key: "BTCUSDT_BUY" or "BTCUSDT_SELL"
ConcurrentHashMap<String, List<ExOrder>> NEW_ENGINE_CACHE
```

Buy orders sorted descending by price (highest bid first).
Sell orders sorted ascending by price (lowest ask first).

Insertion is `O(n)` per order. The list length is bounded by the number of live limit orders per symbol per side — typically small in a mid-scale exchange.

### Fee Calculation

`FeeCalculator` computes fees separately for taker and maker sides. The fee rate is stored on the order at placement time (fetched from `config_coin_symbol`), ensuring historical trades always reflect the fee rate at order time, not the current rate.

### Idempotency

`OrderProcessedFilter` tracks processed order IDs in Redis with a TTL. Duplicate MQ deliveries (a normal occurrence in at-least-once systems) are silently dropped.

### Settlement Flow

```
TradeResult
  ├── takerOrder  (status, dealVolume, dealMoney, avgPrice, fee)
  ├── tradeRecord (price, volume, amount, timestamp, both sides)
  └── makerOrderId (0 = system counterparty in this edition)
```

This struct is serialized to JSON and published to `SPOT_TRADE_RESULT_TOPIC` for `spot-data` to consume.

---

## WebSocket Server

**Module**: `backend/spot-ws`

### Connection Lifecycle

```
Client connects  →  afterConnectionEstablished
    ├── parse query params (platform, token, symbol)
    ├── create ClientSession
    ├── register in ClientSessionManager
    ├── start MessageSenderService (dedicated sending thread)
    └── start heartbeat timer

Client sends message  →  handleTextMessage
    └── MessageHandlerService.handleMessage(session, msg)
        ├── subscribe (add topic to session.subscriptions)
        ├── unsubscribe
        └── ping/pong

Client disconnects  →  afterConnectionClosed
    ├── stop MessageSenderService
    └── remove session from manager
```

### Subscription Model

A `ClientSession` holds a `Set<String>` of subscribed topics. Topics follow the pattern:

```
{symbol}@depth      — order book snapshot
{symbol}@kline_1m   — 1-minute candlestick
{symbol}@trade      — recent trades
{symbol}@ticker     — 24h statistics
```

`BroadcastService` looks up which sessions are subscribed to a topic and dispatches messages to each. Topic lookup is `O(1)` via an inverted index (`Map<topic, Set<sessionId>>`).

### RocketMQ → WebSocket Bridge

`MessageConsumer` subscribes to `SOCKET_TOPIC`. Each message contains a `type` field that maps directly to a subscription topic. The consumer calls `BroadcastService.broadcast()` which fans out to all matching sessions.

### Flutter-Specific Behavior

Connections with `?platform=flutter` receive:
- Heartbeat interval: 15s (vs 30s for web)
- Message format: compact JSON (omits null fields)
- Reconnection hint: sent before server-side close

---

## K-Line Pipeline

**Module**: `backend/spot-kline`

### Data Sources

The service connects to Binance WebSocket streams to receive raw market data:

```
Binance wss://stream.binance.com
    │
    ├── {symbol}@kline_1m   →  K-line candle updates
    ├── {symbol}@depth5     →  Order book depth snapshot
    ├── {symbol}@trade      →  Individual trade events
    └── {symbol}@ticker     →  24h rolling statistics
```

`BinanceWebSocketClient` manages the connection, handles pings, and routes incoming frames to `DataProcessService`.

### Rate Limiter

`RateLimiter` enforces per-business-type limits using a token bucket per second:

| Phase | Type | Limit |
|-------|------|-------|
| Record | trade | 2/sec |
| Record | kline, depth, ticker | unlimited |
| Send | depth | 2/sec |
| Send | ticker | 2/sec |
| Send | trade, kline | unlimited |

This prevents write storms from high-frequency tickers while keeping kline data complete.

### K-Line Storage

`KlineRecordService` writes candle data to MySQL using an upsert strategy:

```sql
INSERT INTO kline (symbol, period, open_time, open, high, low, close, volume)
VALUES (?, ?, ?, ?, ?, ?, ?, ?)
ON DUPLICATE KEY UPDATE
    high  = IF(VALUES(high) > high, VALUES(high), high),
    low   = IF(VALUES(low)  < low,  VALUES(low),  low),
    close = VALUES(close),
    volume = VALUES(volume)
```

This ensures in-progress candles are updated in place without gaps.

### Period Generation

Binance provides only 1-minute candles in real time. Longer periods (5m, 15m, 1h, 4h, 1D) are derived by the `KlineConstants.KLINE_PERIOD_MAP` and stored under separate period keys.

---

## Trade Settlement

**Module**: `backend/spot-data`

### Responsibilities

- Consume `SPOT_TRADE_RESULT_TOPIC`
- Update order status in `ex_order`
- Insert trade record in `ex_trade`
- Adjust user account balances in `account`
- Insert account change records in `account_record`

### Balance Adjustment

All balance adjustments use a single DB transaction:

```
BEGIN
  UPDATE account SET available = available - deductAmount WHERE user_id = ? AND coin = ?
  UPDATE account SET available = available + receiveAmount WHERE user_id = ? AND coin = ?
  INSERT INTO account_record (...)
  UPDATE ex_order SET status = FILLED, deal_volume = ?, fee = ? WHERE id = ?
  INSERT INTO ex_trade (...)
COMMIT
```

### Timed Job

`CancelTimeoutInitOrderJob` runs every 30 seconds via xxl-job and cancels orders that have been in `INIT` status for too long (configurable). This handles edge cases where matching dropped a message.

---

## Message Bus Design

All inter-service communication uses Apache RocketMQ. Topic naming:

| Topic | Producer | Consumer |
|-------|----------|----------|
| `SPOT_ORDER_TOPIC` | spot-api | spot-match |
| `SPOT_TRADE_RESULT` | spot-match | spot-data |
| `SOCKET_TOPIC` | spot-match, spot-kline | spot-ws |
| `SPOT_NEW_PRICE` | spot-kline | spot-match |

### Why RocketMQ

- **At-least-once delivery**: safe for financial events when consumers are idempotent
- **Consumer groups**: spot-data and spot-ws can consume the same topic independently
- **Replay**: during incident recovery, messages can be replayed from a given offset

---

## Data Model

### Core Tables

```
ex_order
├── id              BIGINT PK
├── user_id         INT
├── symbol          VARCHAR   -- e.g. "BTCUSDT"
├── side            VARCHAR   -- BUY | SELL
├── type            VARCHAR   -- LIMIT | MARKET
├── price           DECIMAL
├── volume          DECIMAL   -- quantity (or amount for market buy)
├── deal_volume     DECIMAL
├── deal_money      DECIMAL
├── avg_price       DECIMAL
├── fee             DECIMAL
├── fee_rate_taker  DECIMAL
├── status          INT       -- 0=INIT 1=NEW 2=FILLED 3=CANCELED
└── ctime / mtime   DATETIME

ex_trade
├── id
├── symbol
├── trade_price
├── trade_volume
├── trade_amount
├── taker_order_id / taker_user_id / taker_side / taker_fee
├── maker_order_id / maker_user_id / maker_side / maker_fee
└── trade_time

account
├── user_id
├── coin            VARCHAR   -- e.g. "USDT"
├── available       DECIMAL
└── frozen          DECIMAL

kline
├── symbol
├── period          VARCHAR   -- "1m" | "5m" | "15m" | "1h" | "4h" | "1D"
├── open_time       BIGINT    -- Unix ms
├── open / high / low / close  DECIMAL
└── volume          DECIMAL
```

---

## Flutter App Architecture

**Module**: `app/`

The app uses a layered architecture with Riverpod as the state container.

```
Presentation Layer (screens / widgets)
    │  reads/watches
    ▼
Provider Layer (Riverpod providers)
    │  calls
    ▼
Repository Layer (repositories)
    │  calls
    ▼
Service Layer (services)
    │  HTTP / WebSocket
    ▼
Network Layer (DioClient, WsClient)
```

### Key Providers

| Provider | State | Source |
|----------|-------|--------|
| `marketProvider` | trading pair list, 24h stats | REST polling |
| `spotDetailProvider` | order book, recent trades, ticker | WebSocket |
| `klineProvider` | candlestick data | WebSocket + REST history |
| `tradingProvider` | open orders, order form | REST |
| `wsProvider` | WS connection state | WsClient |
| `authProvider` | login state, JWT | REST + secure storage |

### WebSocket Client

`WsClient` (in `core/network/ws_client.dart`) implements:

- **Auto-reconnect**: exponential backoff starting at 1s, capped at 30s
- **Subscription replay**: on reconnect, re-sends all active subscriptions from the current provider state
- **Heartbeat**: sends `{"type":"ping"}` every 15s; considers connection dead if no pong within 5s

### Candlestick Chart

`CandlestickChart` widget uses `CustomPainter` to draw OHLCV candles. It supports:
- Pinch-to-zoom on the time axis
- Cross-hair cursor with price/time tooltip
- Configurable color scheme (green-up/red-down or red-up/green-down)

No external charting library dependency — the rendering logic is approximately 400 lines of geometry math.
