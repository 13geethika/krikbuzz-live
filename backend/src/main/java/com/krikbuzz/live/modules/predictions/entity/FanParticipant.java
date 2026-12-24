package com.krikbuzz.live.modules.predictions.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "fan_participants")
public class FanParticipant {

    @Id
    @Column(name = "participant_id", length = 64, nullable = false, updatable = false)
    private String participantId;

    @Column(name = "display_name", length = 80, nullable = false)
    private String displayName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FanParticipant() {
    }

    public FanParticipant(String participantId, String displayName) {
        this.participantId = participantId;
        this.displayName = displayName;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public String getParticipantId() {
        return participantId;
    }

    public String getDisplayName() {
        return displayName;
    }
}
