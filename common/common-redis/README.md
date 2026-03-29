# common-matching

现货撮合相关的完整组件，包含实体类、数据访问层、枚举、DTO、工具类等。

## 简介

提供现货交易相关的核心功能，包括：
- 订单和配置的实体类
- MyBatis-Plus Mapper 数据访问层
- 手续费计算、订单类型枚举、交易结果 DTO 等

**注意**：本组件现在包含完整的数据访问层（Entity + Mapper），与 common-kline 和 common-spot-data 保持一致。

## 核心功能

### 实体类（Entity）
- **ExOrder**: 订单实体
- **ExRobotOrder**: 机器人订单实体
- **ConfigSymbol**: 交易对配置实体
- **ConfigCoinSymbol**: 币种配置实体

### 数据访问层（Mapper）
- **ExOrderMapper**: 订单数据访问
- **ExRobotOrderMapper**: 机器人订单数据访问
- **ConfigSymbolMapper**: 交易对配置数据访问
- **ConfigCoinSymbolMapper**: 币种配置数据访问

### 枚举类（Enums）
- **OrderType**: 订单类型（限价单、市价单）
- **OrderSide**: 买卖方向（买入、卖出）
- **OrderStatus**: 订单状态
- **OrderBusinessType**: 订单业务类型
- **OrderSource**: 订单来源
- **Currency**: 货币类型

### 数据传输对象（DTO）
- **OrderMessage**: 订单消息
- **PriceMessage**: 价格消息
- **TradeRecord**: 交易记录

### 工具类（Utils）
- **FeeCalculator**: 手续费计算器
- **TimeUtils**: UTC 时间工具类
- **JsonUtil**: JSON 序列化工具类

## 使用方式

### Maven 依赖

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-matching</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### 使用示例

#### 1. 使用实体类和 Mapper

```java
import com.exchange.matching.entity.ExOrder;
import com.exchange.matching.mapper.ExOrderMapper;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
    
    @Autowired
    private ExOrderMapper orderMapper;
    
    public ExOrder getOrderById(Long orderId) {
        return orderMapper.selectById(orderId);
    }
    
    public List<ExOrder> getPendingOrders(String symbol) {
        return orderMapper.selectPendingOrders(symbol);
    }
}
```

#### 2. 使用枚举

```java
import com.exchange.matching.enums.OrderType;
import com.exchange.matching.enums.OrderSide;
import com.exchange.matching.enums.OrderStatus;

public void processOrder(ExOrder order) {
    if (order.getSide() == OrderSide.BUY.getCode()) {
        // 处理买单
    }
    
    if (order.getType() == OrderType.LIMIT.getCode()) {
        // 处理限价单
    }
    
    order.setStatus(OrderStatus.FILLED.getCode());
}
```

#### 3. 使用 DTO

```java
import com.exchange.matching.dto.mq.OrderMessage;
import com.exchange.matching.dto.mq.TradeRecord;

public void sendOrderMessage() {
    OrderMessage message = new OrderMessage();
    message.setSymbol("BTC/USDT");
    message.setPrice(new BigDecimal("50000"));
    message.setVolume(new BigDecimal("0.1"));
    
    // 发送到消息队列
    mqProducer.send(message);
}
```

#### 4. 使用工具类

```java
import com.exchange.matching.util.FeeCalculator;
import com.exchange.matching.util.TimeUtils;
import com.exchange.matching.util.JsonUtil;
import java.math.BigDecimal;

// 计算手续费
BigDecimal fee = FeeCalculator.calculateFee(
    new BigDecimal("50000"),  // 价格
    new BigDecimal("0.1"),     // 数量
    new BigDecimal("0.001"),   // 费率
    8                          // 精度
);

// 获取 UTC 时间
LocalDateTime now = TimeUtils.now();

// JSON 序列化
String json = JsonUtil.toJson(order);
ExOrder obj = JsonUtil.fromJson(json, ExOrder.class);
```

## 配置说明

### MyBatis 扫描配置

在 Spring Boot 应用中添加 Mapper 扫描：

```java
@SpringBootApplication
@MapperScan("com.exchange.matching.mapper")
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

或在 application.yml 中配置：

```yaml
mybatis-plus:
  mapper-locations: classpath*:mapper/**/*.xml
  type-aliases-package: com.exchange.matching.entity
```

## 数据库表结构

组件依赖以下数据库表：
- `ex_order` - 订单表
- `ex_robot_order` - 机器人订单表
- `config_symbol` - 交易对配置表
- `config_coin_symbol` - 币种配置表

## 依赖说明

- **Lombok**: 简化实体类
- **MyBatis-Plus**: 数据访问框架
- **Fastjson2**: JSON 序列化
- **Jackson**: JSON 注解（枚举）
- **SLF4J**: 日志接口

## 版本历史

### 1.0.0-SNAPSHOT (当前)
- ✅ 添加完整的 Entity 层（4个实体类）
- ✅ 添加完整的 Mapper 层（4个 Mapper + 2个 XML）
- ✅ 包含 6 个枚举类
- ✅ 包含 3 个 DTO 类
- ✅ 包含 3 个工具类
- ✅ 与 common-kline、common-spot-data 保持一致的结构

## 目录结构

```
common-matching/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/exchange/matching/
    │   ├── entity/          # 实体类（4个）
    │   ├── mapper/          # Mapper 接口（4个）
    │   ├── dto/mq/          # DTO（3个）
    │   ├── enums/           # 枚举（6个）
    │   └── util/            # 工具类（3个）
    └── resources/
        └── mapper/          # MyBatis XML（2个）
```

## 技术支持

- 维护团队：Exchange 开发团队
- 版本：1.0.0-SNAPSHOT
- 更新时间：2025-11-03
