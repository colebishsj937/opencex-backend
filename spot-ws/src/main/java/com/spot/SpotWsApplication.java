package com.spot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spot WebSocket 启动类
 * 从MQ消费数据，通过WebSocket下发给用户
 * 
 * @author system
 * @date 2026-01-28
 */
@SpringBootApplication
@EnableScheduling
public class SpotWsApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpotWsApplication.class, args);
    }

}

