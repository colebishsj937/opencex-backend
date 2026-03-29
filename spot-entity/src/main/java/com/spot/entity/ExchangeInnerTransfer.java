package com.spot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 交易所站内转账交易流水实体类
 */
@Data
@TableName("exchange_inner_transfer")
public class ExchangeInnerTransfer implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 转出账户ID
     */
    private Long fromUid;
    
    /**
     * 转入账户ID
     */
    private Long toUid;
    
    /**
     * 币种符号
     */
    private String coinSymbol;
    
    /**
     * 转账金额
     */
    private BigDecimal amount;
    
    /**
     * 手续费
     */
    private BigDecimal fee;
    
    /**
     * 转账说明
     */
    private String meta;
    
    /**
     * 转账状态 1待审核 2成功 3失败
     */
    private Integer status;
    
    /**
     * 创建时间
     */
    private LocalDateTime ctime;
    
    /**
     * 修改时间
     */
    private LocalDateTime mtime;
}
