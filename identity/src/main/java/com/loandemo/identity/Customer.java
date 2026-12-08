package com.loandemo.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "customer", uniqueConstraints = @UniqueConstraint(name = "uk_customer_no", columnNames = "customer_no"))
@Getter
@NoArgsConstructor
public class Customer {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "customer_no", nullable = false, length = 32)
    private String customerNo;

    @Column(name = "full_name", nullable = false, length = 128)
    private String fullName;

    @Column(nullable = false, length = 32)
    private String mobile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CustomerStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static Customer create(String id, String customerNo, String fullName, String mobile, Instant createdAt) {
        Customer customer = new Customer();
        customer.id = id;
        customer.customerNo = customerNo;
        customer.fullName = fullName;
        customer.mobile = mobile;
        customer.status = CustomerStatus.ACTIVE;
        customer.createdAt = createdAt;
        return customer;
    }

    public void block() {
        this.status = CustomerStatus.BLOCKED;
    }
}
