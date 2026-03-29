package com.spot;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Spot API 启动类
 * 
 * @author system
 * @date 2026-01-20
 */
@SpringBootApplication
@MapperScan("com.spot.mapper")
@EnableFeignClients(basePackages = "com.spot.rpc")
public class SpotApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpotApiApplication.class, args);
    }

}
    