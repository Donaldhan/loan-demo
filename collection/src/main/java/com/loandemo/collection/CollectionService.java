package com.loandemo.collection;

import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CollectionService {

    private final CollectionCaseRepository repository;
    private final BusinessClock clock;

    public CollectionService(CollectionCaseRepository repository, BusinessClock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public CollectionCase refresh(String loanId, String customerId, int overdueDays, long overdueAmountMinor) {
        return repository.findByLoanId(loanId)
                .map(existing -> {
                    existing.update(overdueDays, overdueAmountMinor, clock.now());
                    return repository.save(existing);
                })
                .orElseGet(() -> repository.save(CollectionCase.open(
                        Ids.uuid(), loanId, customerId, overdueDays, overdueAmountMinor, clock.now()
                )));
    }
}
