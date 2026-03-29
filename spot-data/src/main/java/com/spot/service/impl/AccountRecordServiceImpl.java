package com.spot.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.AccountRecord;
import com.spot.mapper.AccountRecordMapper;
import com.spot.service.AccountRecordService;
import org.springframework.stereotype.Service;

/**
 * 账户记录 Service 实现类
 */
@Service
public class AccountRecordServiceImpl extends ServiceImpl<AccountRecordMapper, AccountRecord> implements AccountRecordService {
}
