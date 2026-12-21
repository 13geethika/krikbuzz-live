package com.krikbuzz.live.entity;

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
