package com.zcccode.initproject.handler;

import com.zcccode.initproject.constant.UserConstant;
import com.zcccode.initproject.controller.UserController;
import com.zcccode.initproject.service.UserService;
import com.zcccode.initproject.utils.JwtUtil;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@Import({JwtUtil.class, JwtHandlerMvcTest.ProtectedController.class})
class JwtHandlerMvcTest {

    private static final String PROTECTED_PATH = "/api/test/protected";
    private static final String USER_ID = "123";

    @TestComponent
    @RestController
    static class ProtectedController {
        @GetMapping(PROTECTED_PATH)
        String read() {
            return "ok";
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    private StringRedisTemplate redis;

    @MockitoBean
    private UserService userService;

    @DynamicPropertySource
    static void signingKey(DynamicPropertyRegistry properties) {
        String key = Encoders.BASE64.encode(Keys.secretKeyFor(SignatureAlgorithm.HS256).getEncoded());
        properties.add("jwt.secret-key", () -> key);
    }

    @Test
    void onlyTheCurrentAccessTokenReachesTheProtectedController() throws Exception {
        String access = jwtUtil.generate(USER_ID, 30, TimeUnit.MINUTES);
        String previousAccess = jwtUtil.generate(USER_ID, 30, TimeUnit.MINUTES);
        String refresh = jwtUtil.generate(USER_ID, 7, TimeUnit.DAYS);
        when(redis.opsForValue().get(UserConstant.ACCESS_TOKEN_PREFIX + USER_ID)).thenReturn(access);
        when(redis.opsForValue().get(UserConstant.REFRESH_TOKEN_PREFIX + USER_ID)).thenReturn(refresh);

        mvc.perform(get(PROTECTED_PATH).header("Access-Token", access))
                .andExpect(status().isOk()).andExpect(content().string("ok"));
        mvc.perform(get(PROTECTED_PATH).header("Access-Token", previousAccess))
                .andExpect(jsonPath("$.code").value(40100));
        mvc.perform(get(PROTECTED_PATH).header("Access-Token", refresh))
                .andExpect(jsonPath("$.code").value(40100));
        mvc.perform(get(PROTECTED_PATH))
                .andExpect(jsonPath("$.code").value(40100));
    }

    @Test
    void expiredAccessWithCurrentRefreshTokenSignalsRefresh() throws Exception {
        String expired = jwtUtil.generate(USER_ID, -1, TimeUnit.MINUTES);
        String refresh = jwtUtil.generate(USER_ID, 7, TimeUnit.DAYS);
        when(redis.opsForValue().get(UserConstant.REFRESH_TOKEN_PREFIX + USER_ID)).thenReturn(refresh);

        mvc.perform(get(PROTECTED_PATH).header("Access-Token", expired).header("Refresh-Token", refresh))
                .andExpect(jsonPath("$.code").value(40103));
        when(redis.opsForValue().get(UserConstant.REFRESH_TOKEN_PREFIX + USER_ID)).thenReturn(null);
        mvc.perform(get(PROTECTED_PATH).header("Refresh-Token", refresh))
                .andExpect(jsonPath("$.code").value(40100));
    }

    @Test
    void redisFailureReturnsTheSystemError() throws Exception {
        String access = jwtUtil.generate(USER_ID, 30, TimeUnit.MINUTES);
        when(redis.opsForValue().get(UserConstant.ACCESS_TOKEN_PREFIX + USER_ID))
                .thenThrow(new RedisConnectionFailureException("test"));

        mvc.perform(get(PROTECTED_PATH).header("Access-Token", access))
                .andExpect(jsonPath("$.code").value(50000))
                .andExpect(jsonPath("$.message").value("登录状态确认失败"));
    }

    @Test
    void captchaRegistrationAndBothLoginRoutesArePublic() throws Exception {
        mvc.perform(get("/api/user/sendCaptcha").param("targetEmail", "student@example.com"))
                .andExpect(jsonPath("$.code").value(200));

        for (String path : List.of("/api/user/register", "/api/user/login/code", "/api/user/login/password")) {
            // 空表单应到达接口参数校验，返回 40000。
            mvc.perform(post(path).contentType(APPLICATION_JSON).content("{}"))
                    .andExpect(jsonPath("$.code").value(40000));
        }
    }

    @Test
    void browserPreflightSucceedsAndTheActualRequestStillRequiresALogin() throws Exception {
        String origin = "http://localhost:5173";
        mvc.perform(options(PROTECTED_PATH).header("Origin", origin)
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Access-Token, Refresh-Token"))
                .andExpect(status().isOk()).andExpect(content().string(""))
                .andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(header().string("Access-Control-Max-Age", "3600"));
        mvc.perform(get(PROTECTED_PATH).header("Origin", origin))
                .andExpect(jsonPath("$.code").value(40100));
    }
}
