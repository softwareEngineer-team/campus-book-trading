package com.campus.booktrading.common.response;

import org.slf4j.MDC;

public record ApiResponse<T>(
        String code,
        String message,
        T data,
        String requestId
) {

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(
                "OK",
                "操作成功",
                data,
                MDC.get("requestId")
        );
    }

    public static ApiResponse<Void> failure(ErrorCode errorCode) {
        return failure(errorCode, errorCode.getMessage());
    }

    public static ApiResponse<Void> failure(
            ErrorCode errorCode,
            String message
    ) {
        return new ApiResponse<>(
                errorCode.name(),
                message,
                null,
                MDC.get("requestId")
        );
    }
}