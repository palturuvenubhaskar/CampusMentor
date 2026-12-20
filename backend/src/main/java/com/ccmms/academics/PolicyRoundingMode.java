package com.ccmms.academics;

import java.math.RoundingMode;

public enum PolicyRoundingMode {
    HALF_UP(RoundingMode.HALF_UP),
    HALF_EVEN(RoundingMode.HALF_EVEN),
    DOWN(RoundingMode.DOWN),
    UP(RoundingMode.UP);

    private final RoundingMode javaRoundingMode;

    PolicyRoundingMode(RoundingMode javaRoundingMode) {
        this.javaRoundingMode = javaRoundingMode;
    }

    public RoundingMode toRoundingMode() {
        return javaRoundingMode;
    }
}
