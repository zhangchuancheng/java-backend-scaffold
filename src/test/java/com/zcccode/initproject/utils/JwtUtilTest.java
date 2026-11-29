package com.zcccode.initproject.utils;

import com.zcccode.initproject.constant.UserConstant;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private final String secret = Encoders.BASE64.encode(Keys.secretKeyFor(SignatureAlgorithm.HS256).getEncoded());
    private final JwtUtil jwt = new JwtUtil(secret);

    @Test
    void accessAndRefreshTokensKeepTheirUserAndRespectiveLifetimes() {
        String userId = "1987654321098765432";
        String access = jwt.generate(userId, UserConstant.ACCESS_TOKEN_EXPIRE_TIME, UserConstant.ACCESS_TOKEN_UNIT);
        String refresh = jwt.generate(userId, UserConstant.REFRESH_TOKEN_EXPIRE_TIME, UserConstant.REFRESH_TOKEN_UNIT);

        JwtUtil verifier = new JwtUtil(secret);
        Claims accessClaims = verifier.parse(access);
        Claims refreshClaims = verifier.parse(refresh);
        assertNotNull(accessClaims);
        assertNotNull(refreshClaims);
        assertEquals(userId, accessClaims.getSubject());
        assertEquals(userId, refreshClaims.getSubject());
        assertEquals(Duration.ofMinutes(30), lifetime(accessClaims));
        assertEquals(Duration.ofDays(7), lifetime(refreshClaims));
        assertNotEquals(accessClaims.getId(), refreshClaims.getId());
        assertNotEquals(access, jwt.generate(userId, 30, TimeUnit.MINUTES));
    }

    @Test
    void expiredTokensAndTokensWithoutAValidSignatureReturnNoClaims() {
        String expired = jwt.generate("123", -1, TimeUnit.MINUTES);
        String otherSecret = Encoders.BASE64.encode(Keys.secretKeyFor(SignatureAlgorithm.HS256).getEncoded());
        String signedByAnotherKey = new JwtUtil(otherSecret).generate("123", 30, TimeUnit.MINUTES);

        assertNull(jwt.parse(expired));
        assertNull(jwt.parse(signedByAnotherKey));
        assertNull(jwt.parse("invalid"));
        assertNull(jwt.parse(""));
    }

    private static Duration lifetime(Claims claims) {
        return Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant());
    }
}
