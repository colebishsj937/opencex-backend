package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.UserDepositAddr;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户充值地址 Mapper
 */
@Mapper
public interface UserDepositAddrMapper extends BaseMapper<UserDepositAddr> {

    /**
     * 查询用户充值地址（按主网）
     *
     * @param userId 用户ID
     * @param mainnet 主网名称
     * @return 充值地址列表
     */
    List<UserDepositAddr> selectDepositAddressesV3(@Param("userId") Long userId, @Param("mainnet") String mainnet);

    /**
     * 根据地址哈希查询记录
     *
     * @param addressHash 地址哈希
     * @param mainCoinType 主币种类型（可选）
     * @return 充值地址列表
     */
    List<UserDepositAddr> findByAddressHash(@Param("addressHash") String addressHash, @Param("mainCoinType") String mainCoinType);
}


