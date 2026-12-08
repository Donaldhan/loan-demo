package com.loandemo.interest;

import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

@Service
public class InterestService {

    private final InterestAccrualRepository repository;
    private final BusinessClock clock;

    public InterestService(InterestAccrualRepository repository, BusinessClock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * 按日计提：日利息 = 剩余本金 * 年利率 / 365，四舍五入到最小货币单位。
     */
    @Transactional
    public InterestAccrual accrueDaily(String loanId, long principalBaseMinor, BigDecimal annualRate) {
        LocalDate businessDate = clock.businessDate();
        Optional<InterestAccrual> existing = repository.findByLoanIdAndAccrualDate(loanId, businessDate);
        if (existing.isPresent()) {
            return existing.get();
        }
        long interestMinor = BigDecimal.valueOf(principalBaseMinor)
                .multiply(annualRate)
                .divide(BigDecimal.valueOf(365), 0, RoundingMode.HALF_UP)
                .longValueExact();
        return repository.save(InterestAccrual.create(
                Ids.uuid(), loanId, businessDate, principalBaseMinor, annualRate, interestMinor, clock.now()
        ));
    }

    @Transactional
    public InterestAccrual markPosted(String accrualId) {
        InterestAccrual accrual = repository.findById(accrualId)
                .orElseThrow(() -> new IllegalArgumentException("accrual not found: " + accrualId));
        accrual.markPosted();
        return repository.save(accrual);
    }
}
