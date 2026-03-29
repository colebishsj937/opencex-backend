package com.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * User API 启动类
 * 
 * @author system
 * @date 2026-01-20
 */
@SpringBootApplication
@MapperScan("com.user.mapper")
@ComponentScan(basePackages = {
        "com.user.*"
        ,"com.exchange.*"})
@EnableFeignClients(basePackages = "com.user.feign")
@EnableAsync
public class UserApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserApiApplication.class, args);
    }

}


