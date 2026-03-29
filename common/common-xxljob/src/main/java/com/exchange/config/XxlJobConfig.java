package com.exchange.config;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * XXL-Job 公共配置
 * 
 * 使用方式：
 * 1. 在 pom.xml 中引入此模块：
 *    <dependency>
 *        <groupId>com.exchange</groupId>
 *        <artifactId>common-xxljob</artifactId>
 *    </dependency>
 * 
 * 2. 在 Nacos 配置中心添加以下配置（可在 common.yaml 中配置）：
 *    xxl:
 *      job:
 *        admin:
 *          addresses: http://127.0.0.1:8080/xxl-job-admin  # 调度中心地址
 *        executor:
 *          appname: futures-api                             # 执行器名称
 *          address:                                          # 执行器地址（可选）
 *          ip:                                               # 执行器 IP（可选）
 *          port: 9999                                        # 执行器端口
 *          logpath: /data/applogs/xxl-job/jobhandler       # 日志路径
 *          logretentiondays: 30                             # 日志保留天数
 *        accessToken:                                       # 访问令牌（可选）
 * 
 * 3. 在 Job Handler 类上添加注解：
 *    @XxlJob("taskName")
 *    public void executeTask() {
 *        // 任务逻辑
 *    }
 * 
 * @author Exchange
 * @version 1.0.0
 */
@Slf4j
@Configuration
@ConditionalOnProperty(prefix = "xxl.job", name = "enabled", havingValue = "true", matchIfMissing = true)
public class XxlJobConfig {

    @Value("${xxl.job.admin.addresses:http://127.0.0.1:8080/xxl-job-admin}")
    private String adminAddresses;

    @Value("${xxl.job.executor.appname:default-executor}")
    private String appname;

    @Value("${xxl.job.executor.address:}")
    private String address;

    @Value("${xxl.job.executor.ip:}")
    private String ip;

    @Value("${xxl.job.executor.port:9999}")
    private int port;

    @Value("${xxl.job.executor.logpath:/data/applogs/xxl-job/jobhandler}")
    private String logPath;

    @Value("${xxl.job.executor.logretentiondays:30}")
    private int logRetentionDays;

    @Value("${xxl.job.accessToken:}")
    private String accessToken;

    @Bean
    public XxlJobSpringExecutor xxlJobExecutor() {
        log.info(">>>>>>>>>>> XXL-Job 配置初始化开始 <<<<<<<<<<<<");
        
        XxlJobSpringExecutor xxlJobSpringExecutor = new XxlJobSpringExecutor();
        xxlJobSpringExecutor.setAdminAddresses(adminAddresses);
        xxlJobSpringExecutor.setAppname(appname);
        xxlJobSpringExecutor.setAddress(address);
        xxlJobSpringExecutor.setIp(ip);
        xxlJobSpringExecutor.setPort(port);
        xxlJobSpringExecutor.setAccessToken(accessToken);
        xxlJobSpringExecutor.setLogPath(logPath);
        xxlJobSpringExecutor.setLogRetentionDays(logRetentionDays);

        log.info("XXL-Job Executor 配置：");
        log.info("  - Admin Addresses: {}", adminAddresses);
        log.info("  - Appname: {}", appname);
        log.info("  - Port: {}", port);
        log.info("  - Log Path: {}", logPath);
        log.info(">>>>>>>>>>> XXL-Job 配置初始化完成 <<<<<<<<<<<<");

        return xxlJobSpringExecutor;
    }
}

