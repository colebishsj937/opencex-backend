# Common XXL-Job 公共组件

统一的 XXL-Job 分布式任务调度配置组件。

## 功能特性

- ✅ 自动配置 XXL-Job Executor
- ✅ 支持通过配置文件灵活配置
- ✅ 开箱即用，无需重复编写配置代码

## 使用方式

### 1. 添加依赖

在 `pom.xml` 中添加：

```xml
<dependency>
    <groupId>com.exchange</groupId>
    <artifactId>common-xxljob</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### 2. 配置参数

在 Nacos 的 `common.yaml` 或项目的配置文件中添加：

```yaml
xxl:
  job:
    enabled: true                                      # 是否启用（默认true）
    admin:
      addresses: http://127.0.0.1:8080/xxl-job-admin  # 调度中心地址
    executor:
      appname: futures-api                             # 执行器名称（必填）
      address:                                          # 执行器地址（可选，为空自动获取）
      ip:                                               # 执行器 IP（可选，为空自动获取）
      port: 9999                                        # 执行器端口
      logpath: /data/applogs/xxl-job/jobhandler       # 日志路径
      logretentiondays: 30                             # 日志保留天数
    accessToken:                                       # 访问令牌（可选，与调度中心保持一致）
```

### 3. 编写 Job Handler

```java
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SampleJob {

    /**
     * 简单任务示例
     */
    @XxlJob("sampleJobHandler")
    public void executeTask() {
        log.info("XXL-Job 任务执行开始");
        
        // 业务逻辑
        
        log.info("XXL-Job 任务执行完成");
    }

    /**
     * 带参数的任务示例
     */
    @XxlJob("sampleJobWithParam")
    public void executeTaskWithParam() {
        String param = XxlJobHelper.getJobParam();
        log.info("任务参数: {}", param);
        
        // 使用参数的业务逻辑
    }
}
```

### 4. 在 XXL-Job 管理后台配置任务

1. 登录 XXL-Job Admin 管理后台
2. 执行器管理 → 新增执行器（AppName 要与配置的 `appname` 一致）
3. 任务管理 → 新增任务
   - JobHandler: `sampleJobHandler` (与 @XxlJob 注解的值对应)
   - 调度配置: Cron 表达式
   - 其他参数按需配置

## 配置说明

| 配置项 | 说明 | 默认值 | 必填 |
|--------|------|--------|------|
| `xxl.job.enabled` | 是否启用 XXL-Job | true | 否 |
| `xxl.job.admin.addresses` | 调度中心地址 | http://127.0.0.1:8080/xxl-job-admin | 是 |
| `xxl.job.executor.appname` | 执行器名称 | default-executor | 是 |
| `xxl.job.executor.address` | 执行器地址 | 空（自动获取） | 否 |
| `xxl.job.executor.ip` | 执行器IP | 空（自动获取） | 否 |
| `xxl.job.executor.port` | 执行器端口 | 9999 | 否 |
| `xxl.job.executor.logpath` | 日志路径 | /data/applogs/xxl-job/jobhandler | 否 |
| `xxl.job.executor.logretentiondays` | 日志保留天数 | 30 | 否 |
| `xxl.job.accessToken` | 访问令牌 | 空 | 否 |

## 禁用方式

如果不需要使用 XXL-Job，可以通过以下方式禁用：

```yaml
xxl:
  job:
    enabled: false
```

## 版本要求

- Spring Boot: 2.7.x+
- XXL-Job: 2.4.1

## 更多信息

- XXL-Job 官方文档: https://www.xuxueli.com/xxl-job/
- XXL-Job GitHub: https://github.com/xuxueli/xxl-job

