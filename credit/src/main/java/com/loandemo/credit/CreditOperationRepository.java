package com.loandemo.credit;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CreditOperationRepository extends JpaRepository<CreditOperation, String> {

    boolean existsByBizTypeAndBizIdAndOperationType(String bizType, String bizId, CreditOperationType operationType);
}
