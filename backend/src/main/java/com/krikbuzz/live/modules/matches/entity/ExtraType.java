package com.krikbuzz.live.modules.matches.entity;

public enum ExtraType {
    NONE,
    WIDE,
    NO_BALL,
    BYE,
    LEG_BYE;

    public boolean isLegalDelivery() {
        return this != WIDE && this != NO_BALL;
    }
}
