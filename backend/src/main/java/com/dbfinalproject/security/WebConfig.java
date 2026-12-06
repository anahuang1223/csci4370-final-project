package com.dbfinalproject.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthCsrfInterceptor authCsrfInterceptor;

    public WebConfig(AuthCsrfInterceptor authCsrfInterceptor) {
        this.authCsrfInterceptor = authCsrfInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authCsrfInterceptor)
            .addPathPatterns("/api/**");
    }
}
