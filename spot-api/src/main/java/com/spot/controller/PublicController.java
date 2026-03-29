package com.spot.controller;

import com.spot.enums.ApiResultCode;
import com.spot.resp.ApiResultVo;
import com.spot.resp.CoinSymbolExtResp;
import com.spot.resp.MarketResp;
import com.spot.resp.PublicResp;
import com.spot.service.CoinSymbolExtService;
import com.spot.service.PublicService;
import com.spot.utils.MultiLanguageUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Slf4j
@RestController
@RequestMapping("/v1")
public class PublicController {

    @Autowired
    private PublicService publicService;

    @Autowired
    private CoinSymbolExtService coinSymbolExtService;

    /**
     * 首页公共数据获取
     * @param request 请求
     * @param modelMap 模型
     * @return 返回
     */
    @PostMapping("/common/public_info")
    @ResponseBody
    public ApiResultVo<PublicResp> publicInfo(HttpServletRequest request, ModelMap modelMap){
        PublicResp resp = publicService.publicInfo(request, modelMap);
        return ApiResultVo.success(resp);
    }

    /**
     * 市场信息接口
     * @param request 请求
     * @param response 响应
     * @return 返回
     */
    @PostMapping("/common/public_info_market")
    @ResponseBody
    public ApiResultVo<MarketResp> publicInfoMarket(HttpServletRequest request, HttpServletResponse response) {
        MarketResp resp = publicService.publicInfoMarket(request, response);
        return ApiResultVo.success(resp);
    }

    /**
     * 币种扩展信息查询接口
     * 通过币种和语言查询币种扩展信息，如果没有该语言数据则获取英文（en）
     *
     * @param request 请求
     * @param coinSymbol 币种符号（如：BTC）
     * @param language 语言代码（可选，如果不传则从请求头获取）
     * @return 币种扩展信息响应
     */
    @GetMapping("/common/coin_symbol_ext")
    @ResponseBody
    public ApiResultVo<CoinSymbolExtResp> getCoinSymbolExt(
            HttpServletRequest request,
            @RequestParam("coinSymbol") String coinSymbol,
            @RequestParam(value = "language", required = false) String language) {
        try {
            if (StringUtils.isBlank(coinSymbol)) {
                return ApiResultVo.fail(ApiResultCode.COIN_SYMBOL_EMPTY.getCode(), ApiResultCode.COIN_SYMBOL_EMPTY.getMessage());
            }


            CoinSymbolExtResp resp = coinSymbolExtService.getCoinSymbolExtBySymbolAndLang(coinSymbol, language);
            if (resp == null) {
                return ApiResultVo.fail(ApiResultCode.COIN_SYMBOL_EXT_NOT_FOUND.getCode(), ApiResultCode.COIN_SYMBOL_EXT_NOT_FOUND.getMessage());
            }

            return ApiResultVo.success(resp);
        } catch (Exception e) {
            log.error("查询币种扩展信息失败 - coinSymbol: {}, language: {}", coinSymbol, language, e);
            return ApiResultVo.fail(ApiResultCode.QUERY_COIN_SYMBOL_EXT_FAILED.getCode(), ApiResultCode.QUERY_COIN_SYMBOL_EXT_FAILED.getMessage() + ": " + e.getMessage());
        }
    }
}
