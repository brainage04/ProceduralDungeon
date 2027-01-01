package com.github.brainage04.procedural_dungeon.api;

import org.jetbrains.annotations.NotNull;

public record BuildOptions(
        boolean callerDrivesBudget, double guardianHealthScale, boolean persistent) {
    public static final @NotNull BuildOptions DEFAULT = new BuildOptions(false, 1.0, true);

    public BuildOptions {
        if (!(guardianHealthScale > 0.0) || Double.isInfinite(guardianHealthScale)) {
            throw new IllegalArgumentException(
                    "guardianHealthScale must be positive and finite: " + guardianHealthScale);
        }
    }
}
