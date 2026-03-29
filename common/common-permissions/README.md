# common-permissions 模块

权限拦截器模块，提供 Token 和 Sign 验证功能。

## 加载时机

### 1. Spring Boot 启动流程

```
应用启动
  ↓
Spring Boot 自动配置阶段
  ↓
读取所有 META-INF/spring.factories 文件
  ↓
加载 EnableAutoConfiguration 中配置的类
  ↓
实例化 PermissionConfig（@Configuration）
  ↓
注入 TokenInterceptor（@Component）
  ↓
读取配置文件中的配置项（@Value）
  ↓
调用 addInterceptors() 注册拦截器
  ↓
拦截器生效，开始拦截请求
```

### 2. 详细加载步骤

#### 步骤 1: spring.factories 文件加载
- **时机**: Spring Boot 应用启动时，在 `ApplicationContext` 初始化之前
- **位置**: `META-INF/spring.factories`
- **内容**: 
  ```properties
  org.springframework.boot.autoconfigure.EnableAutoConfiguration=\
  com.exchange.permissions.config.PermissionConfig
  ```
- **说明**: Spring Boot 会自动扫描所有 jar 包中的 `META-INF/spring.factories` 文件

#### 步骤 2: PermissionConfig 类加载
- **时机**: Spring Boot 自动配置阶段（`@EnableAutoConfiguration` 生效时）
- **条件**: 
  - 应用依赖了 `common-permissions` 模块
  - Spring Boot 自动配置功能已启用（默认启用）
- **注解**: `@Configuration` 标记为配置类

#### 步骤 3: 配置文件加载
- **时机**: `PermissionConfig` 实例化时，通过 `@Value` 注解注入
- **配置文件位置**: 
  - `application.yml` / `application.properties`
  - `application-{profile}.yml` / `application-{profile}.properties`
- **配置项**:
  ```yaml
  Exchange:
    permissions:
      exclude-paths: /error,/actuator/**,/health
      token-exclude-paths: /api/v10/public/**
      sign-exclude-paths: /api/v1/**,/api/v2/**
  ```

#### 步骤 4: TokenInterceptor 注入
- **时机**: `PermissionConfig` 实例化时，通过 `@Autowired` 注入
- **条件**: `TokenInterceptor` 必须被 Spring 管理（已使用 `@Component` 注解）

#### 步骤 5: 拦截器注册
- **时机**: Spring MVC 初始化时，调用 `addInterceptors()` 方法
- **方法**: `WebMvcConfigurer.addInterceptors(InterceptorRegistry registry)`
- **执行顺序**: 在 Spring MVC 的 `DispatcherServlet` 初始化之后，但在第一次请求处理之前

### 3. 配置加载顺序

```
1. 读取 spring.factories
   ↓
2. 加载 PermissionConfig 类
   ↓
3. 读取配置文件（application.yml）
   ↓
4. 注入配置值到 @Value 字段
   ↓
5. 注入 TokenInterceptor
   ↓
6. 调用 addInterceptors() 注册拦截器
   ↓
7. 拦截器开始工作
```

### 4. 验证加载是否成功

#### 方法 1: 查看启动日志
如果拦截器加载成功，在第一次请求时会看到日志：
```
拦截请求: GET /api/v10/user/info
```

#### 方法 2: 检查 Spring Bean
在应用启动后，可以通过以下方式验证：
```java
@Autowired
private ApplicationContext applicationContext;

// 检查 PermissionConfig 是否存在
PermissionConfig config = applicationContext.getBean(PermissionConfig.class);

// 检查 TokenInterceptor 是否存在
TokenInterceptor interceptor = applicationContext.getBean(TokenInterceptor.class);
```

#### 方法 3: 测试拦截器
发送一个请求，如果拦截器生效：
- 缺少 token 的请求会返回 401
- 缺少 sign 的请求（v10+）会返回 400
- 请求时间超出范围的请求会返回 408

### 5. 常见问题

#### 问题 1: 拦截器没有生效
**原因**: 
- 缺少 `spring.factories` 文件
- 应用没有依赖 `common-permissions` 模块
- Spring Boot 自动配置被禁用

**解决**: 
- 确保 `META-INF/spring.factories` 文件存在
- 检查 `pom.xml` 中是否添加了依赖
- 检查是否有 `@SpringBootApplication(exclude = {...})` 排除了自动配置

#### 问题 2: 配置不生效
**原因**: 
- 配置文件路径不正确
- 配置项名称错误
- 配置文件没有被加载

**解决**: 
- 确保配置文件在 `src/main/resources` 目录下
- 检查配置项名称是否为 `exchange.permissions.*`
- 检查是否使用了正确的 profile

#### 问题 3: TokenInterceptor 注入失败
**原因**: 
- `TokenInterceptor` 没有被 Spring 管理
- 缺少必要的依赖（如 `StringRedisTemplate`）

**解决**: 
- 确保 `TokenInterceptor` 有 `@Component` 注解
- 确保 `common-redis` 模块已正确配置

## 配置说明

详见 `application-permissions.yml.example` 文件。

## 使用示例

在 `application.yml` 中添加配置：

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

