package com.krikbuzz.live.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

@Entity
@Table(name = "cricket_matches")
public class Match {

    @Id
    @Column(length = 64, nullable = false, updatable = false)
    private String id;

    @NotBlank
    @Size(max = 128)
    @Column(name = "match_name", length = 128, nullable = false)
    private String matchName;

    @NotBlank
    @Size(max = 80)
    @Column(length = 80, nullable = false)
    private String team1;

    @NotBlank
    @Size(max = 80)
    @Column(length = 80, nullable = false)
    private String team2;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private MatchStatus status;

    @Min(1)
    @Column(name = "current_innings", nullable = false)
    private int currentInnings;

    @Min(0)
    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Min(0)
    @Column(nullable = false)
    private int wickets;

    @Min(0)
    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Match() {
    }

    public Match(String id, String matchName, String team1, String team2, MatchStatus status) {
        this.id = id;
        this.matchName = matchName;
        this.team1 = team1;
        this.team2 = team2;
        this.status = status;
        this.currentInnings = 1;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getMatchName() {
        return matchName;
    }

    public String getTeam1() {
        return team1;
    }

    public String getTeam2() {
        return team2;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public void setStatus(MatchStatus status) {
        this.status = status;
    }

    public int getCurrentInnings() {
        return currentInnings;
    }

    public void setCurrentInnings(int currentInnings) {
        this.currentInnings = currentInnings;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public void setTotalRuns(int totalRuns) {
        this.totalRuns = totalRuns;
    }

    public int getWickets() {
        return wickets;
    }

    public void setWickets(int wickets) {
        this.wickets = wickets;
    }

    public int getLegalBalls() {
        return legalBalls;
    }

    public void setLegalBalls(int legalBalls) {
        this.legalBalls = legalBalls;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
