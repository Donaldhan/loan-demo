package com.loandemo.payment;

import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模拟渠道。金额最后两位决定渠道行为，便于稳定复现场景：
 * - xx99：渠道失败；
 * - xx77：渠道实际成功，但请求响应超时（平台记为 UNKNOWN）；
 * - 其他：成功。
 * 同时写入 channel_statement，模拟渠道对账文件。
 */
@Component
public class SimulatedPaymentChannelGateway implements PaymentChannelGateway {

    private final Map<String, ChannelResult> results = new ConcurrentHashMap<>();
    private final ChannelStatementRepository statementRepository;
    private final BusinessClock clock;

    public SimulatedPaymentChannelGateway(ChannelStatementRepository statementRepository, BusinessClock clock) {
        this.statementRepository = statementRepository;
        this.clock = clock;
    }

    @Override
    public ChannelResult pay(String paymentNo, long amountMinor, String currency) {
        long mod = amountMinor % 100;
        ChannelStatus actual = (mod == 99) ? ChannelStatus.FAILED : ChannelStatus.SUCCESS;
        String tradeNo = "CH" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        ChannelResult result = new ChannelResult(tradeNo, actual, actual == ChannelStatus.SUCCESS ? "accepted" : "rejected");

        results.put(paymentNo, result);
        saveStatement(paymentNo, tradeNo, amountMinor, currency, actual);

        if (mod == 77) {
            throw new ChannelTimeoutException("channel response timeout for " + paymentNo);
        }
        return result;
    }

    @Override
    public ChannelResult query(String paymentNo) {
        return results.getOrDefault(paymentNo, ChannelResult.unknown("channel has no record"));
    }

    private void saveStatement(String paymentNo,
                               String tradeNo,
                               long amountMinor,
                               String currency,
                               ChannelStatus status) {
        if (statementRepository.findByPaymentNo(paymentNo).isPresent()) {
            return;
        }
        statementRepository.save(ChannelStatement.create(
                Ids.uuid(),
                tradeNo,
                paymentNo,
                amountMinor,
                currency,
                status,
                clock.now(),
                clock.businessDate()
        ));
    }
}
