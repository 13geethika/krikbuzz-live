package com.krikbuzz.live.config;

import com.krikbuzz.live.service.DemoMatchService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DemoMatchInitializer implements ApplicationRunner {

    private final DemoMatchService demoMatchService;

    public DemoMatchInitializer(DemoMatchService demoMatchService) {
        this.demoMatchService = demoMatchService;
    }

    @Override
    public void run(ApplicationArguments args) {
        demoMatchService.initializeDemoMatch();
    }
}
