package com.zcccode.initproject.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public final class JwtUtil {

    private final SecretKey signingKey; // 签名的密钥
    private final JwtParser parser; // 读取 JWT 并验证签名

    public JwtUtil(@Value("${jwt.secret-key}") String base64Secret) {
        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        parser = Jwts.parserBuilder().setSigningKey(signingKey).build();
    }

    /**
     *连续调用两次generate(uid, time, time单位)
     * 第一次生成access token
     * 第二次生成refresh token
     */
    public String generate(String userId, long timeout, TimeUnit unit) {
        Date now = new Date(); // 现在时刻
        Date expiration = new Date(now.getTime() + unit.toMillis(timeout)); // 有效截至时刻
        return Jwts.builder() // 创建通行证，填写uid和时间戳
                .setSubject(userId)
                .setId(UUID.randomUUID().toString()) // 同一秒内再次登录也能签发新令牌（通行证编号）
                .setIssuedAt(now)
                .setExpiration(expiration)
                .signWith(signingKey, SignatureAlgorithm.HS256) // （密钥，算法）
                .compact(); // 最终字符串
    }

    // 通过返回信息，失败返回null
    public Claims parse(String token) {
        if (StringUtils.isBlank(token)) {
            return null;
        }

        // 检验
        try {
            Jws<Claims> signed = parser.parseClaimsJws(token); // 通行证是否有效
            if (SignatureAlgorithm.HS256.getValue().equals(signed.getHeader().getAlgorithm())) { // 看 项目要求算法 是否等于 JWT中使用的算法
                return signed.getBody(); // 取出票中信息
            }
            log.warn("JWT 签名算法不匹配");
        } catch (ExpiredJwtException e) {
            log.warn("JWT 已过期");
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("JWT 签名或格式无效");
        }
        return null;
    }
}
