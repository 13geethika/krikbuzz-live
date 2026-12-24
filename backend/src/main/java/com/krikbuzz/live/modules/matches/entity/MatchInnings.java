package com.krikbuzz.live.modules.matches.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "match_innings",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_match_innings_cycle_number",
                columnNames = {"match_id", "cycle_number", "innings_number"}
        )
)
public class MatchInnings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "match_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_match_innings_match")
    )
    private Match match;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "cycle_number", nullable = false)
    private int cycleNumber;

    @Column(name = "batting_team", length = 80, nullable = false)
    private String battingTeam;

    @Column(name = "bowling_team", length = 80, nullable = false)
    private String bowlingTeam;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(nullable = false)
    private int wickets;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @Column(name = "target_runs")
    private Integer targetRuns;

    @Column(nullable = false)
    private boolean completed;

    @Column(length = 255)
    private String result;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MatchInnings() {
    }

    public MatchInnings(
            Match match,
            int inningsNumber,
            String battingTeam,
            String bowlingTeam,
            Integer targetRuns
    ) {
        this(match, 1, inningsNumber, battingTeam, bowlingTeam, targetRuns);
    }

    public MatchInnings(
            Match match,
            int cycleNumber,
            int inningsNumber,
            String battingTeam,
            String bowlingTeam,
            Integer targetRuns
    ) {
        this.match = match;
        this.cycleNumber = cycleNumber;
        this.inningsNumber = inningsNumber;
        this.battingTeam = battingTeam;
        this.bowlingTeam = bowlingTeam;
        this.targetRuns = targetRuns;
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

    public Long getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public int getInningsNumber() {
        return inningsNumber;
    }

    public int getCycleNumber() {
        return cycleNumber;
    }

    public String getBattingTeam() {
        return battingTeam;
    }

    public String getBowlingTeam() {
        return bowlingTeam;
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

    public Integer getTargetRuns() {
        return targetRuns;
    }

    public void setTargetRuns(Integer targetRuns) {
        this.targetRuns = targetRuns;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }
}
