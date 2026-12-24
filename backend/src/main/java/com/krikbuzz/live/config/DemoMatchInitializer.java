package com.krikbuzz.live.config;

import com.krikbuzz.live.modules.matches.service.DemoMatchService;
import com.krikbuzz.live.modules.matches.service.LegacyDemoMatchStateRepairService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DemoMatchInitializer implements ApplicationRunner {

    private final DemoMatchService demoMatchService;
    private final LegacyDemoMatchStateRepairService stateRepairService;

    public DemoMatchInitializer(
            DemoMatchService demoMatchService,
            LegacyDemoMatchStateRepairService stateRepairService
    ) {
        this.demoMatchService = demoMatchService;
        this.stateRepairService = stateRepairService;
    }

    @Override
    public void run(ApplicationArguments args) {
        stateRepairService.repairDemoMatch(DemoMatchService.DEMO_MATCH_ID);
        demoMatchService.initializeDemoMatch();
        stateRepairService.repairDemoMatch(demoMatchService.getDemoMatchId());
    }
}
