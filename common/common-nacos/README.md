# common-nacos

Nacos 配置中心和服务发现组件

## 简介

提供 Nacos 服务发现和配置中心的基础依赖，使用 Spring Cloud Alibaba 2025.0.0.0-preview 版本。

## 使用方式

### Maven 依赖

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-nacos</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### 配置说明

#### 1. 在项目中添加 bootstrap.yml 配置文件

```yaml
spring:
  application:
    name: your-application-name
  cloud:
    nacos:
      # Nacos 服务发现配置
      discovery:
        server-addr: ${NACOS_SERVER_ADDR:localhost:8848}
        namespace: ${NACOS_NAMESPACE:}
        group: ${NACOS_GROUP:DEFAULT_GROUP}
      # Nacos 配置中心配置
      config:
        server-addr: ${NACOS_SERVER_ADDR:localhost:8848}
        namespace: ${NACOS_NAMESPACE:}
        group: ${NACOS_GROUP:DEFAULT_GROUP}
        file-extension: yaml
        enabled: true
```

#### 2. 启用服务发现

在主应用类上添加 `@EnableDiscoveryClient` 注解：

```java
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableDiscoveryClient
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

#### 3. 环境变量配置（可选）

可以通过环境变量配置 Nacos 服务器地址：

```bash
export NACOS_SERVER_ADDR=172.31.0.1:8848
export NACOS_NAMESPACE=dev
export NACOS_GROUP=DEFAULT_GROUP
```

### 功能特性

- **服务发现**：自动注册服务到 Nacos，支持服务查询和负载均衡
- **配置中心**：从 Nacos 配置中心动态加载配置，支持配置热更新
- **命名空间**：支持多环境隔离（开发、测试、生产）
- **分组管理**：支持配置分组管理

### 配置参数说明

| 参数 | 说明 | 默认值 |
|------|------|--------|
| `spring.cloud.nacos.discovery.server-addr` | Nacos 服务器地址 | `localhost:8848` |
| `spring.cloud.nacos.discovery.namespace` | 命名空间 | 空（public） |
| `spring.cloud.nacos.discovery.group` | 服务分组 | `DEFAULT_GROUP` |
| `spring.cloud.nacos.config.server-addr` | Nacos 配置中心地址 | `localhost:8848` |
| `spring.cloud.nacos.config.namespace` | 配置命名空间 | 空（public） |
| `spring.cloud.nacos.config.group` | 配置分组 | `DEFAULT_GROUP` |
| `spring.cloud.nacos.config.file-extension` | 配置文件格式 | `yaml` |
| `spring.cloud.nacos.config.enabled` | 是否启用配置中心 | `true` |

### 使用示例

#### 服务发现示例

```java
@RestController
public class ServiceController {
    
    @Autowired
    private DiscoveryClient discoveryClient;
    
    @GetMapping("/services")
    public List<String> getServices() {
        return discoveryClient.getServices();
    }
    
    @GetMapping("/instances/{serviceName}")
    public List<ServiceInstance> getInstances(@PathVariable String serviceName) {
        return discoveryClient.getInstances(serviceName);
    }
}
```

#### 配置中心使用示例

```java
@RestController
@RefreshScope  // 支持配置热更新
public class ConfigController {
    
    @Value("${custom.config.value:default}")
    private String configValue;
    
    @GetMapping("/config")
    public String getConfig() {
        return configValue;
    }
}
```

### 注意事项

1. **Spring Boot 版本兼容性**：当前项目使用 Spring Boot 2.7.18，Spring Cloud Alibaba 2025.0.0.0-preview 版本通常要求 Spring Boot 3.x。如果遇到兼容性问题，建议：
   - 升级到 Spring Boot 3.x
   - 或使用与 Spring Boot 2.7.x 兼容的 Spring Cloud Alibaba 版本

2. **bootstrap.yml**：Nacos 配置中心需要在 `bootstrap.yml` 中配置，而不是 `application.yml`

3. **配置优先级**：Nacos 配置中心的配置优先级高于本地配置文件

4. **服务注册**：应用启动后会自动注册到 Nacos，可以在 Nacos 控制台查看

### 版本信息

- Spring Cloud Alibaba: 2025.0.0.0-preview
- Spring Boot: 2.7.18（需确认兼容性）

### 相关资源

- [Nacos 官方文档](https://nacos.io/zh-cn/docs/what-is-nacos.html)
- [Spring Cloud Alibaba 文档](https://github.com/alibaba/spring-cloud-alibaba)

