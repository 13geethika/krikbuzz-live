package com.krikbuzz.live.modules.matches.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "ball_deliveries",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_ball_match_seq",
                columnNames = {"match_id", "sequence_number"}
        )
)
public class BallDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "match_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_ball_delivery_match")
    )
    private Match match;

    @Column(name = "sequence_number", nullable = false)
    private long seq;

    @Column(nullable = false)
    private int innings;

    @Column(name = "cycle_number", nullable = false)
    private int cycleNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "ball_number", nullable = false)
    private int ballNumber;

    @Column(length = 80, nullable = false)
    private String batsman;

    @Column(length = 80, nullable = false)
    private String bowler;

    @Column(nullable = false)
    private int runs;

    @Column(nullable = false)
    private int extras;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_type", length = 16, nullable = false)
    private ExtraType extraType;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(nullable = false)
    private boolean wicket;

    @Column(name = "wicket_type", length = 32)
    private String wicketType;

    @Column(name = "legal_delivery", nullable = false)
    private boolean legalDelivery;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected BallDelivery() {
    }

    public BallDelivery(
            Match match,
            long seq,
            int innings,
            int overNumber,
            int ballNumber,
            String batsman,
            String bowler,
            int runs,
            int extras,
            ExtraType extraType,
            boolean wicket,
            String wicketType
    ) {
        this(match, seq, 1, innings, overNumber, ballNumber, batsman, bowler,
                runs, extras, extraType, wicket, wicketType);
    }

    public BallDelivery(
            Match match,
            long seq,
            int cycleNumber,
            int innings,
            int overNumber,
            int ballNumber,
            String batsman,
            String bowler,
            int runs,
            int extras,
            ExtraType extraType,
            boolean wicket,
            String wicketType
    ) {
        this.match = match;
        this.seq = seq;
        this.cycleNumber = cycleNumber;
        this.innings = innings;
        this.overNumber = overNumber;
        this.ballNumber = ballNumber;
        this.batsman = batsman;
        this.bowler = bowler;
        this.runs = runs;
        this.extras = extras;
        this.extraType = extraType;
        this.wicket = wicket;
        this.wicketType = wicketType;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public long getSeq() {
        return seq;
    }

    public int getInnings() {
        return innings;
    }

    public int getCycleNumber() {
        return cycleNumber;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public int getBallNumber() {
        return ballNumber;
    }

    public String getBatsman() {
        return batsman;
    }

    public String getBowler() {
        return bowler;
    }

    public int getRuns() {
        return runs;
    }

    public int getExtras() {
        return extras;
    }

    public ExtraType getExtraType() {
        return extraType;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public void setTotalRuns(int totalRuns) {
        this.totalRuns = totalRuns;
    }

    public boolean isWicket() {
        return wicket;
    }

    public String getWicketType() {
        return wicketType;
    }

    public boolean isLegalDelivery() {
        return legalDelivery;
    }

    public void setLegalDelivery(boolean legalDelivery) {
        this.legalDelivery = legalDelivery;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
