package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.ExtraType;

public record DeliveryOutcome(
        int runs,
        int extras,
        ExtraType extraType,
        boolean wicket,
        String wicketType
) {
    public DeliveryOutcome {
        if (runs < 0 || extras < 0) {
            throw new IllegalArgumentException("Runs and extras cannot be negative.");
        }
        if (extraType == null) {
            throw new IllegalArgumentException("Extra type is required.");
        }
        if ((extraType == ExtraType.NONE) != (extras == 0)) {
            throw new IllegalArgumentException("Extras must match the selected extra type.");
        }
        if (wicket && (wicketType == null || wicketType.isBlank())) {
            throw new IllegalArgumentException("A wicket type is required for a wicket.");
        }
        if (!wicket && wicketType != null) {
            throw new IllegalArgumentException("Wicket type must be omitted when there is no wicket.");
        }
    }
}
