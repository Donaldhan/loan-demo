package com.loandemo.payment;

public record ChannelResult(String channelTradeNo, ChannelStatus status, String message) {

    public static ChannelResult success(String channelTradeNo) {
        return new ChannelResult(channelTradeNo, ChannelStatus.SUCCESS, "success");
    }

    public static ChannelResult failed(String message) {
        return new ChannelResult(null, ChannelStatus.FAILED, message);
    }

    public static ChannelResult unknown(String message) {
        return new ChannelResult(null, ChannelStatus.UNKNOWN, message);
    }
}
