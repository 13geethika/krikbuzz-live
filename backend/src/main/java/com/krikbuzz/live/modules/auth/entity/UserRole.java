package com.krikbuzz.live.modules.auth.entity;

import com.fasterxml.jackson.annotation.JsonValue;

public enum UserRole {
    FAN("fan"),
    ADMIN("admin");

    private final String wireValue;

    UserRole(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String value() {
        return wireValue;
    }

    public String authority() {
        return "ROLE_" + name();
    }
}
