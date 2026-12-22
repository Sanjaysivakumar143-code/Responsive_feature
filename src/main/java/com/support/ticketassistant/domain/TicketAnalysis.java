package com.support.ticketassistant.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public class TicketAnalysis {

    @Enumerated(EnumType.STRING)
    private Category category;

    @Column(length = 1000)
    private String summary;

    @Column(length = 2000)
    private String suggestedResponse;

    @Enumerated(EnumType.STRING)
    private Team recommendedTeam;

    private Double confidence;

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getSuggestedResponse() { return suggestedResponse; }
    public void setSuggestedResponse(String suggestedResponse) { this.suggestedResponse = suggestedResponse; }

    public Team getRecommendedTeam() { return recommendedTeam; }
    public void setRecommendedTeam(Team recommendedTeam) { this.recommendedTeam = recommendedTeam; }

    public Double getConfidence() { return confidence; }
    public void setConfidence(Double confidence) { this.confidence = confidence; }
}
