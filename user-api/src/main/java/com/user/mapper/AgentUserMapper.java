package com.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.user.entity.AgentUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 邀请链路表Mapper接口
 */
@Mapper
public interface AgentUserMapper extends BaseMapper<AgentUser> {
    AgentUser findUserByUid(@Param("uid") Long uid);
}


