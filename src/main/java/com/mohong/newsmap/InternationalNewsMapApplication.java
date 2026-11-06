package com.mohong.newsmap;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * InternationalNewsMap Spring Boot 入口类。
 * Servlet 组件（Filter/Listener）统一由 Spring @Component 注册，不用 @ServletComponentScan。
 */
@SpringBootApplication
@EnableScheduling
public class InternationalNewsMapApplication {

    public static void main(String[] args) {
        SpringApplication.run(InternationalNewsMapApplication.class, args);
    }
}