# common-kline

K线数据组件

## 简介

提供 K线数据相关的实体类、枚举和 Mapper 接口。

## 核心内容

- **实体类**: Kline, ConfigSymbol, ConfigCoinSymbol
- **枚举类**: KlinePeriodEnum, DataFormatEnum, RedisKeyEnum 等
- **Mapper**: K线数据访问接口（可选使用）
- **Mapper XML**: MyBatis 映射文件（可选使用）
- **工具类**: Constant

## 使用方式

### Maven 依赖

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-kline</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### 使用示例

```java
import com.exchange.kline.entity.Kline;
import com.exchange.kline.enums.KlinePeriodEnum;

// 使用 K线实体
@Service
public class MyKlineService {
    
    public void processKline(Kline kline) {
        // 处理 K线数据
        KlinePeriodEnum period = KlinePeriodEnum.fromValue(kline.getPeriod());
    }
}
```

### 使用 Mapper（可选）

```java
import com.exchange.kline.mapper.KlineMapper;

@Service
public class KlineService {
    
    @Autowired
    private KlineMapper klineMapper;
    
    public List<Kline> getKlines(String symbol, String period) {
        return klineMapper.selectBySymbolAndPeriod(symbol, period);
    }
}
```

## 实体类说明

### Kline
K线实体，包含开高低收等数据

### ConfigSymbol
交易对配置实体

### ConfigCoinSymbol
币种配置实体

## 枚举说明

### KlinePeriodEnum
K线周期枚举（1分钟、5分钟、1小时等）

### DataFormatEnum
数据格式枚举

### RedisKeyEnum
Redis Key 枚举

## 版本

当前版本：1.0.0-SNAPSHOT

