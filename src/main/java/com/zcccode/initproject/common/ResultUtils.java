package com.zcccode.initproject.common;

/**
 * 统一响应构建工具。
 */
public class ResultUtils {

    public static <T> BaseResponse<T> success(T data) {
        // 成功时返回的json
        return new BaseResponse<>(200, data, "ok");
    }

    public static BaseResponse<?> error(ErrorCode errorCode) {
        return new BaseResponse<>(errorCode);
    }

    public static BaseResponse<?> error(int code, String message) {
        return new BaseResponse<>(code, null, message);
    }

    public static BaseResponse<?> error(ErrorCode errorCode, String message) {
        return new BaseResponse<>(errorCode.getCode(), null, message);
    }
}
