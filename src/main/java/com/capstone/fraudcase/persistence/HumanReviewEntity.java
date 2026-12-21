package com.capstone.fraudcase.persistence;

import com.capstone.fraudcase.domain.Enums.Disposition;
import com.capstone.fraudcase.domain.Enums.RecommendedRoute;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "human_review", indexes = @Index(columnList = "caseId"))
public class HumanReviewEntity {

    @Id
    private String reviewId;

    @Column(nullable = false)
    private String caseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Disposition disposition;

    @Enumerated(EnumType.STRING)
    private RecommendedRoute modifiedRoute;

    @Column(length = 4000)
    private String reason;

    private String reviewerRef;

    @Column(nullable = false)
    private Instant reviewedAt;

    public String getReviewId() { return reviewId; }
    public void setReviewId(String v) { this.reviewId = v; }
    public String getCaseId() { return caseId; }
    public void setCaseId(String v) { this.caseId = v; }
    public Disposition getDisposition() { return disposition; }
    public void setDisposition(Disposition v) { this.disposition = v; }
    public RecommendedRoute getModifiedRoute() { return modifiedRoute; }
    public void setModifiedRoute(RecommendedRoute v) { this.modifiedRoute = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
    public String getReviewerRef() { return reviewerRef; }
    public void setReviewerRef(String v) { this.reviewerRef = v; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant v) { this.reviewedAt = v; }
}
