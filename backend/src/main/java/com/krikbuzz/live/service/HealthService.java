package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.HealthResponse;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    public HealthResponse getHealth() {
        return new HealthResponse("ok");
    }
}
