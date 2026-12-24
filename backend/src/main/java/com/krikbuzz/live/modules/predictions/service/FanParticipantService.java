package com.krikbuzz.live.modules.predictions.service;

import com.krikbuzz.live.modules.predictions.entity.FanParticipant;
import com.krikbuzz.live.modules.predictions.repository.FanParticipantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FanParticipantService {

    private final FanParticipantRepository participantRepository;

    public FanParticipantService(FanParticipantRepository participantRepository) {
        this.participantRepository = participantRepository;
    }

    @Transactional
    public synchronized FanParticipant getOrCreateLocalParticipant(String participantId) {
        return participantRepository.findById(participantId)
                .orElseGet(() -> participantRepository.save(new FanParticipant(
                        participantId,
                        localDisplayName(participantId)
                )));
    }

    private String localDisplayName(String participantId) {
        String suffix = participantId.substring(Math.max(0, participantId.length() - 6));
        return "Local demo participant #" + suffix;
    }
}
