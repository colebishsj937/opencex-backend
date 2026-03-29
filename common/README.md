# Common 通用组件库

Exchange 通用组件库，提供 Spring Boot 微服务开发所需的基础组件和工具类。

## 项目简介

本项目是一个 Maven 多模块项目，包含 8 个子模块，为 Spring Boot 应用提供统一的基础功能支持，包括日志、缓存、数据库、消息队列、任务调度、服务发现等。

## 技术栈

- **Java**: 17
- **Spring Boot**: 2.7.18
- **Spring Cloud**: 2021.0.8
- **Spring Cloud Alibaba**: 2021.0.5.0
- **MyBatis-Plus**: 3.5.5
- **Redis**: Spring Data Redis
- **RocketMQ**: 4.9.4
- **XXL-Job**: 2.4.1
- **Log4j2**: 2.22.1

## 模块说明

### 1. common-core

**功能描述**: 基础核心模块，提供 Spring Boot Web、OpenFeign、Fastjson2、Hutool、Caffeine 缓存等基础依赖和工具类。

**主要功能**:
- Spring Boot Web 基础框架
- Spring Cloud OpenFeign 服务调用
- Fastjson2 JSON 处理
- Hutool 工具类库
- Caffeine 本地缓存
- Jackson 注解支持

**引用方式**:

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-core</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

**使用说明**: 其他模块的基础依赖，通常作为其他模块的传递依赖引入，也可单独使用。

---

### 2. common-log

**功能描述**: 统一的日志配置模块，支持 Log4j2 日志框架，并集成 BytePlus TLS（Torch Log Service）日志上传功能。

**主要功能**:
- 统一的 Log4j2 配置
- 控制台和文件日志输出
- 按级别分离日志文件（INFO、WARN、ERROR）
- 日志文件滚动（按日期和大小）
- 异步日志提升性能
- BytePlus TLS 日志上传支持

**引用方式**:

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-log</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

**配置示例**:

```yaml
# BytePlus TLS 配置（可选）
byteplus:
  tls:
    enabled: true
    endpoint: https://tls.volcengineapi.com
    access-key-id: your-access-key-id
    access-key-secret: your-access-key-secret
    region: ap-southeast-1
    project-id: your-project-id
    topic-id: your-topic-id
```

**使用说明**: 引入后自动配置 Log4j2，无需额外配置。如需使用 BytePlus TLS，请配置相关参数。

---

### 3. common-redis

**功能描述**: Redis 客户端封装模块，提供 Redis 操作工具类，支持 Redis 集群模式和主从模式（哨兵模式、单机模式）。

**主要功能**:
- Spring Data Redis 封装
- Redis 集群模式支持
- Redis 主从模式（哨兵模式）支持
- Redis 单机模式支持
- Lettuce 连接池配置
- RedisClient 工具类（静态方法调用）

**引用方式**:

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-redis</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

**配置示例**:

```yaml
spring:
  redis:
    # 集群模式
    cluster:
      nodes:
        - 192.168.1.1:6379
        - 192.168.1.2:6379
        - 192.168.1.3:6379
      max-redirects: 3
    # 或主从模式（哨兵）
    sentinel:
      master: mymaster
      nodes:
        - 192.168.1.1:26379
        - 192.168.1.2:26379
    # 或单机模式
    host: 192.168.1.1
    port: 6379
    password: your-password
    lettuce:
      pool:
        max-active: 8
        max-idle: 8
        min-idle: 0
```

**使用示例**:

```java
import com.exchange.utils.RedisClient;

// 设置值
RedisClient.set("key", "value");

// 设置值并指定过期时间
RedisClient.setAndExpire("key", "value", 3600L, TimeUnit.SECONDS);

// 获取值
String value = RedisClient.getString("key");

// 判断 key 是否存在
Boolean exists = RedisClient.existsKey("key");
```

---

### 4. common-mybatisPlus

**功能描述**: MyBatis-Plus 配置模块，提供 MyBatis-Plus 自动配置和分页插件支持。

**主要功能**:
- MyBatis-Plus 自动配置
- 分页插件配置（支持 MySQL）
- 动态数据源支持（@DS 注解）
- MySQL 驱动

**引用方式**:

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-mybatisPlus</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

**配置示例**:

```yaml
spring:
  datasource:
    dynamic:
      primary: master
      datasource:
        master:
          driver-class-name: com.mysql.cj.jdbc.Driver
          url: jdbc:mysql://localhost:3306/db?useUnicode=true&characterEncoding=utf8&useSSL=false
          username: root
          password: password
        slave:
          driver-class-name: com.mysql.cj.jdbc.Driver
          url: jdbc:mysql://localhost:3306/db_slave?useUnicode=true&characterEncoding=utf8&useSSL=false
          username: root
          password: password

mybatis-plus:
  mapper-locations: classpath*:mapper/**/*.xml
  type-aliases-package: com.exchange.entity
  configuration:
    map-underscore-to-camel-case: true
```

**使用示例**:

```java
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.dynamic.datasource.annotation.DS;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    // 使用分页
    Page<User> selectPage(Page<User> page, @Param("name") String name);
}

@Service
public class UserService {
    @Autowired
    private UserMapper userMapper;
    
    // 使用主库
    public User getUser(Long id) {
        return userMapper.selectById(id);
    }
    
    // 使用从库
    @DS("slave")
    public List<User> listUsers() {
        return userMapper.selectList(null);
    }
}
```

---

### 5. common-nacos

**功能描述**: Nacos 配置中心和服务发现组件，提供 Nacos 服务发现和配置中心的基础依赖。

**主要功能**:
- Nacos 服务发现
- Nacos 配置中心
- 配置热更新支持
- 多环境隔离（命名空间）
- 分组管理

**引用方式**:

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-nacos</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

**配置示例**:

```yaml
# bootstrap.yml
spring:
  application:
    name: your-application-name
  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_SERVER_ADDR:localhost:8848}
        namespace: ${NACOS_NAMESPACE:}
        group: ${NACOS_GROUP:DEFAULT_GROUP}
      config:
        server-addr: ${NACOS_SERVER_ADDR:localhost:8848}
        namespace: ${NACOS_NAMESPACE:}
        group: ${NACOS_GROUP:DEFAULT_GROUP}
        file-extension: yaml
        enabled: true
```

**使用说明**: 在主应用类上添加 `@EnableDiscoveryClient` 注解启用服务发现。

---

### 6. common-permissions

**功能描述**: 权限拦截器模块，提供 Token 和 Sign 验证功能，支持路径排除配置。

**主要功能**:
- Token 验证拦截器
- Sign 签名验证
- 路径排除配置（支持通配符）
- 响应加密支持
- 自动配置（通过 spring.factories）

**引用方式**:

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-permissions</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

**配置示例**:

```yaml
Exchange:
  permissions:
    # 完全排除的路径
    exclude-paths: /error,/actuator/**,/health,/favicon.ico
    # 不验证 token 的路径（但仍需验证 sign）
    token-exclude-paths: /api/v10/public/**,/api/v10/login
    # 不验证 sign 的路径（但仍需验证 token）
    sign-exclude-paths: /api/v1/**,/api/v2/**,/api/v9/**
```

**使用说明**: 引入依赖后自动生效，无需额外配置。拦截器会自动注册到 Spring MVC。

---

### 7. common-rocket

**功能描述**: RocketMQ 消息队列支持模块，提供 RocketMQ Spring Boot Starter 和客户端工具。

**主要功能**:
- RocketMQ Spring Boot Starter
- RocketMQ 客户端支持
- RocketMQ 管理工具（Topic 管理等）
- 自动排除 Logback，使用 Log4j2

**引用方式**:

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-rocket</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

**配置示例**:

```yaml
rocketmq:
  name-server: 192.168.1.1:9876
  producer:
    group: my-producer-group
    send-message-timeout: 3000
    max-message-size: 4194304
  consumer:
    group: my-consumer-group
```

**使用示例**:

```java
import org.apache.rocketmq.spring.core.RocketMQTemplate;

@Service
public class MessageService {
    @Autowired
    private RocketMQTemplate rocketMQTemplate;
    
    public void sendMessage() {
        rocketMQTemplate.convertAndSend("topic-name", "message content");
    }
}

@Component
@RocketMQMessageListener(topic = "topic-name", consumerGroup = "my-consumer-group")
public class MessageConsumer implements RocketMQListener<String> {
    @Override
    public void onMessage(String message) {
        // 处理消息
    }
}
```

---

### 8. common-xxljob

**功能描述**: XXL-Job 分布式任务调度配置组件，提供统一的 XXL-Job 自动配置。

**主要功能**:
- XXL-Job Executor 自动配置
- 支持通过配置文件灵活配置
- 开箱即用，无需重复编写配置代码

**引用方式**:

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-xxljob</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

**配置示例**:

```yaml
xxl:
  job:
    enabled: true
    admin:
      addresses: http://127.0.0.1:8080/xxl-job-admin
    executor:
      appname: your-app-name
      port: 9999
      logpath: /data/applogs/xxl-job/jobhandler
      logretentiondays: 30
    accessToken: your-access-token
```

**使用示例**:

```java
import com.xxl.job.core.handler.annotation.XxlJob;
import com.xxl.job.core.context.XxlJobHelper;

@Component
public class SampleJob {
    @XxlJob("sampleJobHandler")
    public void executeTask() {
        String param = XxlJobHelper.getJobParam();
        // 业务逻辑
    }
}
```

---

## 模块依赖关系

```
common-core (基础模块)
  ├── common-log (依赖 common-core)
  ├── common-redis
  ├── common-mybatisPlus
  ├── common-nacos (依赖 common-core)
  ├── common-permissions (依赖 common-core, common-redis, common-log)
  ├── common-rocket
  └── common-xxljob (依赖 common-core)
```

## 快速开始

### 1. 安装到本地 Maven 仓库

```bash
mvn clean install
```

### 2. 在项目中使用

在项目的 `pom.xml` 中添加父依赖管理：

```xml
<parent>
    <groupId>com.exchange</groupId>
    <artifactId>exchange-common</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</parent>
```

然后按需引入子模块：

```xml
<dependencies>
    <!-- 基础模块 -->
    <dependency>
        <groupId>com.exchange</groupId>
        <artifactId>common-core</artifactId>
    </dependency>
    
    <!-- 日志模块 -->
    <dependency>
        <groupId>com.exchange</groupId>
        <artifactId>common-log</artifactId>
    </dependency>
    
    <!-- Redis 模块 -->
    <dependency>
        <groupId>com.exchange</groupId>
        <artifactId>common-redis</artifactId>
    </dependency>
    
    <!-- 其他模块... -->
</dependencies>
```

### 3. Maven 仓库

本项目使用 Maven 本地仓库和中央仓库，无需额外配置。所有依赖将从以下位置获取：

1. **本地仓库** (`~/.m2/repository`) - 优先使用本地已下载的依赖
2. **Maven 中央仓库** - 从 Maven 官方仓库下载依赖

如果需要配置私有仓库，可以在 `settings.xml` 中配置。

## 版本信息

- **当前版本**: 1.0.0-SNAPSHOT
- **Java 版本**: 17
- **Spring Boot 版本**: 2.7.18
- **Spring Cloud 版本**: 2021.0.8
- **Spring Cloud Alibaba 版本**: 2021.0.5.0

## 注意事项

1. **日志框架**: 所有模块统一使用 Log4j2，已排除 Logback 依赖。
2. **自动配置**: 大部分模块支持 Spring Boot 自动配置，引入依赖即可使用。
3. **配置优先级**: Nacos 配置中心的配置优先级高于本地配置文件。
4. **版本兼容性**: 请确保 Spring Boot 和 Spring Cloud 版本与项目要求一致。

## 技术支持

- 维护团队：Exchange 开发团队
- 项目地址：http://git.saibite.top/exchange/common

## License

Copyright © Exchange. All rights reserved.
