package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 返回编码多语言实体（与 spot、futures 项目保持一致）
 * context 字段存储 JSON 格式的多语言数据，例如：{"zh_CN": "成功", "en_US": "Success"}
 */
@Data
@TableName("return_code_language")
public class ReturnCodeLanguage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 编码
     */
    private String code;

    /**
     * 内容json（JSON格式，包含所有语言的翻译）
     * 例如：{"zh_CN": "成功", "en_US": "Success", "zh_TW": "成功"}
     */
    private String context;

    /**
     * 创建时间
     */
    private LocalDateTime ctime;

    /**
     * 修改时间
     */
    private LocalDateTime mtime;
}

