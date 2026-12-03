package com.zcccode.initproject.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.zcccode.initproject.domain.User;
import com.zcccode.initproject.model.dto.UserLoginCodeRequest;
import com.zcccode.initproject.model.dto.UserLoginPasswordRequest;
import com.zcccode.initproject.model.dto.UserRegisterRequest;
import com.zcccode.initproject.model.vo.LoginAndRegisterResponse;
import com.zcccode.initproject.model.vo.TokenResponse;

public interface UserService extends IService<User> {

    // 给targetEmail发送验证码
    void sendCaptcha(String targetEmail);

    LoginAndRegisterResponse register(UserRegisterRequest userRegisterRequest);

    LoginAndRegisterResponse loginPassword(UserLoginPasswordRequest userLoginPasswordRequest);

    LoginAndRegisterResponse loginCode(UserLoginCodeRequest userLoginCodeRequest);

    boolean logout(String userId);

    TokenResponse refreshToken(String refreshToken);
}
