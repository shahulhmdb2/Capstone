package com.capstone.fraudcase.persistence;

import com.capstone.fraudcase.domain.Enums.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transaction_claim", uniqueConstraints =
        @UniqueConstraint(columnNames = {"caseId", "transactionRef"}))
public class TransactionClaimEntity {

    @Id
    private String claimId;

    @Column(nullable = false)
    private String caseId;

    @Column(nullable = false)
    private String transactionRef;

    private Instant txnTimestamp;
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private Currency currency;

    private String merchant;

    @Enumerated(EnumType.STRING)
    private TransactionChannel channel;

    @Enumerated(EnumType.STRING)
    private TransactionStatus status;

    public String getClaimId() { return claimId; }
    public void setClaimId(String v) { this.claimId = v; }
    public String getCaseId() { return caseId; }
    public void setCaseId(String v) { this.caseId = v; }
    public String getTransactionRef() { return transactionRef; }
    public void setTransactionRef(String v) { this.transactionRef = v; }
    public Instant getTxnTimestamp() { return txnTimestamp; }
    public void setTxnTimestamp(Instant v) { this.txnTimestamp = v; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal v) { this.amount = v; }
    public Currency getCurrency() { return currency; }
    public void setCurrency(Currency v) { this.currency = v; }
    public String getMerchant() { return merchant; }
    public void setMerchant(String v) { this.merchant = v; }
    public TransactionChannel getChannel() { return channel; }
    public void setChannel(TransactionChannel v) { this.channel = v; }
    public TransactionStatus getStatus() { return status; }
    public void setStatus(TransactionStatus v) { this.status = v; }
}
