package com.spot.service;

import com.spot.resp.MarketResp;
import com.spot.resp.PublicResp;
import org.springframework.ui.ModelMap;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public interface PublicService {
    PublicResp publicInfo(HttpServletRequest request, ModelMap modelMap);
    
    MarketResp publicInfoMarket(HttpServletRequest request, HttpServletResponse response);
}
