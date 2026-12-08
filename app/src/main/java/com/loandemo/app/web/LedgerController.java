package com.loandemo.app.web;

import com.loandemo.ledger.LedgerAccountBalance;
import com.loandemo.ledger.LedgerEntry;
import com.loandemo.ledger.LedgerQueryService;
import com.loandemo.ledger.LedgerService;
import com.loandemo.ledger.LedgerTransaction;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ledger")
public class LedgerController {

    private final LedgerService ledgerService;
    private final LedgerQueryService ledgerQueryService;

    public LedgerController(LedgerService ledgerService, LedgerQueryService ledgerQueryService) {
        this.ledgerService = ledgerService;
        this.ledgerQueryService = ledgerQueryService;
    }

    @GetMapping("/transactions/{transactionId}")
    public TransactionView transaction(@PathVariable String transactionId) {
        LedgerTransaction transaction = ledgerService.requireTransaction(transactionId);
        List<LedgerEntry> entries = ledgerService.entriesOf(transactionId);
        return new TransactionView(transaction, entries);
    }

    @GetMapping("/accounts/{accountId}/balance")
    public LedgerAccountBalance balance(@PathVariable String accountId) {
        return ledgerService.balanceOf(accountId);
    }

    @GetMapping("/control-balances")
    public List<LedgerQueryService.ControlBalanceView> controlBalances() {
        return ledgerQueryService.controlBalances();
    }

    @GetMapping("/subledger-balances")
    public List<LedgerQueryService.SubledgerBalanceView> subledgerBalances() {
        return ledgerQueryService.subledgerBalances();
    }

    public record TransactionView(LedgerTransaction transaction, List<LedgerEntry> entries) {
    }
}
