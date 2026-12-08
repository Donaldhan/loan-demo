package com.loandemo.payment;

public interface PaymentChannelGateway {

    ChannelResult pay(String paymentNo, long amountMinor, String currency);

    ChannelResult query(String paymentNo);
}
