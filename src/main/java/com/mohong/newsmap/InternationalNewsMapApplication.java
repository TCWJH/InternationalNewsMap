package com.mohong.newsmap;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.ServletComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * InternationalNewsMap Spring Boot 入口类。
 * @ServletComponentScan 使 @WebFilter、@WebListener、@WebServlet 注解生效。
 */
@SpringBootApplication
@EnableScheduling
@ServletComponentScan
public class InternationalNewsMapApplication {

    public static void main(String[] args) {
        SpringApplication.run(InternationalNewsMapApplication.class, args);
    }
}