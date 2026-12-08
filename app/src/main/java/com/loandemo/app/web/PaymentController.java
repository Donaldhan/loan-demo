package com.loandemo.app.web;

import com.loandemo.app.service.PaymentCompletionService;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.payment.PaymentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentCompletionService paymentCompletionService;

    public PaymentController(PaymentService paymentService,
                             PaymentCompletionService paymentCompletionService) {
        this.paymentService = paymentService;
        this.paymentCompletionService = paymentCompletionService;
    }

    @GetMapping("/{paymentNo}")
    public PaymentOrder get(@PathVariable String paymentNo) {
        return paymentService.require(paymentNo);
    }

    /**
     * 查询渠道并推进支付状态。若渠道确认成功，则执行幂等的记账与业务完成动作。
     */
    @PostMapping("/{paymentNo}/refresh")
    public PaymentOrder refresh(@PathVariable String paymentNo) {
        PaymentOrder payment = paymentService.refreshFromChannel(paymentNo);
        if (payment.getStatus() == com.loandemo.payment.PaymentStatus.SUCCESS) {
            paymentCompletionService.complete(payment);
        }
        return paymentService.require(paymentNo);
    }
}
