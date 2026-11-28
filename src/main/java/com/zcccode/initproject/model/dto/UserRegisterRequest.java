package com.zcccode.initproject.model.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

/**
 * 注册请求
 * 客户端发给服务器什么内容，也就是后端能接收的信息
 */
@Data // 给字段类型生成读取和写入方法
public class UserRegisterRequest { // 注册表单

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    @Size(max = 128, message = "邮箱长度不能超过128个字符")
    private String email;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度必须在6-20位之间")
    @ToString.Exclude // 打印日志显示内容（跳过密码）
    private String password;

    @NotBlank(message = "确认密码不能为空")
    @ToString.Exclude
    private String confirmPassword;

    @NotBlank(message = "验证码不能为空")
    @Pattern(regexp = "^\\d{6}$", message = "验证码必须是6位数字") // ^ 表示开头，`$` 表示结尾。中间的 \\d 是 Java 字符串里表示「一个数字」的写法，`{6}` 要求它恰好出现六次
    @ToString.Exclude
    private String code;

    @Size(max = 50, message = "昵称长度不能超过50个字符")
    private String nickname; // 昵称（可以为空，默认昵称）
}
