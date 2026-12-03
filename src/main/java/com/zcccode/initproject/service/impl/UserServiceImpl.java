package com.zcccode.initproject.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.zcccode.initproject.common.ErrorCode;
import com.zcccode.initproject.constant.UserConstant;
import com.zcccode.initproject.exception.BusinessException;
import com.zcccode.initproject.exception.ThrowUtils;
import com.zcccode.initproject.service.UserService;
import com.zcccode.initproject.domain.User;
import com.zcccode.initproject.mapper.UserMapper;
import com.zcccode.initproject.model.dto.UserLoginCodeRequest;
import com.zcccode.initproject.model.dto.UserLoginPasswordRequest;
import com.zcccode.initproject.model.dto.UserRegisterRequest;
import com.zcccode.initproject.model.vo.LoginAndRegisterResponse;
import com.zcccode.initproject.model.vo.TokenResponse;
import com.zcccode.initproject.utils.EmailUtil;
import com.zcccode.initproject.utils.JwtUtil;
import com.zcccode.initproject.utils.RandomCodeUtil;
import io.jsonwebtoken.Claims;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Service // 创建此对象
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    // 核对并删除同一条验证码，避免注册过程中误删新发的验证码。
    // 两个 Token 一起写入，保证并发登录时 Redis 中的两个值来自同一次签发。
    /*
    脚本
    hasCode代表验证码登录的时候，核对无误后把验证码删除
     */
    private static final DefaultRedisScript<Long> STORE_LOGIN_TOKENS = new DefaultRedisScript<>("""
            local hasCode = ARGV[5] ~= ''
            if hasCode and redis.call('GET', KEYS[3]) ~= ARGV[5] then
                return 0
            end
            local previousRefreshToken = ARGV[6]
            if previousRefreshToken and redis.call('GET', KEYS[2]) ~= previousRefreshToken then
                return 0
            end
            redis.call('SET', KEYS[1], ARGV[1], 'EX', ARGV[2])
            redis.call('SET', KEYS[2], ARGV[3], 'EX', ARGV[4])
            if hasCode then
                redis.call('DEL', KEYS[3])
            end
            return 1
            """, Long.class);

    @Resource
    private EmailUtil emailUtil;

    @Resource
    private StringRedisTemplate stringRedisTemplate; // 去 Redis 查验证码、存验证码

    @Resource
    private JwtUtil jwtUtil;

    @Override
    public void sendCaptcha(String targetEmail) {
        // 检查是否在五分钟内已发送验证码。
        String existingCode = stringRedisTemplate.opsForValue().get(targetEmail); // 查找目标邮箱的验证码
        ThrowUtils.throwIf(StringUtils.isNotBlank(existingCode), ErrorCode.LOGIN_SEND_CODE_ERROR); // 验证码存在就报 LOGIN_SEND_CODE_ERROR

        // 验证码不存在，生成验证码
        String code = RandomCodeUtil.getRandomCode(); // 随机生成
        emailUtil.sendEmail(targetEmail, code); // 验证码code 发给targetEmail

        // 新验证码存进 Redis，并让它在 5 分钟后过期
        stringRedisTemplate.opsForValue().set(
                targetEmail, code, UserConstant.CAPTCHA_EXPIRE_TIME, TimeUnit.MINUTES);
    }

    /**
     * @Transactional
     * 把这次注册里的 MySQL 操作放进一笔事务
     * 成功就提交，失败则回滚
     */
    @Override
    @Transactional
    public LoginAndRegisterResponse register(UserRegisterRequest userRegisterRequest) {
        String email = userRegisterRequest.getEmail();
        String code = userRegisterRequest.getCode();

        // 邮箱去 Redis 查之前发的验证码
        validateCaptcha(email, code);

        // MySQL 查邮箱是否已注册
        boolean emailRegistered = lambdaQuery().eq(User::getEmail, email).exists();
        ThrowUtils.throwIf(emailRegistered, ErrorCode.USER_ALREADY_EXISTS);

        // 比较两次密码
        String password = userRegisterRequest.getPassword();
        ThrowUtils.throwIf(!password.equals(userRegisterRequest.getConfirmPassword()), ErrorCode.LOGIN_PASSWORD_ERROR);

        // 与本课后续的密码登录示例使用相同的摘要格式，密码盐，md5算摘要
        String passwordDigest = digestPassword(password);

        // 新用户，给予uid
        long userId = IdUtil.getSnowflake(UserConstant.WORKER_ID, UserConstant.DATA_CENTER_ID).nextId();
        User newUser = new User();
        newUser.setUserId(userId);
        newUser.setEmail(email);
        newUser.setPassword(passwordDigest);
        newUser.setNickname(StringUtils.defaultIfBlank(userRegisterRequest.getNickname(), "用户" + userId)); // 默认昵称是“用户userId”

        // 保存到mysql
        try {
            ThrowUtils.throwIf(!save(newUser), ErrorCode.REGISTER_ERROR); // 插入则往后走
        } catch (DuplicateKeyException e) { // 重复键异常报错
            // 两次请求同时通过上面的检查时，邮箱唯一索引会拦住第二次写入。
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS);
        }

        // 读回 MySQL 填入的默认值（如密码，需要跳过），例如性别，然后只返回响应体中的用户资料。
        LoginAndRegisterResponse response = BeanUtil.copyProperties(getById(userId), LoginAndRegisterResponse.class);
        // 确认并删除此次验证码
        return createJwt(response, email, code);
    }

    /**
     * 重写密码登录
     */
    @Override
    public LoginAndRegisterResponse loginPassword(UserLoginPasswordRequest userLoginPasswordRequest) {
        String email = userLoginPasswordRequest.getEmail(); // 用户邮箱
        String password = userLoginPasswordRequest.getPassword(); // 用户密码

        User user = lambdaQuery().eq(User::getEmail, email).one(); // 匹配成功就把对象给user
        ThrowUtils.throwIf(user == null, ErrorCode.USER_NOT_EXISTS); // 查不到，抛出异常“用户不存在”

        String passwordDigest = digestPassword(password); // 计算摘要：密码盐拼在前面，再把它按 UTF-8 转成字节，计算 MD5
        ThrowUtils.throwIf(!passwordDigest.equals(user.getPassword()), ErrorCode.LOGIN_ERROR); // 加‘！’，是因为 equals 在“相同”时为真，而 throwIf 需要在“不同”时触发

        return createJwt(BeanUtil.copyProperties(user, LoginAndRegisterResponse.class)); // 返回前端数据
    }

    /**
     * 重写验证码登录
     */
    @Override
    public LoginAndRegisterResponse loginCode(UserLoginCodeRequest userLoginCodeRequest) {
        String email = userLoginCodeRequest.getEmail();
        String code = userLoginCodeRequest.getCode();
        validateCaptcha(email, code);

        // 邮箱注册账号
        User user = lambdaQuery().eq(User::getEmail, email).one();
        // 验证码属于实际收件邮箱，核对账号时只统一域名的大小写。
        ThrowUtils.throwIf(user == null || !normalizeEmailDomain(email).equals(normalizeEmailDomain(user.getEmail())),
                ErrorCode.USER_NOT_EXISTS);

        // 返回data复制到一个新对象
        LoginAndRegisterResponse response = BeanUtil.copyProperties(user, LoginAndRegisterResponse.class);
        createJwt(response, email, code); // 核对后redis删除此次验证码
        return response; // 返回响应
    }

    @Override
    public boolean logout(String userId) {
        // 将两个令牌的键名都放进同一个列表，然后delete
        stringRedisTemplate.delete(List.of(
                UserConstant.ACCESS_TOKEN_PREFIX + userId,
                UserConstant.REFRESH_TOKEN_PREFIX + userId));
        return true;
    }

    @Override
    public TokenResponse refreshToken(String refreshToken) {
        Claims claims = jwtUtil.parse(refreshToken); // 检查旧fT有效与否
        ThrowUtils.throwIf(claims == null || StringUtils.isBlank(claims.getSubject()),
                ErrorCode.TOKEN_INVALID, "凭证已失效，请重新登录");
        String userId = claims.getSubject();

        // 生成新令牌
        String newAccessToken = jwtUtil.generate(userId,
                UserConstant.ACCESS_TOKEN_EXPIRE_TIME, UserConstant.ACCESS_TOKEN_UNIT);
        String newRefreshToken = jwtUtil.generate(userId,
                UserConstant.REFRESH_TOKEN_EXPIRE_TIME, UserConstant.REFRESH_TOKEN_UNIT);

        // 刷新时验证码留空，Redis 核对旧刷新令牌后才同时替换两个令牌。
        List<String> keys = List.of(UserConstant.ACCESS_TOKEN_PREFIX + userId,
                UserConstant.REFRESH_TOKEN_PREFIX + userId);
        String accessSeconds = Long.toString(UserConstant.ACCESS_TOKEN_UNIT.toSeconds(UserConstant.ACCESS_TOKEN_EXPIRE_TIME));
        String refreshSeconds = Long.toString(UserConstant.REFRESH_TOKEN_UNIT.toSeconds(UserConstant.REFRESH_TOKEN_EXPIRE_TIME));
        Long updated = stringRedisTemplate.execute(STORE_LOGIN_TOKENS, keys,
                newAccessToken, accessSeconds, newRefreshToken, refreshSeconds, "", refreshToken);
        ThrowUtils.throwIf(updated == null, ErrorCode.SYSTEM_ERROR);
        ThrowUtils.throwIf(!Long.valueOf(1).equals(updated),
                ErrorCode.TOKEN_INVALID, "凭证已过期或在其他地方登录");

        return TokenResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .build();
    }

    private static String digestPassword(String password) {
        return DigestUtils.md5DigestAsHex((UserConstant.PASSWORD_SALT + password).getBytes(StandardCharsets.UTF_8));
    }

    private static String normalizeEmailDomain(String email) {
        int domainStart = email.lastIndexOf('@') + 1;
        return email.substring(0, domainStart) + email.substring(domainStart).toLowerCase(Locale.ROOT);
    }

    // 此次验证码是否与redis中存的一致
    private void validateCaptcha(String email, String code) {
        String redisCode = stringRedisTemplate.opsForValue().get(email); // 利用邮箱去redis找code
        ThrowUtils.throwIf(redisCode == null || !redisCode.equals(code), ErrorCode.LOGIN_ERROR_CODE); // 空或者不等就报错
    }

    /**
     * 密码登录的第一步，code设置为空，再去调用creatJwt
     */
    private LoginAndRegisterResponse createJwt(LoginAndRegisterResponse response) {
        return createJwt(response, response.getEmail(), "");
    }

    /**
     * 注册，密码登录，验证码登录共用
     */
    private LoginAndRegisterResponse createJwt(LoginAndRegisterResponse response, String email, String code) {
        String userId = response.getUserId().toString();
        String accessToken = jwtUtil.generate(userId,
                UserConstant.ACCESS_TOKEN_EXPIRE_TIME, UserConstant.ACCESS_TOKEN_UNIT); // 写入uid和有效时长
        String refreshToken = jwtUtil.generate(userId,
                UserConstant.REFRESH_TOKEN_EXPIRE_TIME, UserConstant.REFRESH_TOKEN_UNIT);

        List<String> keys = List.of(UserConstant.ACCESS_TOKEN_PREFIX + userId,
                UserConstant.REFRESH_TOKEN_PREFIX + userId, email);
        String accessSeconds = Long.toString(UserConstant.ACCESS_TOKEN_UNIT.toSeconds(UserConstant.ACCESS_TOKEN_EXPIRE_TIME));
        String refreshSeconds = Long.toString(UserConstant.REFRESH_TOKEN_UNIT.toSeconds(UserConstant.REFRESH_TOKEN_EXPIRE_TIME));
        // 验证并删除验证码
        Long consumed = stringRedisTemplate.execute(STORE_LOGIN_TOKENS, keys,
                accessToken, accessSeconds, refreshToken, refreshSeconds, code);
        ThrowUtils.throwIf(consumed == null, ErrorCode.SYSTEM_ERROR);
        // 验证码过期，或者redis保存值改变，抛出异常
        ThrowUtils.throwIf(!Long.valueOf(1).equals(consumed), ErrorCode.LOGIN_ERROR_CODE); // 1表示删除，0表示未删除，验证码错误
        response.setAccessToken(accessToken);
        response.setRefreshToken(refreshToken);
        return response;
    }
}
