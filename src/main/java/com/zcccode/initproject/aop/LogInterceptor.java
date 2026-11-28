package com.zcccode.initproject.aop;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.util.StopWatch;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;
import java.util.UUID;

@Aspect // 把类标记为AOP切面：集中写日志规则的地方
@Component // 把 LogInterceptor 交给 Spring 管理
@Slf4j // 生成一个 log 的日志记录器
public class LogInterceptor {

    @Around("execution(* com.zcccode.initproject.controller.*.*(..))") // 选中 controller 包里的方法
    public Object doInterceptor(ProceedingJoinPoint point) throws Throwable {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        HttpServletRequest request = attributes.getRequest();
        String requestId = UUID.randomUUID().toString();
        // 注册请求的 toString 只展示邮箱和昵称，换行按空格记录。
        String params = Arrays.toString(point.getArgs()).replace('\r', ' ').replace('\n', ' ');

        // 请求开始：request start, id, method, path, ip, params
        log.info("request start, id: {}, method: {}, path: {}, ip: {}, params: {}",
                requestId, request.getMethod(), request.getRequestURI(), request.getRemoteAddr(), params);

        StopWatch stopWatch = new StopWatch();
        stopWatch.start();
        try {
            return point.proceed(); // 执行register，返回结果（保存账号）
        } finally {
            // 停止计时并切结束日志：request end, id, cost
            stopWatch.stop();
            log.info("request end, id: {}, cost: {}ms", requestId, stopWatch.getTotalTimeMillis());
        }
    }
}
