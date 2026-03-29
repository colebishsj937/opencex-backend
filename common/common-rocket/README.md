# common-spot-data

现货数据模型组件

## 简介

提供现货交易相关的数据模型、实体类、枚举和 Mapper 接口。

## 核心内容

- **实体类**: Account, ExOrder, ExTrade, ConfigSymbol 等
- **枚举类**: OrderStatus, OrderType, OrderSide, AccountTypeEnum 等
- **Mapper**: 数据访问接口（可选使用）
- **Mapper XML**: MyBatis 映射文件（可选使用）

## 使用方式

### Maven 依赖

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-spot-data</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### 使用示例

```java
import com.exchange.spot.data.entity.ExOrder;
import com.exchange.spot.data.entity.ExTrade;
import com.exchange.spot.data.enums.OrderStatus;

// 使用实体类
@Service
public class MyDataService {
    
    public void handleOrder(ExOrder order) {
        // 处理订单
        order.setStatus(OrderStatus.FILLED.getCode());
    }
}
```

### 使用 Mapper（可选）

如果需要使用 Mapper，请确保项目中已配置 MyBatis-Plus：

```java
import com.exchange.spot.data.mapper.ExOrderMapper;

@Service
public class OrderService {
    
    @Autowired
    private ExOrderMapper orderMapper;
    
    public ExOrder getOrder(Long id) {
        return orderMapper.selectById(id);
    }
}
```

## 实体类说明

### Account
账户实体，包含用户资产信息

### ExOrder
订单实体，包含订单详细信息

### ExTrade
交易记录实体

### ConfigSymbol
交易对配置实体

### ExFee
手续费记录实体

### Transaction
交易流水实体

## 版本

当前版本：1.0.0-SNAPSHOT

