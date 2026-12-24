package com.krikbuzz.live.modules.matches.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.simulator.enabled", havingValue = "true", matchIfMissing = true)
public class BallSimulatorService {

    private static final Logger logger = LoggerFactory.getLogger(BallSimulatorService.class);

    private final MatchSimulationService matchSimulationService;

    public BallSimulatorService(MatchSimulationService matchSimulationService) {
        this.matchSimulationService = matchSimulationService;
    }

    @Scheduled(fixedRate = 3000, initialDelay = 3000)
    public void simulateDemoDelivery() {
        try {
            matchSimulationService.simulateNextDemoDelivery();
        } catch (RuntimeException exception) {
            logger.error("Could not simulate the next delivery for the configured demo match.", exception);
        }
    }
}
