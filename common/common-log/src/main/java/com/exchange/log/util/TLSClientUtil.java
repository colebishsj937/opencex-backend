package com.exchange.log.util;

import com.volcengine.model.tls.ClientBuilder;
import com.volcengine.model.tls.ClientConfig;
import com.volcengine.model.tls.FullTextInfo;
import com.volcengine.model.tls.ProjectInfo;
import com.volcengine.model.tls.TopicInfo;
import com.volcengine.model.tls.request.CreateIndexRequest;
import com.volcengine.model.tls.request.CreateProjectRequest;
import com.volcengine.model.tls.request.CreateTopicRequest;
import com.volcengine.model.tls.request.DescribeProjectsRequest;
import com.volcengine.model.tls.request.DescribeTopicsRequest;
import com.volcengine.model.tls.response.CreateIndexResponse;
import com.volcengine.model.tls.response.CreateProjectResponse;
import com.volcengine.model.tls.response.CreateTopicResponse;
import com.volcengine.model.tls.response.DescribeProjectsResponse;
import com.volcengine.model.tls.response.DescribeTopicsResponse;
import com.volcengine.service.tls.TLSLogClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * TLS 客户端工具类
 * 用于创建和管理 TLS Project 和 Topic
 * 
 * @author Exchange
 */
public class TLSClientUtil {
    
    private static final Logger logger = LoggerFactory.getLogger(TLSClientUtil.class);
    
    /**
     * 根据项目名称获取项目ID，如果项目不存在则创建项目
     * 
     * @param endpoint TLS服务端点
     * @param region 区域
     * @param accessKeyId 访问密钥ID
     * @param accessKeySecret 访问密钥Secret
     * @param projectName 项目名称
     * @return 项目ID，如果获取或创建失败返回null
     */
    public static String getOrCreateProject(String endpoint, String region, 
                                            String accessKeyId, String accessKeySecret,
                                            String projectName) {
        if (isEmpty(endpoint) || isEmpty(region) || isEmpty(accessKeyId) 
            || isEmpty(accessKeySecret) || isEmpty(projectName)) {
            logger.warn("获取或创建Project失败：参数不完整");
            return null;
        }
        
        TLSLogClient client = null;
        try {
            // 创建ClientConfig配置对象（参照SDK源码和示例代码）
            ClientConfig clientConfig = new ClientConfig(endpoint, region, accessKeyId, accessKeySecret, null);
            // 使用ClientBuilder创建TLS客户端（参照BaseDemo.java和BaseTest.java）
            client = ClientBuilder.newClient(clientConfig);
            
            // 先尝试查询项目是否存在
            try {
                DescribeProjectsRequest describeRequest = new DescribeProjectsRequest();
                describeRequest.setProjectName(projectName);
                describeRequest.setPageNumber(1);
                describeRequest.setPageSize(100);
                
                DescribeProjectsResponse describeResponse = client.describeProjects(describeRequest);
                List<ProjectInfo> projects = describeResponse.getProjects();
                
                if (projects != null && !projects.isEmpty()) {
                    // 找到项目，返回项目ID
                    String projectId = projects.get(0).getProjectId();
                    logger.debug("找到已存在的Project: {} (ProjectId: {})", projectName, projectId);
                    return projectId;
                }
            } catch (Exception e) {
                logger.debug("查询Project失败，尝试创建: {}", e.getMessage());
            }
            
            // 项目不存在，尝试创建项目
            try {
                // 使用构造函数创建请求（参照TopicTest.java）
                CreateProjectRequest createRequest = new CreateProjectRequest(projectName, region, 
                        "Auto created by BytePlus TLS Auto Configuration");
                
                CreateProjectResponse createResponse = client.createProject(createRequest);
                String projectId = createResponse.getProjectId();
                logger.debug("成功创建Project: {} (ProjectId: {})", projectName, projectId);
                return projectId;
                
            } catch (Exception e) {
                String errorMsg = e.getMessage();
                if (errorMsg != null && (errorMsg.contains("already exists") 
                    || errorMsg.contains("已存在") 
                    || errorMsg.contains("ProjectAlreadyExist")
                    || errorMsg.contains("ProjectAlreadyExists"))) {
                    logger.warn("Project已存在但查询失败: {}，请检查配置", projectName);
                    return null;
                } else {
                    logger.error("创建Project失败: {}", errorMsg, e);
                    return null;
                }
            }
            
        } catch (Exception e) {
            logger.error("初始化TLS客户端失败: {}", e.getMessage(), e);
            return null;
        } finally {
            // 关闭客户端
            if (client != null) {
                try {
                    client.close();
                } catch (Exception e) {
                    logger.debug("关闭TLS客户端时出错: {}", e.getMessage());
                }
            }
        }
    }
    
    /**
     * 根据项目名称和应用名称创建Topic
     * 如果Topic已存在，则返回已存在的Topic ID
     * 
     * @param endpoint TLS服务端点
     * @param region 区域
     * @param accessKeyId 访问密钥ID
     * @param accessKeySecret 访问密钥Secret
     * @param projectName 项目名称
     * @param topicName Topic名称（应用名称）
     * @return Topic ID，如果创建失败返回null
     */
    public static String createTopicIfNotExists(String endpoint, String region, 
                                                 String accessKeyId, String accessKeySecret,
                                                 String projectName, String topicName) {
        if (isEmpty(endpoint) || isEmpty(region) || isEmpty(accessKeyId) 
            || isEmpty(accessKeySecret) || isEmpty(projectName) || isEmpty(topicName)) {
            logger.warn("创建Topic失败：参数不完整");
            return null;
        }
        
        // 先获取或创建项目
        String projectId = getOrCreateProject(endpoint, region, accessKeyId, accessKeySecret, projectName);
        if (isEmpty(projectId)) {
            logger.error("无法获取或创建Project: {}，无法创建Topic", projectName);
            return null;
        }
        
        TLSLogClient client = null;
        try {
            // 创建ClientConfig配置对象（参照SDK源码和示例代码）
            ClientConfig clientConfig = new ClientConfig(endpoint, region, accessKeyId, accessKeySecret, null);
            // 使用ClientBuilder创建TLS客户端（参照BaseDemo.java和BaseTest.java）
            client = ClientBuilder.newClient(clientConfig);
            
            // 尝试创建Topic
            try {
                CreateTopicRequest request = new CreateTopicRequest();
                request.setProjectId(projectId);
                request.setTopicName(topicName);
                // 设置默认参数
                request.setTtl(30); // 日志保存7天
                request.setShardCount(2); // 2个分片
                
                CreateTopicResponse response = client.createTopic(request);
                String topicId = response.getTopicId();
                logger.debug("成功创建Topic: {} (TopicId: {})", topicName, topicId);
                
                // 自动创建全文索引（参照IndexDemo.java）
                try {
                    // 创建全文索引：不区分大小写，使用常见分隔符，包含中文
                    // delimiter: 常见日志分隔符，包括空格、标点符号等
                    FullTextInfo fullTextInfo = new FullTextInfo(false, "!@#%^&*\"()-_=', <>/?|;:\\n\\t\\r\\", true);
                    CreateIndexRequest createIndexRequest = new CreateIndexRequest(topicId, fullTextInfo, null);
                    CreateIndexResponse createIndexResponse = client.createIndex(createIndexRequest);
                    logger.debug("成功创建全文索引 (TopicId: {})", topicId);
                } catch (Exception indexException) {
                    String indexErrorMsg = indexException.getMessage();
                    if (indexErrorMsg != null && (indexErrorMsg.contains("already exists") 
                        || indexErrorMsg.contains("已存在") 
                        || indexErrorMsg.contains("IndexAlreadyExist"))) {
                        logger.debug("全文索引已存在 (TopicId: {})", topicId);
                    } else {
                        logger.warn("创建全文索引失败 (TopicId: {}): {}", topicId, indexErrorMsg);
                        // 索引创建失败不影响Topic创建成功，继续返回topicId
                    }
                }
                
                return topicId;
                
            } catch (Exception e) {
                // 如果Topic已存在，可能会抛出异常，尝试查询Topic ID
                String errorMsg = e.getMessage();
                if (errorMsg != null && (errorMsg.contains("already exists") 
                    || errorMsg.contains("已存在") 
                    || errorMsg.contains("TopicAlreadyExist")
                    || errorMsg.contains("TopicAlreadyExists")
                    || errorMsg.contains("Topic " + topicName + " already exist"))) {
                    
                    logger.debug("Topic已存在: {}，尝试查询Topic ID", topicName);
                    
                    // 查询已存在的Topic，获取Topic ID（参照TopicTest.java）
                    try {
                        DescribeTopicsRequest describeTopicsRequest = new DescribeTopicsRequest();
                        describeTopicsRequest.setProjectId(projectId);
                        describeTopicsRequest.setTopicName(topicName);
                        describeTopicsRequest.setFullName(true); // 精确匹配Topic名称
                        describeTopicsRequest.setPageNumber(1);
                        describeTopicsRequest.setPageSize(100);
                        
                        DescribeTopicsResponse describeTopicsResponse = client.describeTopics(describeTopicsRequest);
                        List<TopicInfo> topics = describeTopicsResponse.getTopic();
                        
                        if (topics != null && !topics.isEmpty()) {
                            // 找到匹配的Topic，返回Topic ID
                            String topicId = topics.get(0).getTopicId();
                            logger.debug("找到已存在的Topic: {} (TopicId: {})", topicName, topicId);
                            
                            // 检查并创建全文索引（如果不存在）
                            try {
                                // 尝试创建全文索引，如果已存在会抛出异常
                                FullTextInfo fullTextInfo = new FullTextInfo(false, "!@#%^&*\"()-_=', <>/?|;:\\n\\t\\r\\", true);
                                CreateIndexRequest createIndexRequest = new CreateIndexRequest(topicId, fullTextInfo, null);
                                CreateIndexResponse createIndexResponse = client.createIndex(createIndexRequest);
                                logger.debug("成功创建全文索引 (TopicId: {})", topicId);
                            } catch (Exception indexException) {
                                String indexErrorMsg = indexException.getMessage();
                                if (indexErrorMsg != null && (indexErrorMsg.contains("already exists") 
                                    || indexErrorMsg.contains("已存在") 
                                    || indexErrorMsg.contains("IndexAlreadyExist"))) {
                                    logger.debug("全文索引已存在 (TopicId: {})", topicId);
                                } else {
                                    logger.debug("全文索引可能已存在或创建失败 (TopicId: {}): {}", topicId, indexErrorMsg);
                                }
                            }
                            
                            return topicId;
                        } else {
                            logger.warn("Topic已存在但查询不到: {}，请手动设置 BYTEPLUS_TLS_TOPIC_ID 环境变量", topicName);
                            return null;
                        }
                    } catch (Exception queryException) {
                        logger.warn("查询Topic失败: {}，请手动设置 BYTEPLUS_TLS_TOPIC_ID 环境变量。错误: {}", 
                                topicName, queryException.getMessage());
                        return null;
                    }
                } else {
                    logger.error("创建Topic失败: {}", errorMsg, e);
                    return null;
                }
            }
            
        } catch (Exception e) {
            logger.error("初始化TLS客户端失败: {}", e.getMessage(), e);
            return null;
        } finally {
            // 关闭客户端
            if (client != null) {
                try {
                    client.close();
                } catch (Exception e) {
                    logger.debug("关闭TLS客户端时出错: {}", e.getMessage());
                }
            }
        }
    }
    
    /**
     * 检查字符串是否为空
     */
    private static boolean isEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }
}

