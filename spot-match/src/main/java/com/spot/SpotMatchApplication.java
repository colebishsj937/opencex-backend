package com.spot;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spot Match 启动类
 * 
 * @author system
 * @date 2026-01-20
 */
@SpringBootApplication
@MapperScan("com.spot.mapper")
public class SpotMatchApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpotMatchApplication.class, args);
    }

}
    