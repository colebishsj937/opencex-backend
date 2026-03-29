package com.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.user.entity.UserExt;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用户属性表Mapper接口
 */
@Mapper
public interface UserExtMapper extends BaseMapper<UserExt> {
    UserExt getByUid(@Param("uid") Integer uid);
    
    int selectCountByInviteCode(@Param("invitedCode") String invitedCode);
}

