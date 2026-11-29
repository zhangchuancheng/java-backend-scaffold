package com.zcccode.initproject.model.vo;

import lombok.Data;

@Data // 创建读取写入方法
public class LoginAndRegisterResponse {

    /*
    注册响应
    服务器（后端）发给客户端（apifox）什么内容
     */
    private Long userId;
    private String email;
    private String nickname;
    private String avatar; // 头像图片地址
    private Integer gender; // '0' 表示女，'1' 表示男，'2' 表示未知（默认）
    private String description; // 个性签名

    /*
    定义通行证有效时间段
    最后返回给前端data
     */
    private String accessToken;
    private String refreshToken;
}
