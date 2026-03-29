package com.spot.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.spot.entity.AccountRecord;
import com.spot.enums.ApiResultCode;
import com.spot.mapper.AccountRecordMapper;
import com.spot.req.AccountRecordListReq;
import com.spot.resp.ApiResultVo;
import com.spot.utils.RequestUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * 资金流水查询接口（account_record 表）
 */
@Slf4j
@RestController
@RequestMapping("/v1")
public class AccountRecordController {

    @Autowired
    private AccountRecordMapper accountRecordMapper;

    /**
     * 分页查询资金流水（支持按 symbol/type/source/时间范围 过滤）
     *
     * @param request   http request（从 header 获取 uid）
     */
    @PostMapping("/account_records")
    @ResponseBody
    public ApiResultVo<Page<AccountRecord>> listAccountRecords(HttpServletRequest request,
                                                               @RequestBody AccountRecordListReq req) {
        try {
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);
            String symbol = req.getSymbol();
            Integer type = req.getType();
            String source = req.getSource();
            Long startTime = req.getStartTime();
            Long endTime = req.getEndTime();
            int page = req.getPage() != null ? req.getPage() : 1;
            int size = req.getSize() != null ? req.getSize() : 10;

            Page<AccountRecord> pg = new Page<>(page, size);
            LambdaQueryWrapper<AccountRecord> qw = new LambdaQueryWrapper<>();
            qw.eq(AccountRecord::getUid, uid);

            if (symbol != null && !symbol.isEmpty()) {
                qw.eq(AccountRecord::getSymbol, symbol);
            }
            if (type != null) {
                qw.eq(AccountRecord::getType, type);
            }
            if (source != null && !source.isEmpty()) {
                qw.eq(AccountRecord::getSource, source);
            }
            // time range parsing (optional)
            try {
                if (startTime != null) {
                    long startMs = startTime * 1000L;
                    LocalDateTime s = Instant.ofEpochMilli(startMs).atZone(ZoneId.systemDefault()).toLocalDateTime();
                    qw.ge(AccountRecord::getCtime, s);
                }
                if (endTime != null) {
                    long endMs = endTime * 1000L;
                    LocalDateTime e = Instant.ofEpochMilli(endMs).atZone(ZoneId.systemDefault()).toLocalDateTime();
                    qw.le(AccountRecord::getCtime, e);
                }
            } catch (DateTimeParseException dtpe) {
                log.warn("时间解析失败, startTime={}, endTime={}", startTime, endTime);
                return ApiResultVo.fail(ApiResultCode.TIME_FORMAT_ERROR.getCode(), ApiResultCode.TIME_FORMAT_ERROR.getMessage() + "，使用 ISO_LOCAL_DATE_TIME，例如 2026-01-29T15:04:05");
            }

            qw.orderByDesc(AccountRecord::getCtime);
            Page<AccountRecord> res = accountRecordMapper.selectPage(pg, qw);
            return ApiResultVo.success(res);
        } catch (IllegalArgumentException e) {
            return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("查询资金流水失败", e);
            return ApiResultVo.fail(ApiResultCode.QUERY_FAILED.getCode(), "查询资金流水失败: " + e.getMessage());
        }
    }
}


