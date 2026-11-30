package com.zcccode.initproject.handler;

import com.zcccode.initproject.common.ErrorCode;
import com.zcccode.initproject.constant.UserConstant;
import com.zcccode.initproject.exception.BusinessException;
import com.zcccode.initproject.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Slf4j // 日志对象
@Component
public class JwtHandler implements HandlerInterceptor {

    @Resource
    private StringRedisTemplate stringRedisTemplate; // 去 redis 查令牌

    @Resource
    private JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 浏览器先询问能否跨域发送请求，令牌在随后真正的请求中携带。
        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }

        // 读取请求头名（Access-Token: A）
        String accessToken = request.getHeader("Access-Token");
        String refreshToken = request.getHeader("Refresh-Token");

        // 先读取access通过
        if (matchesStoredToken(accessToken, UserConstant.ACCESS_TOKEN_PREFIX)) {
            return true;
        }
        // A无效再读取refresh，通过就去申请新的访问令牌
        if (matchesStoredToken(refreshToken, UserConstant.REFRESH_TOKEN_PREFIX)) {
            throw new BusinessException(ErrorCode.TOKEN_EXPIRED); // 提示前端刷新访问令牌
        }
        // 都未通过提示重新登陆
        throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
    }

    /**
     *（token请求头令牌值：Access-Token: A 传进来令牌 A ； keyPrefix定义的字符串 "access:token:"）
     */
    private boolean matchesStoredToken(String token, String keyPrefix) {
        try {
            // 验证，通过跳过if，失败执行if返回false
            Claims claims = jwtUtil.parse(token);
            if (claims == null) {
                return false;
            }

            String userId = claims.getSubject(); // 取出uid
            String storedToken = stringRedisTemplate.opsForValue().get(keyPrefix + userId); // "access:token:123"
            return token.equals(storedToken); // 比较并返回

        } catch (RuntimeException e) {
            log.error("JWT 校验系统异常", e); // （异常错误，异常对象）
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "登录状态确认失败"); // 抛出异常，请求会话终止
        }
    }
}
