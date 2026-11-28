package com.zcccode.initproject.common;

/**
 * 业务错误码。
 * enum枚举对象，讲参数放进对象内
 */
public enum ErrorCode {

    // 返回给客户端显示
    // 用 40000 和 "请求参数错误" 创建一个 ErrorCode 对象，给它取名叫 PARAMS_ERROR
    PARAMS_ERROR(40000, "请求参数错误"),
    NOT_LOGIN_ERROR(40100, "未登录"),
    TOKEN_INVALID(40101, "无效的身份认证"),
    TOKEN_EXPIRED(40103, "Access Token 过期"),
    SYSTEM_ERROR(50000, "系统内部异常"),
    PHONE_EMAIL_ERROR(70000, "手机号/邮箱格式错误"),
    USER_ALREADY_EXISTS(70001, "用户已存在"),
    USER_NOT_EXISTS(70002, "用户不存在"),
    REGISTER_ERROR(70003, "注册失败"),
    LOGIN_ERROR_CODE(70004, "验证码错误"),
    LOGIN_ERROR(70005, "登录失败, 用户名或密码错误"),
    LOGIN_PASSWORD_ERROR(70006, "两次密码不一致"),
    LOGIN_SEND_CODE_ERROR(70007, "验证码已发送，请稍后重试");

    private final int code;

    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    /**
     * 方便后端查看参数值
     */
    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
