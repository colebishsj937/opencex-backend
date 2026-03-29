package com.spot;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spot Kline 启动类
 * 订阅币安数据，写入Redis和MQ
 * 
 * @author system
 * @date 2026-01-28
 */
@SpringBootApplication
@MapperScan("com.spot.mapper")
@EnableScheduling
public class SpotKlineApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpotKlineApplication.class, args);
    }

}

