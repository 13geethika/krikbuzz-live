package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.ExtraType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class DemoDeliveryGenerator {

    private static final List<String> HARBOR_BATTERS = List.of(
            "Aarav Mehta", "Kabir Rao", "Dev Malhotra", "Ishaan Kapoor",
            "Rohan Iyer", "Arjun Nair", "Vihaan Shah", "Kunal Desai",
            "Aditya Bose", "Yash Menon", "Neel Joshi"
    );
    private static final List<String> SUMMIT_BATTERS = List.of(
            "Oliver Bennett", "Noah Williams", "Ethan Clarke", "Liam Foster",
            "Jack Morgan", "Harry Cooper", "Leo Mitchell", "Mason Brooks",
            "Theo Parker", "Oscar Hughes", "Finn Campbell"
    );
    private static final List<String> HARBOR_BOWLERS = List.of(
            "Arjun Nair", "Vihaan Shah", "Kunal Desai", "Yash Menon", "Neel Joshi"
    );
    private static final List<String> SUMMIT_BOWLERS = List.of(
            "Jack Morgan", "Harry Cooper", "Leo Mitchell", "Oscar Hughes", "Finn Campbell"
    );

    public GeneratedDelivery generate(Match match, long sequence) {
        boolean harborBatting = match.getCurrentInnings() % 2 == 1;
        List<String> batters = harborBatting ? HARBOR_BATTERS : SUMMIT_BATTERS;
        List<String> bowlers = harborBatting ? SUMMIT_BOWLERS : HARBOR_BOWLERS;
        int batterIndex = Math.floorMod(sequence + match.getWickets(), batters.size());
        int bowlerIndex = Math.floorMod(sequence, bowlers.size());

        return new GeneratedDelivery(
                batters.get(batterIndex),
                bowlers.get(bowlerIndex),
                generateOutcome()
        );
    }

    private DeliveryOutcome generateOutcome() {
        int event = ThreadLocalRandom.current().nextInt(100);
        if (event < 31) {
            return outcome(0, 0, "NONE", false, null);
        }
        if (event < 52) {
            return outcome(1, 0, "NONE", false, null);
        }
        if (event < 62) {
            return outcome(2, 0, "NONE", false, null);
        }
        if (event < 65) {
            return outcome(3, 0, "NONE", false, null);
        }
        if (event < 80) {
            return outcome(4, 0, "NONE", false, null);
        }
        if (event < 86) {
            return outcome(6, 0, "NONE", false, null);
        }
        if (event < 92) {
            return outcome(0, ThreadLocalRandom.current().nextInt(1, 4), "WIDE", false, null);
        }
        if (event < 96) {
            return outcome(ThreadLocalRandom.current().nextInt(0, 3), 1, "NO_BALL", false, null);
        }
        if (event < 99) {
            return outcome(0, 0, "NONE", true, ThreadLocalRandom.current().nextBoolean() ? "BOWLED" : "CAUGHT");
        }
        return outcome(0, ThreadLocalRandom.current().nextInt(1, 3),
                ThreadLocalRandom.current().nextBoolean() ? "BYE" : "LEG_BYE", false, null);
    }

    private DeliveryOutcome outcome(int runs, int extras, String extraType, boolean wicket, String wicketType) {
        return new DeliveryOutcome(
                runs,
                extras,
                ExtraType.valueOf(extraType),
                wicket,
                wicketType
        );
    }
}
