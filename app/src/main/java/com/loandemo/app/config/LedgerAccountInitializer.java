package com.loandemo.app.config;

import com.loandemo.common.money.Currencies;
import com.loandemo.ledger.LedgerService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class LedgerAccountInitializer implements ApplicationRunner {

    private final LedgerService ledgerService;
    private final String currency;

    public LedgerAccountInitializer(LedgerService ledgerService,
                                    @Value("${app.currency:" + Currencies.PHP + "}") String currency) {
        this.ledgerService = ledgerService;
        this.currency = currency;
    }

    @Override
    public void run(ApplicationArguments args) {
        ledgerService.ensurePlatformAccounts(currency);
    }
}
