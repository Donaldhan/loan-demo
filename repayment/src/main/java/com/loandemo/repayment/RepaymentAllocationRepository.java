package com.loandemo.repayment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RepaymentAllocationRepository extends JpaRepository<RepaymentAllocation, String> {

    List<RepaymentAllocation> findByRepaymentId(String repaymentId);
}
