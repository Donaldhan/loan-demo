package com.loandemo.app.web;

import com.loandemo.common.money.Currencies;
import com.loandemo.common.money.Money;
import com.loandemo.credit.CreditAccount;
import com.loandemo.credit.CreditService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/customers/{customerId}/credit-account")
public class CreditController {

    private final CreditService creditService;

    public CreditController(CreditService creditService) {
        this.creditService = creditService;
    }

    @PostMapping
    public CreditAccount open(@PathVariable String customerId, @RequestBody OpenCreditRequest request) {
        String currency = request.currency() == null ? Currencies.PHP : request.currency();
        long limitMinor = Money.ofMajor(request.limit(), currency).minor();
        return creditService.openAccount(customerId, limitMinor, currency);
    }

    @GetMapping
    public CreditAccount get(@PathVariable String customerId) {
        return creditService.requireByCustomer(customerId);
    }

    public record OpenCreditRequest(BigDecimal limit, String currency) {
    }
}
