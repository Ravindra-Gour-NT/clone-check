package com.nucleusteq.isms.enums;

public enum ProjectStatus {
    ACTIVE,
    INACTIVE;

    public static ProjectStatus fromStoredValue(String status) {
        return ACTIVE.name().equalsIgnoreCase(status) ? ACTIVE : INACTIVE;
    }
}
