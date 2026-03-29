package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.AccountRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 账户记录 Mapper接口
 */
@Mapper
public interface AccountRecordMapper extends BaseMapper<AccountRecord> {
}
