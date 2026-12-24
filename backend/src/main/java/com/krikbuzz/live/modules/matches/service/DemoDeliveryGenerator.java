package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.ExtraType;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class DemoDeliveryGenerator {

    public DeliveryOutcome generate() {
        return generateOutcome();
    }

    private DeliveryOutcome generateOutcome() {
        int event = ThreadLocalRandom.current().nextInt(100);
        if (event < 31) {
            return outcome(0, 0, ExtraType.NONE, false, null);
        }
        if (event < 52) {
            return outcome(1, 0, ExtraType.NONE, false, null);
        }
        if (event < 62) {
            return outcome(2, 0, ExtraType.NONE, false, null);
        }
        if (event < 65) {
            return outcome(3, 0, ExtraType.NONE, false, null);
        }
        if (event < 80) {
            return outcome(4, 0, ExtraType.NONE, false, null);
        }
        if (event < 86) {
            return outcome(6, 0, ExtraType.NONE, false, null);
        }
        if (event < 92) {
            return outcome(0, ThreadLocalRandom.current().nextInt(1, 4), ExtraType.WIDE, false, null);
        }
        if (event < 96) {
            return outcome(ThreadLocalRandom.current().nextInt(0, 3), 1, ExtraType.NO_BALL, false, null);
        }
        if (event < 99) {
            return outcome(0, 0, ExtraType.NONE, true,
                    ThreadLocalRandom.current().nextBoolean() ? "BOWLED" : "CAUGHT");
        }
        return outcome(0, ThreadLocalRandom.current().nextInt(1, 3),
                ThreadLocalRandom.current().nextBoolean() ? ExtraType.BYE : ExtraType.LEG_BYE, false, null);
    }

    private DeliveryOutcome outcome(
            int runs,
            int extras,
            ExtraType extraType,
            boolean wicket,
            String wicketType
    ) {
        return new DeliveryOutcome(runs, extras, extraType, wicket, wicketType);
    }
}
