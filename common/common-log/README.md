# Common Log 模块

统一的日志配置模块，支持 Log4j2 日志框架，并集成 BytePlus TLS（Torch Log Service）日志上传功能。

## 功能特性

- ✅ 统一的 Log4j2 配置
- ✅ 控制台和文件日志输出
- ✅ 按级别分离日志文件（INFO、WARN、ERROR）
- ✅ 日志文件滚动（按日期和大小）
- ✅ 异步日志提升性能
- ✅ **BytePlus TLS 日志上传支持**

## BytePlus TLS 集成

### 配置说明

BytePlus TLS Appender 支持通过系统属性或环境变量进行配置。配置项如下：

| 配置项 | 系统属性 | 环境变量 | 说明 | 必填 |
|--------|---------|---------|------|------|
| 启用状态 | `byteplus.tls.enabled` | `BYTEPLUS_TLS_ENABLED` | 是否启用 BytePlus TLS | 否（默认 false） |
| 服务端点 | `byteplus.tls.endpoint` | `BYTEPLUS_TLS_ENDPOINT` | TLS 服务端点地址 | 是 |
| 访问密钥 ID | `byteplus.tls.accessKeyId` | `BYTEPLUS_TLS_ACCESS_KEY_ID` | BytePlus 访问密钥 ID | 是 |
| 访问密钥 Secret | `byteplus.tls.accessKeySecret` | `BYTEPLUS_TLS_ACCESS_KEY_SECRET` | BytePlus 访问密钥 Secret | 是 |
| 区域 | `byteplus.tls.region` | `BYTEPLUS_TLS_REGION` | 服务区域（默认：ap-southeast-1） | 否 |
| 项目 ID | `byteplus.tls.projectId` | `BYTEPLUS_TLS_PROJECT_ID` | TLS 项目 ID | 是 |
| 主题 ID | `byteplus.tls.topicId` | `BYTEPLUS_TLS_TOPIC_ID` | TLS 主题 ID | 是 |
| 批量大小 | `byteplus.tls.batchSize` | `BYTEPLUS_TLS_BATCH_SIZE` | 批量发送日志数量（默认：100） | 否 |
| 刷新间隔 | `byteplus.tls.flushIntervalSeconds` | `BYTEPLUS_TLS_FLUSH_INTERVAL_SECONDS` | 刷新间隔秒数（默认：5） | 否 |

### 使用方式

#### 方式一：通过系统属性配置

在启动应用时添加 JVM 参数：

```bash
java -jar your-app.jar \
  -Dbyteplus.tls.enabled=true \
  -Dbyteplus.tls.endpoint=https://tls.volcengineapi.com \
  -Dbyteplus.tls.accessKeyId=your-access-key-id \
  -Dbyteplus.tls.accessKeySecret=your-access-key-secret \
  -Dbyteplus.tls.region=ap-southeast-1 \
  -Dbyteplus.tls.projectId=your-project-id \
  -Dbyteplus.tls.topicId=your-topic-id \
  -Dbyteplus.tls.batchSize=100 \
  -Dbyteplus.tls.flushIntervalSeconds=5
```

#### 方式二：通过环境变量配置

```bash
export BYTEPLUS_TLS_ENABLED=true
export BYTEPLUS_TLS_ENDPOINT=https://tls.volcengineapi.com
export BYTEPLUS_TLS_ACCESS_KEY_ID=your-access-key-id
export BYTEPLUS_TLS_ACCESS_KEY_SECRET=your-access-key-secret
export BYTEPLUS_TLS_REGION=ap-southeast-1
export BYTEPLUS_TLS_PROJECT_ID=your-project-id
export BYTEPLUS_TLS_TOPIC_ID=your-topic-id
export BYTEPLUS_TLS_BATCH_SIZE=100
export BYTEPLUS_TLS_FLUSH_INTERVAL_SECONDS=5

java -jar your-app.jar
```

#### 方式三：通过 Spring Boot 配置文件

在 `application.yml` 或 `application.properties` 中配置：

```yaml
byteplus:
  tls:
    enabled: true
    endpoint: https://tls.volcengineapi.com
    access-key-id: your-access-key-id
    access-key-secret: your-access-key-secret
    region: ap-southeast-1
    project-id: your-project-id
    topic-id: your-topic-id
    batch-size: 100
    flush-interval-seconds: 5
```

然后在代码中通过 `@ConfigurationProperties` 注入配置（需要添加配置类）。

### 日志格式

发送到 BytePlus TLS 的日志包含以下字段：

- `level`: 日志级别（INFO、WARN、ERROR 等）
- `logger`: Logger 名称
- `thread`: 线程名称
- `message`: 日志消息
- `exception`: 异常堆栈信息（如果有）
- `mdc.*`: MDC（Mapped Diagnostic Context）上下文信息
- `ndc`: NDC（Nested Diagnostic Context）上下文信息

### 性能优化

- **异步发送**：日志通过异步队列发送，不会阻塞应用主线程
- **批量发送**：日志会批量发送到 BytePlus TLS，减少网络请求次数
- **自动刷新**：支持按时间间隔自动刷新，确保日志及时上传
- **队列缓冲**：使用内存队列缓冲日志，避免日志丢失

### 注意事项

1. **配置验证**：如果未配置必要的参数（endpoint、accessKeyId、accessKeySecret、projectId、topicId），Appender 将不会初始化，但不会影响其他日志输出。

2. **队列溢出**：当日志产生速度过快，队列满时，新的日志会被丢弃，并在日志中记录警告信息。

3. **网络异常**：网络异常时，日志发送失败会在日志中记录错误信息，但不会影响应用运行。

4. **关闭应用**：应用关闭时，会等待最多 10 秒来发送剩余的日志。

## 依赖说明

本模块依赖以下组件：

- Spring Boot Log4j2 Starter
- Log4j2 Core & API
- Disruptor（异步日志）
- BytePlus TLS SDK（volc-sdk-java）

## 参考文档

- [BytePlus TLS SDK for Java 文档](https://docs.byteplus.com/en/docs/tls/tls_sdk_for_java_overview)
- [Log4j2 官方文档](https://logging.apache.org/log4j/2.x/)
