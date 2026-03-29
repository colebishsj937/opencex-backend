package com.spot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 三端多语言配置表实体类
 */
@Data
@TableName("language_conf")
public class LanguageConf {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Integer id;
    
    /**
     * 类型：1:WEB 2:APP 3:服务端 4:管理后台
     */
    private Integer type;
    
    /**
     * 语言key  zh_CN
     */
    private String langKey;
    
    /**
     * 语言    简体中文
     */
    private String langName;
    
    /**
     * 文件名
     */
    private String fileName;
    
    /**
     * 状态：1开启，0关闭
     */
    private Integer status;
    
    /**
     * 现语言包地址
     */
    private String nowFileAddress;
    
    /**
     * 备份语言包地址（还原用,只能研发人员改动）
     */
    private String backupFileAddress;
    
    /**
     * 排序
     */
    private Integer sort;
    
    /**
     * 创建时间
     */
    private LocalDateTime ctime;
    
    /**
     * 更新时间
     */
    private LocalDateTime mtime;
}
