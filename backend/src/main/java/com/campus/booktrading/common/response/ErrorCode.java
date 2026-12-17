package com.campus.booktrading.common.response;

import org.springframework.http.HttpStatus;

public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "请求参数不合法"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "请先登录"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "邮箱或密码错误"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "无权执行此操作"),
    ACCOUNT_BANNED(HttpStatus.FORBIDDEN, "账号已封禁"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "资源不存在或不可访问"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "请求方法不支持"),
    UNSUPPORTED_MEDIA_TYPE(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE, "请求内容类型不支持"),
    STATE_CONFLICT(HttpStatus.CONFLICT, "当前状态不允许此操作"),
    DATABASE_UNAVAILABLE(
            HttpStatus.SERVICE_UNAVAILABLE, "数据库暂时不可用"),
    REQUEST_ERROR(HttpStatus.BAD_REQUEST, "请求无法处理"),
    INTERNAL_ERROR(
            HttpStatus.INTERNAL_SERVER_ERROR, "系统暂时无法处理请求");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
