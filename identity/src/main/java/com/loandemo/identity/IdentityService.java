package com.loandemo.identity;

import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class IdentityService {

    private final CustomerRepository customerRepository;
    private final KycRecordRepository kycRecordRepository;
    private final BusinessClock clock;

    public IdentityService(CustomerRepository customerRepository,
                           KycRecordRepository kycRecordRepository,
                           BusinessClock clock) {
        this.customerRepository = customerRepository;
        this.kycRecordRepository = kycRecordRepository;
        this.clock = clock;
    }

    @Transactional
    public Customer register(String fullName, String mobile) {
        if (fullName == null || fullName.isBlank()) {
            throw new DomainException("CUSTOMER_NAME_REQUIRED", "full name is required");
        }
        if (mobile == null || mobile.isBlank()) {
            throw new DomainException("CUSTOMER_MOBILE_REQUIRED", "mobile is required");
        }
        Instant now = clock.now();
        return customerRepository.save(
                Customer.create(Ids.uuid(), Ids.businessNo("CUST"), fullName, mobile, now)
        );
    }

    @Transactional
    public KycRecord verifyKyc(String customerId, String idType, String idNumber) {
        Customer customer = requireCustomer(customerId);
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new DomainException("CUSTOMER_NOT_ACTIVE", "customer is not active");
        }
        Instant now = clock.now();
        return kycRecordRepository.save(
                KycRecord.verified(Ids.uuid(), customerId, idType, mask(idNumber), now)
        );
    }

    public Customer requireCustomer(String customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new DomainException("CUSTOMER_NOT_FOUND", "customer not found: " + customerId));
    }

    public boolean isKycVerified(String customerId) {
        return kycRecordRepository
                .findTopByCustomerIdAndStatusOrderByVerifiedAtDesc(customerId, KycStatus.VERIFIED)
                .isPresent();
    }

    private String mask(String idNumber) {
        if (idNumber == null || idNumber.length() <= 4) {
            return "****";
        }
        return "****" + idNumber.substring(idNumber.length() - 4);
    }
}
