package com.krikbuzz.live.modules.predictions.repository;

import com.krikbuzz.live.modules.predictions.entity.FanParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FanParticipantRepository extends JpaRepository<FanParticipant, String> {
}
