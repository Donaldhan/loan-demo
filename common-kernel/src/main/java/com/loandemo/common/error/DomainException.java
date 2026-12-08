package com.loandemo.common.error;

/**
 * 业务可预期异常。code 用于 API 返回和日志检索。
 */
public class DomainException extends RuntimeException {

    private final String code;

    public DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
