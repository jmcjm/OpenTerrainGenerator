package io.github.jmcjm.bte.constants.settings;

import io.github.jmcjm.bte.util.logging.LogLevel;

public enum LogLevels {
    Off(LogLevel.ERROR),
    Quiet(LogLevel.WARN),
    Standard(LogLevel.INFO);

    private final LogLevel marker;

    LogLevels(LogLevel marker) {
        this.marker = marker;
    }

    public LogLevel getLevel() {
        return this.marker;
    }
}
