package com.github.brainage04.procedural_dungeon.util;

import org.jetbrains.annotations.NotNull;

public enum StringUtils {
    ;

    /** {@code nether_wastes} becomes {@code Nether Wastes}. */
    public static @NotNull String snakeCaseToHumanReadable(final @NotNull String input) {
        final StringBuilder output = new StringBuilder(input.length());
        boolean capitalizeNext = true;
        for (final char c : input.toCharArray()) {
            if (c == '_') {
                if (!output.isEmpty()) {
                    output.append(' ');
                }
                capitalizeNext = true;
            } else {
                output.append(capitalizeNext ? Character.toUpperCase(c) : c);
                capitalizeNext = false;
            }
        }
        return output.toString().stripTrailing();
    }
}
