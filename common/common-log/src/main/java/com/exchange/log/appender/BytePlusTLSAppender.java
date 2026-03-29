package com.exchange.log.appender;

import com.volcengine.model.tls.LogItem;
import com.volcengine.model.tls.producer.CallBack;
import com.volcengine.model.tls.producer.ProducerConfig;
import com.volcengine.model.tls.producer.Result;
import com.volcengine.service.tls.Producer;
import com.volcengine.service.tls.ProducerImpl;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.Layout;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.config.plugins.Plugin;
import org.apache.logging.log4j.core.config.plugins.PluginAttribute;
import org.apache.logging.log4j.core.config.plugins.PluginElement;
import org.apache.logging.log4j.core.config.plugins.PluginFactory;
import org.apache.logging.log4j.status.StatusLogger;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * BytePlus TLS Log4j2 Appender (SDK 实现)
 * 使用 BytePlus TLS SDK 发送日志
 * 
 * @author Exchange
 */
@Plugin(name = "BytePlusTLS", category = "Core", elementType = "appender", printObject = true)
public class BytePlusTLSAppender extends AbstractAppender {

    private static final org.apache.logging.log4j.Logger LOGGER = StatusLogger.getLogger();
    private static final org.slf4j.Logger SLF4J_LOGGER = org.slf4j.LoggerFactory.getLogger(BytePlusTLSAppender.class);

    private static final int DEFAULT_BATCH_SIZE = 100;
    private static final int DEFAULT_FLUSH_INTERVAL_SECONDS = 5;
    private static final int DEFAULT_QUEUE_SIZE = 1000;
    
    // 静态变量控制日志输出，避免重复创建时的冗余日志
    private static volatile boolean firstCreation = true;

    private volatile String endpoint;
    private volatile String accessKeyId;
    private volatile String accessKeySecret;
    private volatile String region;
    private volatile String projectId;
    private volatile String topicId;
    
    private BlockingQueue<LogEvent> logQueue;
    private Thread flushThread;
    private volatile boolean shutdown = false;
    private int batchSize;
    private int flushIntervalSeconds;
    private volatile boolean initialized = false;
    
    private volatile Producer producer;

    private BytePlusTLSAppender(String name, Filter filter, Layout<? extends Serializable> layout,
                               boolean ignoreExceptions, Property[] properties,
                               String endpoint, String accessKeyId, String accessKeySecret,
                               String region, String projectId, String topicId,
                               int batchSize, int flushIntervalSeconds) {
        super(name, filter, layout, ignoreExceptions, properties);
        this.endpoint = endpoint;
        this.accessKeyId = accessKeyId;
        this.accessKeySecret = accessKeySecret;
        this.region = region;
        this.projectId = projectId;
        this.topicId = topicId;
        this.batchSize = batchSize > 0 ? batchSize : DEFAULT_BATCH_SIZE;
        this.flushIntervalSeconds = flushIntervalSeconds > 0 ? flushIntervalSeconds : DEFAULT_FLUSH_INTERVAL_SECONDS;
        
        // 检查配置是否完整，如果完整则标记为已初始化
        this.initialized = !isEmpty(endpoint) && !isEmpty(accessKeyId) && 
                          !isEmpty(accessKeySecret) && !isEmpty(region) &&
                          !isEmpty(projectId) && !isEmpty(topicId);
        
        this.logQueue = new LinkedBlockingQueue<>(DEFAULT_QUEUE_SIZE);
        
        startFlushThread();
    }

    /**
     * 重写 start() 方法，在启动时尝试从系统属性加载配置并初始化 Producer
     */
    @Override
    public void start() {
        super.start();
        
        // 只在首次创建或配置完整时输出日志
        boolean shouldLog = firstCreation || initialized;
        
        if (shouldLog) {
            SLF4J_LOGGER.debug("BytePlus TLS Appender [{}] 启动 - 初始化状态: {}", getName(), 
                    initialized ? "完整配置" : "等待配置");
        }
        
        // 如果未初始化，尝试从系统属性加载配置
        if (!initialized) {
            if (tryInitializeFromSystemProperties()) {
                initializeProducer();
            }
        } else {
            initializeProducer();
        }
    }

    /**
     * 初始化 Producer
     * 参照 BytePlus SDK 示例代码：https://github.com/volcengine/volc-sdk-java/blob/main/example/src/main/java/com/volcengine/example/tls/demo/ProducerDemo.java
     */
    private synchronized void initializeProducer() {
        if (producer != null) {
            return;
        }
        
        if (!initialized) {
            return;
        }
        
        try {
            SLF4J_LOGGER.debug("初始化 BytePlus TLS Producer (region: {}, projectId: {})", region, projectId);
            
            // 创建 ProducerConfig（参照示例代码）
            // 推荐通过环境变量动态获取火山引擎密钥等身份认证信息，以免AccessKey硬编码引发数据安全风险
            // 使用STS时，ak和sk均使用临时密钥，且设置VOLCENGINE_TOKEN；不使用STS时，VOLCENGINE_TOKEN部分传null
            ProducerConfig producerConfig = new ProducerConfig(
                    endpoint,
                    region,
                    accessKeyId,
                    accessKeySecret,
                    null // token，如果不使用 STS 可以传 null
            );
            
            // 实例化并启动Producer（参照示例代码）
            producer = new ProducerImpl(producerConfig);
            producer.start();
            
        } catch (com.volcengine.model.tls.exception.LogException e) {
            SLF4J_LOGGER.error("初始化 BytePlus TLS Producer 失败: {}", e.getMessage());
        } catch (Exception e) {
            SLF4J_LOGGER.error("初始化 BytePlus TLS Producer 失败: {}", e.getMessage());
        }
    }

    /**
     * 尝试从系统属性或环境变量加载配置
     * 参照示例代码，推荐通过环境变量动态获取配置，以免硬编码引发数据安全风险
     */
    private synchronized boolean tryInitializeFromSystemProperties() {
        if (initialized) {
            return true;
        }
        
        // 优先从环境变量读取，其次从系统属性读取（参照示例代码）
        if (isEmpty(endpoint)) {
            endpoint = System.getenv("VOLCENGINE_ENDPOINT");
            if (isEmpty(endpoint)) {
                endpoint = System.getProperty("byteplus.tls.endpoint");
            }
        }
        if (isEmpty(accessKeyId)) {
            accessKeyId = System.getenv("VOLCENGINE_ACCESS_KEY_ID");
            if (isEmpty(accessKeyId)) {
                accessKeyId = System.getProperty("byteplus.tls.accessKeyId");
            }
        }
        if (isEmpty(accessKeySecret)) {
            accessKeySecret = System.getenv("VOLCENGINE_ACCESS_KEY_SECRET");
            if (isEmpty(accessKeySecret)) {
                accessKeySecret = System.getProperty("byteplus.tls.accessKeySecret");
            }
        }
        if (isEmpty(region)) {
            region = System.getenv("VOLCENGINE_REGION");
            if (isEmpty(region)) {
                region = System.getProperty("byteplus.tls.region", "ap-southeast-1");
            }
        }
        if (isEmpty(projectId)) {
            projectId = System.getProperty("byteplus.tls.projectId");
        }
        if (isEmpty(topicId)) {
            topicId = System.getProperty("byteplus.tls.topicId");
        }
        
        // 检查配置是否完整
        boolean configComplete = !isEmpty(endpoint) && !isEmpty(accessKeyId) && 
                                 !isEmpty(accessKeySecret) && !isEmpty(region) &&
                                 !isEmpty(projectId) && !isEmpty(topicId);
        
        if (configComplete) {
            initialized = true;
            SLF4J_LOGGER.debug("BytePlus TLS Appender 配置已加载完成");
            return true;
        }
        
        return false;
    }

    /**
     * 启动刷新线程，定期批量发送日志
     */
    private void startFlushThread() {
        flushThread = new Thread(() -> {
            List<LogEvent> batch = new ArrayList<>();
            long lastFlushTime = System.currentTimeMillis();
            
            SLF4J_LOGGER.debug("BytePlus TLS 批量刷新线程已启动 - batchSize: {}, flushIntervalSeconds: {}", batchSize, flushIntervalSeconds);
            
            while (!shutdown || !logQueue.isEmpty()) {
                try {
                    // 使用较短的超时时间，以便更频繁地检查是否需要刷新
                    LogEvent event = logQueue.poll(500, TimeUnit.MILLISECONDS);
                    
                    if (event != null) {
                        batch.add(event);
                        SLF4J_LOGGER.trace("从队列取出日志添加到批次 - Logger: {}, Level: {}, BatchSize: {}", 
                                event.getLoggerName(), event.getLevel(), batch.size());
                    }
                    
                    long currentTime = System.currentTimeMillis();
                    long timeSinceLastFlush = currentTime - lastFlushTime;
                    boolean shouldFlush = batch.size() >= batchSize 
                            || (timeSinceLastFlush >= flushIntervalSeconds * 1000L && !batch.isEmpty());
                    
                    if (shouldFlush && !batch.isEmpty()) {
                        SLF4J_LOGGER.debug("触发批量发送 - BatchSize: {}, QueueSize: {}, TimeSinceLastFlush: {}ms", 
                                batch.size(), logQueue.size(), timeSinceLastFlush);
                        flushLogs(batch);
                        batch.clear();
                        lastFlushTime = currentTime;
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    SLF4J_LOGGER.error("批量刷新线程发生异常", e);
                    LOGGER.error("Error in flush thread", e);
                }
            }
            
            // 关闭前发送剩余的日志
            if (!batch.isEmpty()) {
                SLF4J_LOGGER.debug("关闭前发送剩余的 {} 条日志", batch.size());
                flushLogs(batch);
            }
        }, "BytePlusTLS-SDK-FlushThread");
        
        flushThread.setDaemon(true);
        flushThread.start();
    }
    
    /**
     * 强制刷新队列中的所有日志（用于测试或紧急情况）
     * 注意：此方法会阻塞直到所有日志都被发送
     */
    public void flush() {
        if (producer == null || shutdown) {
            SLF4J_LOGGER.warn("Producer 未初始化或 Appender 已关闭，无法刷新日志");
            return;
        }
        
        SLF4J_LOGGER.debug("开始强制刷新 BytePlus TLS 日志队列，当前队列大小: {}", logQueue.size());
        
        List<LogEvent> batch = new ArrayList<>();
        int flushedCount = 0;
        
        // 从队列中取出所有日志
        while (!logQueue.isEmpty()) {
            LogEvent event = logQueue.poll();
            if (event != null) {
                batch.add(event);
            }
        }
        
        // 如果批次不为空，立即发送
        if (!batch.isEmpty()) {
            SLF4J_LOGGER.debug("强制刷新 {} 条日志", batch.size());
            flushLogs(batch);
            flushedCount = batch.size();
        }
        
        SLF4J_LOGGER.debug("强制刷新完成，共刷新 {} 条日志", flushedCount);
    }

    @Override
    public void append(LogEvent event) {
        if (shutdown) {
            return;
        }
        
        // 如果未初始化，尝试从系统属性加载配置
        if (!initialized) {
            if (!tryInitializeFromSystemProperties()) {
                return;
            }
            // 配置加载成功后，初始化 Producer
            initializeProducer();
            if (producer != null) {
                SLF4J_LOGGER.debug("BytePlus TLS Appender 配置已加载，开始处理日志");
            }
        }
        
        // 如果 Producer 未初始化，跳过日志
        if (producer == null) {
            return;
        }
        
        // 将日志添加到队列
        boolean offered = logQueue.offer(event);
        if (!offered) {
            SLF4J_LOGGER.warn("BytePlus TLS 日志队列已满 (size: {}), 丢弃日志", logQueue.size());
        }
    }

    /**
     * 批量刷新日志到 BytePlus TLS
     */
    private void flushLogs(List<LogEvent> events) {
        if (events.isEmpty()) {
            return;
        }
        
        if (producer == null) {
            SLF4J_LOGGER.warn("Producer 未初始化，无法发送 {} 条日志", events.size());
            return;
        }
        
        try {
            SLF4J_LOGGER.debug("开始发送 {} 条日志到 BytePlus TLS", events.size());
            // 构建日志项列表
            List<LogItem> logItems = new ArrayList<>();
            
            for (LogEvent event : events) {
                LogItem logItem = new LogItem();
                logItem.setTime(event.getTimeMillis());
                
                // 添加基本日志信息
                logItem.addContent("level", event.getLevel().toString());
                logItem.addContent("logger", event.getLoggerName());
                logItem.addContent("thread", event.getThreadName());
                logItem.addContent("message", event.getMessage().getFormattedMessage());
                
                // 添加异常信息
                if (event.getThrown() != null) {
                    logItem.addContent("exception", getStackTrace(event.getThrown()));
                }
                
                // 添加 MDC 上下文信息
                String clientIp = null;
                if (event.getContextData() != null && event.getContextData().size() > 0) {
                    event.getContextData().forEach((key, value) -> {
                        logItem.addContent("mdc." + key, String.valueOf(value));
                    });
                    // 从 MDC 中获取客户端 IP
                    clientIp = event.getContextData().getValue("clientIp");
                }
                
                // 添加线程上下文栈信息
                if (event.getContextStack() != null && event.getContextStack().size() > 0) {
                    logItem.addContent("ndc", event.getContextStack().toString());
                }
                
                // 添加客户端 IP 作为标签（BytePlus TLS 的 __tag__:__client_ip__）
                if (clientIp != null && !clientIp.isEmpty()) {
                    logItem.addContent("__tag__:__client_ip__", clientIp);
                } else {
                    // 如果没有客户端 IP，使用服务器 IP（兼容非 Web 应用场景）
                    try {
                        String serverIp = java.net.InetAddress.getLocalHost().getHostAddress();
                        logItem.addContent("__tag__:__client_ip__", serverIp);
                    } catch (Exception e) {
                        // 忽略异常
                    }
                }
                
                logItems.add(logItem);
            }
            
            // 使用 SDK 发送日志（参照示例代码）
            // 请根据您的需要，填写topicId、source、filename
            // 如果您不需要回调处理，Producer提供的sendLogV2和sendLogsV2接口的callback参数传入null即可
            String source = "log4j2";
            String filename = "application.log";
            
            producer.sendLogsV2(null, topicId, source, filename, logItems, new CallBack() {
                @Override
                public void onComplete(Result result) {
                    if (result.isSuccess()) {
                        SLF4J_LOGGER.debug("成功发送 {} 条日志到 BytePlus TLS (topicId: {})", logItems.size(), topicId);
                    } else {
                        String errorMsg = getErrorMessage(result);
                        SLF4J_LOGGER.error("发送 {} 条日志到 BytePlus TLS 失败: {}", logItems.size(), errorMsg);
                    }
                }
            });
            
        } catch (Exception e) {
            SLF4J_LOGGER.error("发送日志到 BytePlus TLS 时发生异常", e);
        }
    }

    /**
     * 安全地获取 Result 对象的错误信息
     * 兼容 volc-sdk-java 不同版本的 API
     */
    private String getErrorMessage(Result result) {
        if (result == null) {
            return "Result is null";
        }
        
        try {
            // 尝试使用 getException() 方法（某些版本可能有）
            java.lang.reflect.Method getExceptionMethod = result.getClass().getMethod("getException");
            Throwable exception = (Throwable) getExceptionMethod.invoke(result);
            if (exception != null) {
                return exception.getMessage();
            }
        } catch (Exception e) {
            // getException() 方法不存在，继续尝试其他方法
        }
        
        try {
            // 尝试使用 getErrorMessage() 方法
            java.lang.reflect.Method getErrorMessageMethod = result.getClass().getMethod("getErrorMessage");
            String errorMsg = (String) getErrorMessageMethod.invoke(result);
            if (errorMsg != null && !errorMsg.isEmpty()) {
                return errorMsg;
            }
        } catch (Exception e) {
            // getErrorMessage() 方法不存在，继续尝试其他方法
        }
        
        try {
            // 尝试使用 getErrorCode() 方法
            java.lang.reflect.Method getErrorCodeMethod = result.getClass().getMethod("getErrorCode");
            String errorCode = String.valueOf(getErrorCodeMethod.invoke(result));
            if (errorCode != null && !errorCode.isEmpty() && !errorCode.equals("null")) {
                return "Error code: " + errorCode;
            }
        } catch (Exception e) {
            // getErrorCode() 方法不存在
        }
        
        // 如果以上方法都不可用，使用 toString()
        return result.toString();
    }

    /**
     * 获取异常堆栈信息
     */
    private String getStackTrace(Throwable throwable) {
        java.io.StringWriter sw = new java.io.StringWriter();
        java.io.PrintWriter pw = new java.io.PrintWriter(sw);
        throwable.printStackTrace(pw);
        return sw.toString();
    }

    /**
     * 检查字符串是否为空
     */
    private static boolean isEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }
    
    /**
     * 解析属性占位符
     * 如果值是占位符格式（如 ${sys:key:default} 或 ${BYTEPLUS_TLS_ENDPOINT}），则解析为实际值
     * 
     * @param value 属性值，可能是占位符或实际值
     * @param systemPropertyKey 系统属性键名
     * @param defaultValue 默认值
     * @return 解析后的值
     */
    private static String resolveProperty(String value, String systemPropertyKey, String defaultValue) {
        if (isEmpty(value)) {
            return defaultValue;
        }
        
        // 如果值包含占位符格式（${sys:...} 或 ${BYTEPLUS_TLS_...}），说明 Log4j2 属性没有被解析
        // 这种情况下，从系统属性读取实际值
        if (value.contains("${sys:") || value.contains("${BYTEPLUS_TLS_")) {
            if (systemPropertyKey != null) {
                String resolved = System.getProperty(systemPropertyKey);
                if (resolved != null && !resolved.isEmpty()) {
                    return resolved;
                }
            }
            // 如果系统属性不存在，返回默认值或空字符串
            return defaultValue != null ? defaultValue : "";
        }
        
        // 如果值不是占位符，直接返回
        return value;
    }

    @Override
    public void stop() {
        shutdown = true;
        
        SLF4J_LOGGER.info("=== BytePlus TLS Appender [{}] 开始关闭 ===", getName());
        
        // 等待刷新线程完成，确保所有日志都已发送
        if (flushThread != null) {
            try {
                SLF4J_LOGGER.debug("等待刷新线程完成...");
                flushThread.join(5000);
                SLF4J_LOGGER.debug("刷新线程已完成");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                SLF4J_LOGGER.warn("等待刷新线程时被中断");
            }
        }
        
        // 关闭 Producer（参照示例代码）
        if (producer != null) {
            try {
                SLF4J_LOGGER.info("正在关闭 BytePlus TLS Producer...");
                producer.close();
                SLF4J_LOGGER.info("✓ BytePlus TLS Producer 已关闭");
            } catch (Exception e) {
                SLF4J_LOGGER.error("✗ 关闭 BytePlus TLS Producer 时发生错误", e);
            }
        }
        
        super.stop();
        SLF4J_LOGGER.info("=== BytePlus TLS Appender [{}] 关闭完成 ===", getName());
    }

    /**
     * 创建 Appender 的工厂方法
     */
    @PluginFactory
    public static BytePlusTLSAppender createAppender(
            @PluginAttribute("name") String name,
            @PluginElement("Filter") Filter filter,
            @PluginElement("Layout") Layout<? extends Serializable> layout,
            @PluginAttribute("ignoreExceptions") boolean ignoreExceptions,
            @PluginAttribute("endpoint") String endpoint,
            @PluginAttribute("accessKeyId") String accessKeyId,
            @PluginAttribute("accessKeySecret") String accessKeySecret,
            @PluginAttribute("region") String region,
            @PluginAttribute("projectId") String projectId,
            @PluginAttribute("topicId") String topicId,
            @PluginAttribute("batchSize") String batchSizeStr,
            @PluginAttribute("flushIntervalSeconds") String flushIntervalSecondsStr) {
        
        if (isEmpty(name)) {
            LOGGER.error("BytePlusTLS Appender name cannot be empty");
            return null;
        }
        
        // 解析属性占位符（如果 Log4j2 没有自动解析）
        endpoint = resolveProperty(endpoint, "byteplus.tls.endpoint", null);
        accessKeyId = resolveProperty(accessKeyId, "byteplus.tls.accessKeyId", null);
        accessKeySecret = resolveProperty(accessKeySecret, "byteplus.tls.accessKeySecret", null);
        region = resolveProperty(region, "byteplus.tls.region", "ap-southeast-1");
        projectId = resolveProperty(projectId, "byteplus.tls.projectId", null);
        topicId = resolveProperty(topicId, "byteplus.tls.topicId", null);
        
        // 如果配置为空，尝试从系统属性或环境变量中读取
        if (isEmpty(endpoint)) {
            endpoint = System.getenv("VOLCENGINE_ENDPOINT");
            if (isEmpty(endpoint)) {
                endpoint = System.getProperty("byteplus.tls.endpoint");
            }
        }
        if (isEmpty(accessKeyId)) {
            accessKeyId = System.getenv("VOLCENGINE_ACCESS_KEY_ID");
            if (isEmpty(accessKeyId)) {
                accessKeyId = System.getProperty("byteplus.tls.accessKeyId");
            }
        }
        if (isEmpty(accessKeySecret)) {
            accessKeySecret = System.getenv("VOLCENGINE_ACCESS_KEY_SECRET");
            if (isEmpty(accessKeySecret)) {
                accessKeySecret = System.getProperty("byteplus.tls.accessKeySecret");
            }
        }
        if (isEmpty(region)) {
            region = System.getenv("VOLCENGINE_REGION");
            if (isEmpty(region)) {
                region = System.getProperty("byteplus.tls.region", "ap-southeast-1");
            }
        }
        if (isEmpty(projectId)) {
            projectId = System.getProperty("byteplus.tls.projectId");
        }
        if (isEmpty(topicId)) {
            topicId = System.getProperty("byteplus.tls.topicId");
        }
        
        int batchSize = DEFAULT_BATCH_SIZE;
        if (!isEmpty(batchSizeStr)) {
            try {
                batchSize = Integer.parseInt(batchSizeStr);
            } catch (NumberFormatException e) {
                // 使用默认值
            }
        }
        
        int flushIntervalSeconds = DEFAULT_FLUSH_INTERVAL_SECONDS;
        if (!isEmpty(flushIntervalSecondsStr)) {
            try {
                flushIntervalSeconds = Integer.parseInt(flushIntervalSecondsStr);
            } catch (NumberFormatException e) {
                // 使用默认值
            }
        }
        
        // 检查配置是否完整
        boolean configComplete = !isEmpty(endpoint) && !isEmpty(accessKeyId) && 
                                 !isEmpty(accessKeySecret) && !isEmpty(region) &&
                                 !isEmpty(projectId) && !isEmpty(topicId);
        
        // 只在首次创建时输出日志
        if (firstCreation) {
            if (configComplete) {
                SLF4J_LOGGER.debug("BytePlus TLS Appender [{}] 创建 (完整配置)", name);
            } else {
                SLF4J_LOGGER.debug("BytePlus TLS Appender [{}] 创建 (延迟初始化)", name);
            }
            firstCreation = false;
        }
        
        // 创建 Appender（即使配置不完整也创建，支持延迟初始化）
        BytePlusTLSAppender appender = new BytePlusTLSAppender(name, filter, layout, ignoreExceptions, null,
                configComplete ? endpoint : null,
                configComplete ? accessKeyId : null,
                configComplete ? accessKeySecret : null,
                region != null ? region : "ap-southeast-1",
                configComplete ? projectId : null,
                configComplete ? topicId : null,
                batchSize, flushIntervalSeconds);
        
        return appender;
    }
}


