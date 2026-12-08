package com.loandemo.payment;

/**
 * 渠道请求超时：结果未知，不能当作失败处理。
 */
public class ChannelTimeoutException extends RuntimeException {

    public ChannelTimeoutException(String message) {
        super(message);
    }
}
