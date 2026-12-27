package com.chineselearning.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class SpaRoutes implements WebMvcConfigurer {
    static final String[] PAGES = {
        "/", "/login", "/history", "/admin/system", "/admin/content",
        "/practice/configure", "/practice/{attemptId}", "/practice/{attemptId}/result",
        "/levels/{levelId}/lessons", "/hsk/{level}/skills", "/lessons/{lessonId}"
    };

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String page : PAGES) {
            registry.addViewController(page).setViewName("forward:/index.html");
        }
    }
}
