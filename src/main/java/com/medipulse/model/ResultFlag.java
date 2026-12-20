package com.medipulse.model;

public enum ResultFlag {
    NORMAL(0),
    LOW(1),
    HIGH(2),
    CRITICAL(3);

    private final int severity;

    ResultFlag(int severity) {
        this.severity = severity;
    }

    public int severity() {
        return severity;
    }

    public static ResultFlag maxSeverity(ResultFlag a, ResultFlag b) {
        return a.severity >= b.severity ? a : b;
    }
}
