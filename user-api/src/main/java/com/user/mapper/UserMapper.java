package com.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.user.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用户表Mapper接口
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
    User getUserByEmail(@Param("email") String email);
    
    User getUserByEmailOrMobile(@Param("authAccount") String authAccount);
}

