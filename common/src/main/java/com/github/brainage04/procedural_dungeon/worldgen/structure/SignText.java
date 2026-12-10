package com.github.brainage04.procedural_dungeon.worldgen.structure;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

public enum SignText {
    ;

    public static final int MAX_LINE_WIDTH = 90;

    private static final int FIRST_PRINTABLE_ASCII = 32;
    private static final int LAST_PRINTABLE_ASCII = 126;
    private static final int WIDE_GLYPH_ADVANCE = 7;
    private static final int DEFAULT_GLYPH_ADVANCE = 6;

    private static final @NotNull String[] NARROW = {
        "!',.:;i|", "`l", " \"()*I[]t{}", "<>fk",
    };

    private static final int @NotNull [] NARROW_WIDTH = {2, 3, 4, 5};

    public static int width(final @NotNull String text) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            width += advance(text.charAt(i));
        }
        return width;
    }

    private static int advance(final char c) {
        if (c < FIRST_PRINTABLE_ASCII || c > LAST_PRINTABLE_ASCII) {
            throw new IllegalArgumentException("No measured sign width for character " + (int) c);
        }
        if (c == '@' || c == '~') {
            return WIDE_GLYPH_ADVANCE;
        }
        for (int i = 0; i < NARROW.length; i++) {
            if (NARROW[i].indexOf(c) >= 0) {
                return NARROW_WIDTH[i];
            }
        }
        return DEFAULT_GLYPH_ADVANCE;
    }

    public static @NotNull List<String> wrap(final @NotNull String sentence, final int maxWidth) {
        final List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (final String word : sentence.split(" ")) {
            if (width(word) > maxWidth) {
                throw new IllegalArgumentException(
                        "The word \"" + word + "\" is wider than a sign line");
            }
            final String joined = line.isEmpty() ? word : line + " " + word;
            if (width(joined) <= maxWidth) {
                line = new StringBuilder(joined);
            } else {
                lines.add(line.toString());
                line = new StringBuilder(word);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }
}
