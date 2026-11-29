package com.zcccode.initproject.constant;

import java.util.concurrent.TimeUnit;

/**
 * 用户验证码相关常量。
 */
public class UserConstant {

    public static final String EMAIL_SUBJECT = "【验证码】";

    public static final String EMAIL_REGEX = "^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}$";

    public static final String SEND_EMAIL_SUCCESS = "发送邮件成功";

    public static final Integer CAPTCHA_EXPIRE_TIME = 5;

    public static final String PASSWORD_SALT = "goat"; // 拼接在密码前边，再计算得出字符串，存入数据库。过程不可逆

    public static final int WORKER_ID = 1; // 标记后端，防止同一时刻发送同一个uid

    public static final int DATA_CENTER_ID = 1; // 标记机房，防止同一后端同一时刻发送同一个uid

    // JWT通行证的有效时长为30min
    public static final int ACCESS_TOKEN_EXPIRE_TIME = 30;
    public static final TimeUnit ACCESS_TOKEN_UNIT = TimeUnit.MINUTES;
    public static final String ACCESS_TOKEN_PREFIX = "access:token:";

    // 刷新令牌的有效期是 7 天（7天内无登录操作，后续需要重新登陆）
    public static final int REFRESH_TOKEN_EXPIRE_TIME = 7;
    public static final TimeUnit REFRESH_TOKEN_UNIT = TimeUnit.DAYS;
    public static final String REFRESH_TOKEN_PREFIX = "refresh:token:";
}
