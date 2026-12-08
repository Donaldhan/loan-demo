package com.loandemo.contract;

import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class ContractService {

    private final ContractRepository repository;
    private final BusinessClock clock;

    public ContractService(ContractRepository repository, BusinessClock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public Contract generateAndSign(String loanId,
                                    String customerId,
                                    long principalMinor,
                                    BigDecimal annualRate,
                                    int termMonths,
                                    String currency) {
        Optional<Contract> existing = repository.findByLoanId(loanId);
        if (existing.isPresent() && existing.get().getStatus() == ContractStatus.SIGNED) {
            return existing.get();
        }
        Instant now = clock.now();
        String content = "LOAN_CONTRACT|" + loanId + "|" + customerId + "|" + principalMinor
                + "|" + annualRate.toPlainString() + "|" + termMonths + "|" + currency;
        return repository.save(Contract.signed(
                Ids.uuid(),
                Ids.businessNo("CT"),
                loanId,
                customerId,
                sha256(content),
                now
        ));
    }

    public Contract requireByLoan(String loanId) {
        return repository.findByLoanId(loanId).orElse(null);
    }

    private String sha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
