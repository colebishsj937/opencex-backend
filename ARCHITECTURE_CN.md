# 架构深度解析

本文档描述 OpenCEX 各子系统的内部设计，目标是让贡献者和评估者在阅读代码前建立完整的系统心智模型。

---

## 目录

1. [系统概览](#系统概览)
2. [撮合引擎](#撮合引擎)
3. [WebSocket 服务](#websocket-服务)
4. [K 线管道](#k-线管道)
5. [成交结算](#成交结算)
6. [消息总线设计](#消息总线设计)
7. [数据模型](#数据模型)
8. [Flutter App 架构](#flutter-app-架构)

---

## 系统概览

OpenCEX 是微服务架构，每个服务独立部署，通过两种通道通信：

- **同步**：REST（Feign 客户端），用于服务间请求/响应
- **异步**：RocketMQ，用于解耦、持久化的事件传播

以下是一笔现货订单从提交到 WebSocket 推送的完整数据流：

```
用户（Flutter App）
    │
    │ POST /api/order/place
    ▼
spot-api
    │ 发布 OrderMessage
    ▼
RocketMQ [SPOT_ORDER_TOPIC]
    │ 消费
    ▼
spot-match  ──── 撮合 ────► TradeResult
    │                            │
    │ 发布 TradeResult             │
    ▼                            ▼
RocketMQ [SPOT_TRADE_RESULT]   RocketMQ [SOCKET_TOPIC]
    │                               │
    ▼                               ▼
spot-data                       spot-ws
（结算余额、                    （广播给所有
  更新订单状态）                  已订阅的 WS 会话）
```

**关键设计决策：**

1. **先撮合后写库**：撮合引擎不直接写数据库，只发布 `TradeResult` 消息。所有 DB 写操作由 `spot-data` 负责。撮合吞吐量不受数据库延迟限制。

2. **WS 推送与结算完全解耦**：WebSocket 广播通过独立的 MQ topic 进行。WS 服务崩溃不影响订单结算。

3. **Nacos 统一配置**：所有运行时配置（数据库地址、Redis、MQ 地址、交易对配置）在启动时从 Nacos 加载，服务代码中无硬编码凭据。

---

## 撮合引擎

**模块**：`backend/spot-match`

### 职责

- 消费 `SPOT_ORDER_TOPIC` 中的新订单
- 判断订单能否与当前市场价格成交
- 将 `TradeResult` 发布到结算和通知 topic

### 价格驱动撮合

引擎使用**价格驱动**模型，而非传统订单簿模型。参考价格是 K 线服务通过 `SPOT_NEW_PRICE` topic 推送的最新成交价，在内存中通过 `PriceCache` 缓存。

每个进入的订单处理逻辑：

```
订单类型 == 市价单  →  直接按 latestPrice 成交
订单类型 == 限价单
    买单  且  订单价 >= 最新价  →  按 latestPrice 成交
    卖单  且  订单价 <= 最新价  →  按 latestPrice 成交
    否则                        →  进入挂单缓存等待
```

挂单按交易对+方向存储在内存有序列表中。当新价格到达（`SpotNewPriceListener`），引擎扫描挂单并重新判断是否可成交。

### 内存订单缓存

```java
// Key: "BTCUSDT_BUY" 或 "BTCUSDT_SELL"
ConcurrentHashMap<String, List<ExOrder>> NEW_ENGINE_CACHE
```

- 买单按价格**降序**排列（最高买价在前）
- 卖单按价格**升序**排列（最低卖价在前）

单次插入为 `O(n)`。列表长度受限于每个交易对每个方向的活跃限价单数量，在中等规模交易所中通常较小。

### 手续费计算

`FeeCalculator` 分别计算 taker 和 maker 手续费。费率在下单时写入订单（从 `config_coin_symbol` 读取），保证历史成交记录始终反映下单时的费率，而非当前费率。

### 幂等去重

`OrderProcessedFilter` 在 Redis 中记录已处理的订单 ID（带 TTL）。RocketMQ 的 at-least-once 投递导致的重复消息会被静默丢弃。

### 结算数据结构

```
TradeResult
  ├── takerOrder  （状态、成交量、成交额、均价、手续费）
  ├── tradeRecord （价格、数量、金额、时间戳、双方信息）
  └── makerOrderId（本版本为 0，即系统对手方）
```

该结构序列化为 JSON 后发布到 `SPOT_TRADE_RESULT_TOPIC`，由 `spot-data` 消费。

---

## WebSocket 服务

**模块**：`backend/spot-ws`

### 连接生命周期

```
客户端连接  →  afterConnectionEstablished
    ├── 解析查询参数（platform、token、symbol）
    ├── 创建 ClientSession
    ├── 注册到 ClientSessionManager
    ├── 启动 MessageSenderService（独立发送线程）
    └── 启动心跳定时器

客户端发送消息  →  handleTextMessage
    └── MessageHandlerService.handleMessage(session, msg)
        ├── subscribe（向 session.subscriptions 添加 topic）
        ├── unsubscribe
        └── ping/pong

客户端断开  →  afterConnectionClosed
    ├── 停止 MessageSenderService
    └── 从 manager 移除 session
```

### 订阅模型

每个 `ClientSession` 持有一个 `Set<String>` 存储已订阅的 topic。Topic 命名规则：

```
{symbol}@depth      — 订单簿快照
{symbol}@kline_1m   — 1 分钟 K 线
{symbol}@trade      — 最新成交
{symbol}@ticker     — 24 小时统计
```

`BroadcastService` 通过倒排索引（`Map<topic, Set<sessionId>>`）查找订阅了某个 topic 的所有 session，`O(1)` 复杂度。

### RocketMQ → WebSocket 桥接

`MessageConsumer` 订阅 `SOCKET_TOPIC`。每条消息携带 `type` 字段，直接映射到订阅 topic。Consumer 调用 `BroadcastService.broadcast()` 扇出到所有匹配的 session。

### Flutter 专属行为

携带 `?platform=flutter` 的连接：
- 心跳间隔：15 秒（Web 为 30 秒）
- 消息格式：紧凑 JSON（省略 null 字段）
- 服务端主动关闭前发送重连提示

---

## K 线管道

**模块**：`backend/spot-kline`

### 数据来源

服务连接币安 WebSocket stream，接收原始市场数据：

```
Binance wss://stream.binance.com
    │
    ├── {symbol}@kline_1m   →  K 线蜡烛更新
    ├── {symbol}@depth5     →  订单簿深度快照
    ├── {symbol}@trade      →  逐笔成交事件
    └── {symbol}@ticker     →  24 小时滚动统计
```

`BinanceWebSocketClient` 管理连接、处理 ping，并将收到的帧路由到 `DataProcessService`。

### 双阶段限流器

`RateLimiter` 使用令牌桶算法，按业务类型独立限速：

| 阶段 | 类型 | 限速 |
|------|------|------|
| 记录阶段 | trade | 2 条/秒 |
| 记录阶段 | kline、depth、ticker | 不限 |
| 推送阶段 | depth | 2 条/秒 |
| 推送阶段 | ticker | 2 条/秒 |
| 推送阶段 | trade、kline | 不限 |

防止高频 ticker 造成写入风暴，同时保证 K 线数据完整性。

### K 线存储

`KlineRecordService` 使用 upsert 策略写入 MySQL：

```sql
INSERT INTO kline (symbol, period, open_time, open, high, low, close, volume)
VALUES (?, ?, ?, ?, ?, ?, ?, ?)
ON DUPLICATE KEY UPDATE
    high   = IF(VALUES(high) > high, VALUES(high), high),
    low    = IF(VALUES(low)  < low,  VALUES(low),  low),
    close  = VALUES(close),
    volume = VALUES(volume)
```

进行中的蜡烛原地更新，不产生数据缺口。

### 多周期派生

币安实时只提供 1 分钟 K 线。更长周期（5m / 15m / 1h / 4h / 1D）通过 `KlineConstants.KLINE_PERIOD_MAP` 映射，存储在独立的 period key 下。

---

## 成交结算

**模块**：`backend/spot-data`

### 职责

- 消费 `SPOT_TRADE_RESULT_TOPIC`
- 更新 `ex_order` 中的订单状态
- 向 `ex_trade` 插入成交记录
- 调整 `account` 中的用户账户余额
- 向 `account_record` 插入账变记录

### 余额调整

所有余额调整在单个数据库事务中完成：

```
BEGIN
  UPDATE account SET available = available - 扣除金额 WHERE user_id = ? AND coin = ?
  UPDATE account SET available = available + 收入金额 WHERE user_id = ? AND coin = ?
  INSERT INTO account_record (...)
  UPDATE ex_order SET status = FILLED, deal_volume = ?, fee = ? WHERE id = ?
  INSERT INTO ex_trade (...)
COMMIT
```

### 定时任务

`CancelTimeoutInitOrderJob` 通过 xxl-job 每 30 秒执行一次，取消长时间处于 `INIT` 状态的订单（超时时间可配）。处理撮合偶发丢消息的边界情况。

---

## 消息总线设计

所有服务间通信使用 Apache RocketMQ。Topic 命名规则：

| Topic | 生产者 | 消费者 |
|-------|--------|--------|
| `SPOT_ORDER_TOPIC` | spot-api | spot-match |
| `SPOT_TRADE_RESULT` | spot-match | spot-data |
| `SOCKET_TOPIC` | spot-match、spot-kline | spot-ws |
| `SPOT_NEW_PRICE` | spot-kline | spot-match |

### 为什么选择 RocketMQ

- **至少一次投递**：配合幂等消费者，金融事件零丢失
- **消费者组**：spot-data 和 spot-ws 可独立消费同一 topic
- **消息回放**：故障恢复时可从指定 offset 重放消息

---

## 数据模型

### 核心表结构

```
ex_order（订单表）
├── id              BIGINT PK
├── user_id         INT
├── symbol          VARCHAR   -- 如 "BTCUSDT"
├── side            VARCHAR   -- BUY | SELL
├── type            VARCHAR   -- LIMIT | MARKET
├── price           DECIMAL
├── volume          DECIMAL   -- 数量（市价买单为金额）
├── deal_volume     DECIMAL   -- 已成交数量
├── deal_money      DECIMAL   -- 已成交金额
├── avg_price       DECIMAL   -- 成交均价
├── fee             DECIMAL   -- 手续费
├── fee_rate_taker  DECIMAL   -- 下单时费率快照
├── status          INT       -- 0=INIT 1=NEW 2=FILLED 3=CANCELED
└── ctime / mtime   DATETIME

ex_trade（成交记录表）
├── id
├── symbol
├── trade_price     -- 成交价格
├── trade_volume    -- 成交数量
├── trade_amount    -- 成交金额
├── taker_order_id / taker_user_id / taker_side / taker_fee
├── maker_order_id / maker_user_id / maker_side / maker_fee
└── trade_time

account（账户余额表）
├── user_id
├── coin            VARCHAR   -- 如 "USDT"
├── available       DECIMAL   -- 可用余额
└── frozen          DECIMAL   -- 冻结余额

kline（K 线数据表）
├── symbol
├── period          VARCHAR   -- "1m" | "5m" | "15m" | "1h" | "4h" | "1D"
├── open_time       BIGINT    -- Unix 毫秒时间戳
├── open / high / low / close  DECIMAL
└── volume          DECIMAL
```

---

## Flutter App 架构

**模块**：`app/`

App 采用分层架构，Riverpod 作为状态容器。

```
展示层（screens / widgets）
    │  读取 / 监听
    ▼
Provider 层（Riverpod providers）
    │  调用
    ▼
Repository 层（repositories）
    │  调用
    ▼
Service 层（services）
    │  HTTP / WebSocket
    ▼
网络层（DioClient、WsClient）
```

### 核心 Provider

| Provider | 状态 | 数据来源 |
|----------|------|----------|
| `marketProvider` | 交易对列表、24h 统计 | REST 轮询 |
| `spotDetailProvider` | 订单簿、最新成交、Ticker | WebSocket |
| `klineProvider` | K 线蜡烛数据 | WebSocket + REST 历史数据 |
| `tradingProvider` | 当前挂单、下单表单 | REST |
| `wsProvider` | WS 连接状态 | WsClient |
| `authProvider` | 登录状态、JWT | REST + 安全存储 |

### WebSocket 客户端

`WsClient`（位于 `core/network/ws_client.dart`）实现：

- **自动重连**：指数退避，起始 1 秒，最大 30 秒
- **订阅重放**：重连后从当前 provider 状态重新发送所有订阅
- **心跳检测**：每 15 秒发送 `{"type":"ping"}`；5 秒内无 pong 则判定连接失效

### 自绘 K 线图

`CandlestickChart` Widget 使用 `CustomPainter` 绘制 OHLCV 蜡烛图，支持：
- 双指缩放时间轴
- 十字光标 + 价格/时间浮窗
- 可配置配色方案（绿涨红跌 / 红涨绿跌）

无任何第三方图表库依赖——渲染逻辑约 400 行几何计算代码。
