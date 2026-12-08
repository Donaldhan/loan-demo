package com.loandemo.contract;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "contract",
        uniqueConstraints = @UniqueConstraint(name = "uk_contract_no", columnNames = "contract_no"),
        indexes = @Index(name = "idx_contract_loan", columnList = "loan_id"))
@Getter
@NoArgsConstructor
public class Contract {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "contract_no", nullable = false, length = 32)
    private String contractNo;

    @Column(name = "loan_id", nullable = false, length = 64)
    private String loanId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "contract_version", nullable = false)
    private int contractVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ContractStatus status;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "signed_at")
    private Instant signedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static Contract signed(String id,
                                  String contractNo,
                                  String loanId,
                                  String customerId,
                                  String contentHash,
                                  Instant now) {
        Contract contract = new Contract();
        contract.id = id;
        contract.contractNo = contractNo;
        contract.loanId = loanId;
        contract.customerId = customerId;
        contract.contractVersion = 1;
        contract.status = ContractStatus.SIGNED;
        contract.contentHash = contentHash;
        contract.signedAt = now;
        contract.createdAt = now;
        return contract;
    }

    public void voidContract() {
        this.status = ContractStatus.VOID;
    }
}
