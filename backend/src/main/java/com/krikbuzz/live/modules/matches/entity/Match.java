package com.krikbuzz.live.modules.matches.entity;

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

    @Min(1)
    @Column(name = "current_cycle", nullable = false)
    private int currentCycle = 1;

    @Min(0)
    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Min(0)
    @Column(nullable = false)
    private int wickets;

    @Min(0)
    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @Column(name = "overs_limit", nullable = false)
    private int oversLimit;

    @Column(name = "innings_limit", nullable = false)
    private int inningsLimit;

    @Column(name = "target_runs")
    private Integer targetRuns;

    @Column(length = 255)
    private String result;

    @Column(length = 80)
    private String striker;

    @Column(name = "non_striker", length = 80)
    private String nonStriker;

    @Column(name = "current_bowler", length = 80)
    private String currentBowler;

    @Column(name = "previous_bowler", length = 80)
    private String previousBowler;

    @Column(name = "next_batter_index", nullable = false)
    private int nextBatterIndex;

    @Column(name = "next_bowler_index", nullable = false)
    private int nextBowlerIndex;

    @Column(name = "last_delivery_seq", nullable = false)
    private long lastDeliverySeq;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Match() {
    }

    public Match(String id, String matchName, String team1, String team2, MatchStatus status) {
        this(id, matchName, team1, team2, status, 20, 2);
    }

    public Match(
            String id,
            String matchName,
            String team1,
            String team2,
            MatchStatus status,
            int oversLimit,
            int inningsLimit
    ) {
        this.id = id;
        this.matchName = matchName;
        this.team1 = team1;
        this.team2 = team2;
        this.status = status;
        this.currentInnings = 1;
        this.oversLimit = oversLimit;
        this.inningsLimit = inningsLimit;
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

    public int getCurrentCycle() {
        return currentCycle;
    }

    public void setCurrentCycle(int currentCycle) {
        this.currentCycle = currentCycle;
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

    public int getOversLimit() {
        return oversLimit;
    }

    public void setOversLimit(int oversLimit) {
        this.oversLimit = oversLimit;
    }

    public int getInningsLimit() {
        return inningsLimit;
    }

    public void setInningsLimit(int inningsLimit) {
        this.inningsLimit = inningsLimit;
    }

    public Integer getTargetRuns() {
        return targetRuns;
    }

    public void setTargetRuns(Integer targetRuns) {
        this.targetRuns = targetRuns;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getStriker() {
        return striker;
    }

    public void setStriker(String striker) {
        this.striker = striker;
    }

    public String getNonStriker() {
        return nonStriker;
    }

    public void setNonStriker(String nonStriker) {
        this.nonStriker = nonStriker;
    }

    public String getCurrentBowler() {
        return currentBowler;
    }

    public void setCurrentBowler(String currentBowler) {
        this.currentBowler = currentBowler;
    }

    public String getPreviousBowler() {
        return previousBowler;
    }

    public void setPreviousBowler(String previousBowler) {
        this.previousBowler = previousBowler;
    }

    public int getNextBatterIndex() {
        return nextBatterIndex;
    }

    public void setNextBatterIndex(int nextBatterIndex) {
        this.nextBatterIndex = nextBatterIndex;
    }

    public int getNextBowlerIndex() {
        return nextBowlerIndex;
    }

    public void setNextBowlerIndex(int nextBowlerIndex) {
        this.nextBowlerIndex = nextBowlerIndex;
    }

    public long getLastDeliverySeq() {
        return lastDeliverySeq;
    }

    public void setLastDeliverySeq(long lastDeliverySeq) {
        this.lastDeliverySeq = lastDeliverySeq;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
