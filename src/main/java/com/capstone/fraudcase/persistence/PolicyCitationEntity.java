package com.capstone.fraudcase.persistence;

import jakarta.persistence.*;

@Entity
@Table(name = "policy_citation", indexes = @Index(columnList = "recommendationId"))
public class PolicyCitationEntity {

    @Id
    private String citationId;

    @Column(nullable = false)
    private String recommendationId;

    private String source;
    private String section;
    private String chunkId;
    private Double score;

    public String getCitationId() { return citationId; }
    public void setCitationId(String v) { this.citationId = v; }
    public String getRecommendationId() { return recommendationId; }
    public void setRecommendationId(String v) { this.recommendationId = v; }
    public String getSource() { return source; }
    public void setSource(String v) { this.source = v; }
    public String getSection() { return section; }
    public void setSection(String v) { this.section = v; }
    public String getChunkId() { return chunkId; }
    public void setChunkId(String v) { this.chunkId = v; }
    public Double getScore() { return score; }
    public void setScore(Double v) { this.score = v; }
}
