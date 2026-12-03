package com.zcccode.initproject.controller;

import com.zcccode.initproject.common.BaseResponse;
import com.zcccode.initproject.common.ErrorCode;
import com.zcccode.initproject.common.ResultUtils;
import com.zcccode.initproject.constant.UserConstant;
import com.zcccode.initproject.exception.ThrowUtils;
import com.zcccode.initproject.model.dto.UserLoginCodeRequest;
import com.zcccode.initproject.model.dto.UserLoginPasswordRequest;
import com.zcccode.initproject.model.dto.UserRegisterRequest;
import com.zcccode.initproject.model.vo.LoginAndRegisterResponse;
import com.zcccode.initproject.model.vo.TokenResponse;
import com.zcccode.initproject.service.UserService;
import com.zcccode.initproject.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.lang3.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController // 返回内容发给请求方
@RequestMapping("/api/user") // 统一路径
@Validated // 检查参数是否正确 （邮箱空 格式）
public class UserController {

    @Resource // userService对象在这个变量里
    private UserService userService;

    @Resource
    private JwtUtil jwtUtil;

    @GetMapping("/sendCaptcha") // 验证码GET请求的路径
    public BaseResponse<String> sendCaptcha(
            @NotBlank(message = "邮箱不能为空")
            @Email(message = "邮箱格式不正确")
            @RequestParam String targetEmail) {
        // 发送验证码
        userService.sendCaptcha(targetEmail);
        // 显示发送成功success
        return ResultUtils.success(UserConstant.SEND_EMAIL_SUCCESS);
    }

    /**
     *返回给客户端的信息
     * 简单说就是把 请求体json 转换为 类中对象 ，验证后注册，成功后转换为 json 返回
     */
    @PostMapping("/register") // 注册
    public BaseResponse<LoginAndRegisterResponse> register(@Valid @RequestBody UserRegisterRequest userRegisterRequest) {
        return ResultUtils.success(userService.register(userRegisterRequest));
    }

    @PostMapping("/login/password") // 密码登录
    public BaseResponse<LoginAndRegisterResponse> loginPassword( // <T>占位符
            @Valid @RequestBody UserLoginPasswordRequest userLoginPasswordRequest) {
        return ResultUtils.success(userService.loginPassword(userLoginPasswordRequest));
    }

    @PostMapping("/login/code") // 验证码登录
    public BaseResponse<LoginAndRegisterResponse> loginCode(
            @Valid @RequestBody UserLoginCodeRequest userLoginCodeRequest) {
        return ResultUtils.success(userService.loginCode(userLoginCodeRequest));
    }

    @GetMapping("/logout")
    public BaseResponse<Boolean> logout(HttpServletRequest request) {
        String accessToken = request.getHeader("Access-Token"); // 取出令牌
        Claims claims = jwtUtil.parse(accessToken); // 检验读取accessToken信息
        ThrowUtils.throwIf(claims == null, ErrorCode.NOT_LOGIN_ERROR);

        return ResultUtils.success(userService.logout(claims.getSubject())); // service清除claims中uid的登录信息，返回true
    }

    // 用 旧refreshToken 换取 新accessToken和新refreshToken
    @PostMapping("/refresh")
    public BaseResponse<TokenResponse> refreshToken(HttpServletRequest request) {
        String refreshToken = request.getHeader("Refresh-Token");
        ThrowUtils.throwIf(StringUtils.isBlank(refreshToken), ErrorCode.PARAMS_ERROR);
        return ResultUtils.success(userService.refreshToken(refreshToken));
    }
}
