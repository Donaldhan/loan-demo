package com.loandemo.app.web;

import com.loandemo.identity.Customer;
import com.loandemo.identity.IdentityService;
import com.loandemo.identity.KycRecord;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final IdentityService identityService;

    public CustomerController(IdentityService identityService) {
        this.identityService = identityService;
    }

    @PostMapping
    public Customer create(@RequestBody CreateCustomerRequest request) {
        return identityService.register(request.fullName(), request.mobile());
    }

    @PostMapping("/{customerId}/kyc")
    public KycRecord verifyKyc(@PathVariable String customerId, @RequestBody VerifyKycRequest request) {
        return identityService.verifyKyc(customerId, request.idType(), request.idNumber());
    }

    @GetMapping("/{customerId}")
    public Customer get(@PathVariable String customerId) {
        return identityService.requireCustomer(customerId);
    }

    public record CreateCustomerRequest(String fullName, String mobile) {
    }

    public record VerifyKycRequest(String idType, String idNumber) {
    }
}
