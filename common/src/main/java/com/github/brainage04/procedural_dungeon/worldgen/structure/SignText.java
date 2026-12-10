package com.github.brainage04.procedural_dungeon.worldgen.structure;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * How wide a sign line is in the client, so a clue is never cut off.
 *
 * <p>A sign draws every line with {@code Font.split(line, 90)} and shows only the first piece
 * (decompiled {@code AbstractSignRenderer} and {@code SignBlockEntity#getMaxTextLineWidth}), so a
 * line wider than {@link #MAX_LINE_WIDTH} pixels loses its end. The widths below are the advances
 * of the vanilla default font for the printable ASCII range, measured from {@code
 * textures/font/ascii.png} of the 26.3 client the way {@code BitmapProvider} does it (the rightmost
 * lit column of the glyph plus one pixel of spacing; the space is 4 from {@code
 * font/include/space.json}). Datagen wraps every sentence with this, and a GameTest measures every
 * sign of every puzzle template with it.
 */
public enum SignText {
    ;

    /** The widest line, in pixels, that a sign shows whole. */
    public static final int MAX_LINE_WIDTH = 90;

    private static final int FIRST_PRINTABLE_ASCII = 32;
    private static final int LAST_PRINTABLE_ASCII = 126;
    private static final int WIDE_GLYPH_ADVANCE = 7;
    private static final int DEFAULT_GLYPH_ADVANCE = 6;

    /** Characters of each advance, in pixels; every other printable character is 6 wide. */
    private static final @NotNull String[] NARROW = {
        "!',.:;i|", // 2
        "`l", // 3
        " \"()*I[]t{}", // 4
        "<>fk", // 5
    };

    private static final int @NotNull [] NARROW_WIDTH = {2, 3, 4, 5};

    /** The pixel width of {@code text} in the default font, or an error for a non-ASCII glyph. */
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

    /**
     * {@code sentence} broken at spaces into lines of at most {@code maxWidth} pixels, as many
     * words to a line as fit.
     */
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
