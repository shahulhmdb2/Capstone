package com.capstone.fraudcase.persistence;

import com.capstone.fraudcase.domain.CaseState;
import com.capstone.fraudcase.domain.Enums.*;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "fraud_case")
public class FraudCaseEntity {

    @Id
    private String caseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CaseState state;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Channel channel;

    @Column(nullable = false)
    private String customerRef;

    @Enumerated(EnumType.STRING)
    private AccountAgeBand accountAgeBand;

    private Boolean customerPresent;

    @Column(length = 4000)
    private String statement;

    private Instant reportedAt;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    private boolean consentToInvestigate;

    // Claim fields (case-level)
    private Boolean recognisesMerchant;
    private Boolean cardPossession;

    @Enumerated(EnumType.STRING)
    private ClaimedIssue claimedIssue;

    @Enumerated(EnumType.STRING)
    private ContactOutcome contactOutcome;

    @Column(length = 2000)
    private String claimNote;

    @Lob
    private String attachmentsJson;

    public String getCaseId() { return caseId; }
    public void setCaseId(String caseId) { this.caseId = caseId; }
    public CaseState getState() { return state; }
    public void setState(CaseState state) { this.state = state; }
    public Channel getChannel() { return channel; }
    public void setChannel(Channel channel) { this.channel = channel; }
    public String getCustomerRef() { return customerRef; }
    public void setCustomerRef(String customerRef) { this.customerRef = customerRef; }
    public AccountAgeBand getAccountAgeBand() { return accountAgeBand; }
    public void setAccountAgeBand(AccountAgeBand accountAgeBand) { this.accountAgeBand = accountAgeBand; }
    public Boolean getCustomerPresent() { return customerPresent; }
    public void setCustomerPresent(Boolean customerPresent) { this.customerPresent = customerPresent; }
    public String getStatement() { return statement; }
    public void setStatement(String statement) { this.statement = statement; }
    public Instant getReportedAt() { return reportedAt; }
    public void setReportedAt(Instant reportedAt) { this.reportedAt = reportedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public boolean isConsentToInvestigate() { return consentToInvestigate; }
    public void setConsentToInvestigate(boolean v) { this.consentToInvestigate = v; }
    public Boolean getRecognisesMerchant() { return recognisesMerchant; }
    public void setRecognisesMerchant(Boolean v) { this.recognisesMerchant = v; }
    public Boolean getCardPossession() { return cardPossession; }
    public void setCardPossession(Boolean v) { this.cardPossession = v; }
    public ClaimedIssue getClaimedIssue() { return claimedIssue; }
    public void setClaimedIssue(ClaimedIssue v) { this.claimedIssue = v; }
    public ContactOutcome getContactOutcome() { return contactOutcome; }
    public void setContactOutcome(ContactOutcome v) { this.contactOutcome = v; }
    public String getClaimNote() { return claimNote; }
    public void setClaimNote(String v) { this.claimNote = v; }
    public String getAttachmentsJson() { return attachmentsJson; }
    public void setAttachmentsJson(String v) { this.attachmentsJson = v; }
}
