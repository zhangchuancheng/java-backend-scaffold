package com.zcccode.initproject.model.vo;

import lombok.Builder;
import lombok.Data;

@Data // 生成读写方法
@Builder // 按变量填写两个值
public class TokenResponse {

    private String accessToken;
    private String refreshToken;
}
