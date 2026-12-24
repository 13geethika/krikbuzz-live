package com.krikbuzz.live.modules.health.service;

import com.krikbuzz.live.modules.health.dto.HealthResponse;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    public HealthResponse getHealth() {
        return new HealthResponse("ok");
    }
}
