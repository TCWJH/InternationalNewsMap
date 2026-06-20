package com.mohong.newsmap.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * SPA 前端路由转发控制器
 * 将前端路由路径转发到 index.html，由 React Router 处理客户端路由
 */
@Controller
public class SpaForwardController {

    @RequestMapping(value = {"/admin", "/profile"})
    public String forward() {
        return "forward:/index.html";
    }
}
