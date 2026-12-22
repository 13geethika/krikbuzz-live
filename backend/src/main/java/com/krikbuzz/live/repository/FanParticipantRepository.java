package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.FanParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FanParticipantRepository extends JpaRepository<FanParticipant, String> {
}
