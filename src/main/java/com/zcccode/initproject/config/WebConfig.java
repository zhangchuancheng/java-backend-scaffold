package com.zcccode.initproject.config;

import com.zcccode.initproject.handler.JwtHandler;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration // 配置类
public class WebConfig implements WebMvcConfigurer {

    @Resource
    private JwtHandler jwtHandler;

    /**
     * 放行名单(白名单)：
     * 1.验证码登录
     * 2.注册
     * 3.发送验证码
     * 4.密码登录
     */
    private final List<String> excludePath = List.of(
            "/api/user/login/code",
            "/api/user/register",
            "/api/user/sendCaptcha",
            "/api/user/login/password"
    );

    /**
     *登录拦截器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtHandler)
                .addPathPatterns("/**") // 选中所有路径
                .excludePathPatterns("/api/user/refresh") // 刷新接口自行校验 Refresh-Token
                .excludePathPatterns(excludePath); // 清除名单四条路径
    }

    /**
     * 配置跨域请求
     * @param registry
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**") // 覆盖后端所有路径
                .allowedOriginPatterns("*") // *接受任意来源的网页，生产环境应指定具体域名
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*") // 允许携带任意请求头，包括 Access-Token 和 Refresh-Token
                .allowCredentials(true)
                .maxAge(3600); // 可缓存1h
    }
}
