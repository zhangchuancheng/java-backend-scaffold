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
import com.zcccode.initproject.model.dto.UserRegisterRequest;
import com.zcccode.initproject.model.vo.LoginAndRegisterResponse;
import com.zcccode.initproject.utils.EmailUtil;
import com.zcccode.initproject.utils.RandomCodeUtil;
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
import java.util.concurrent.TimeUnit;

@Service // 创建此对象
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    // 核对并删除同一条验证码，避免注册过程中误删新发的验证码。
    private static final DefaultRedisScript<Long> CONSUME_CAPTCHA = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    @Resource
    private EmailUtil emailUtil;

    @Resource
    private StringRedisTemplate stringRedisTemplate; // 去 Redis 查验证码、存验证码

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
     * @Transactional 把这次注册里的 MySQL 操作放进一笔事务
     * 成功就提交，失败则回滚
     */
    @Override
    @Transactional
    public LoginAndRegisterResponse register(UserRegisterRequest userRegisterRequest) {
        String email = userRegisterRequest.getEmail();
        String code = userRegisterRequest.getCode();

        // 邮箱去 Redis 查之前发的验证码
        String redisCode = stringRedisTemplate.opsForValue().get(email); // 利用邮箱去redis找code
        ThrowUtils.throwIf(redisCode == null || !redisCode.equals(code), ErrorCode.LOGIN_ERROR_CODE); // 空或者不等就报错

        // MySQL 查邮箱是否已注册
        boolean emailRegistered = lambdaQuery().eq(User::getEmail, email).exists();
        ThrowUtils.throwIf(emailRegistered, ErrorCode.USER_ALREADY_EXISTS);

        // 比较两次密码
        String password = userRegisterRequest.getPassword();
        ThrowUtils.throwIf(!password.equals(userRegisterRequest.getConfirmPassword()), ErrorCode.LOGIN_PASSWORD_ERROR);

        // 与本课后续的密码登录示例使用相同的摘要格式，密码盐，md5算摘要
        String passwordDigest = DigestUtils.md5DigestAsHex((UserConstant.PASSWORD_SALT + password)
                .getBytes(StandardCharsets.UTF_8));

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
        Long consumed = stringRedisTemplate.execute(CONSUME_CAPTCHA, List.of(email), code);
        // 验证码过期，或者redis保存值改变，抛出异常
        ThrowUtils.throwIf(!Long.valueOf(1).equals(consumed), ErrorCode.LOGIN_ERROR_CODE);
        return response;
    }
}
