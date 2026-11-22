package com.mrleonardos.codecore.api;

import java.util.Locale;

public enum CorePhase {

    DECLARE,
    OFFER,
    RESOLVE,
    SERVER_START;

    public String title() {
        return name().toLowerCase(Locale.ROOT)
            .replace('_', ' ') + " phase";
    }

    public boolean after(CorePhase other) {
        return ordinal() > other.ordinal();
    }
}
