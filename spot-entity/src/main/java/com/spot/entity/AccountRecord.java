package com.spot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 账户记录实体类
 */
@Data
@TableName("account_record")
public class AccountRecord {
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    private Long uid;

    /**
     * 账户ID
     */
    private Long accountId;

    /**
     * 来源
     */
    private String source;

    /**
     * 金额
     */
    private BigDecimal amount;

    /**
     * 类型
     */
    private Integer type;

    /**
     * 状态
     */
    private Integer status;

    /**
     * 币种符号
     */
    private String symbol;

    /**
     * 关联ID
     */
    private Long linkId;

    /**
     * 创建时间
     */
    private LocalDateTime ctime;

    /**
     * 更新时间
     */
    private LocalDateTime mtime;

    /**
     * 备注
     */
    private String remark;

    /**
     * 操作类型
     */
    private Integer operateType;

    /**
     * 是否变更
     */
    private Integer isChanges;
}
