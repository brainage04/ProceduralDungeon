package com.github.brainage04.procedural_dungeon.worldgen.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A puzzle room's clue and answer, as machine-readable statements over its lanes.
 *
 * <p>A lane is one control of a puzzle room, numbered from the left of the room's puzzle wall. Its
 * answer is a small value: {@code 0} or {@code 1} for a lever, a shelf, a target or a gate, and the
 * same two values for an arrow frame (up or turned away). Every lane must satisfy its machine, so a
 * room's answer is the vector of its lanes' answers.
 *
 * <p>A {@link Clause} is one statement a player reads in the room. It states a relation between
 * lanes, never a lane's own answer, except an anchor, which pins one lane's answer: a room's clue
 * is a set of clauses that together leave exactly one answer. The room's answer is drawn at random
 * ({@link #drawAnswers}), so rooms differ, and the generator picks the clauses by checking the
 * whole lane domain ({@link #randomClues}), and the GameTest re-checks every shipped room's clue
 * the same way, so a room whose sign under-determines its answer cannot ship.
 *
 * <p>Rooms carry their clue and answer as data markers, metadata on structure blocks that the
 * placement processors drop: {@code
 * procedural_dungeon:puzzle_answer/<lane>/<kind>/<column>/<value>/ <steps>}, {@code
 * procedural_dungeon:puzzle_clue/<clause>} and {@code procedural_dungeon:puzzle_domain/<size>}.
 * Only datagen and tests read them.
 */
public enum PuzzleClue {
    ;

    /** Marker prefix of one lane's answer. */
    public static final @NotNull String ANSWER_MARKER = "procedural_dungeon:puzzle_answer/";

    /** Marker prefix of one clause of a room's clue. */
    public static final @NotNull String CLUE_MARKER = "procedural_dungeon:puzzle_clue/";

    /** Marker prefix of the number of distinct answers a lane takes (2, or 4 for arrows). */
    public static final @NotNull String DOMAIN_MARKER = "procedural_dungeon:puzzle_domain/";

    /** What a clause states about its lanes. */
    public enum EnumKind {
        /** Its two lanes have the same answer. */
        SAME,
        /** Its two lanes have different answers. */
        DIFFER,
        /** Exactly one of its three lanes has answer 1. */
        ONE_OF3,
        /** Its first lane's answer is {@link Clause#value()}. */
        ANCHOR
    }

    /**
     * One statement of a room's clue.
     *
     * @param kind what it states
     * @param a the first lane it names
     * @param b the second lane, or -1 when unused
     * @param c the third lane, or -1 when unused
     * @param value the pinned answer of an {@link EnumKind#ANCHOR}, or -1
     */
    public record Clause(@NotNull EnumKind kind, int a, int b, int c, int value) {
        private static final int MAX_LANES_PER_CLAUSE = 3;
        private static final int ENCODED_PART_COUNT = 5;
        private static final int PART_KIND = 0;
        private static final int PART_FIRST_LANE = 1;
        private static final int PART_SECOND_LANE = 2;
        private static final int PART_THIRD_LANE = 3;
        private static final int PART_VALUE = 4;

        public boolean holds(final int @NotNull [] answers) {
            return switch (this.kind) {
                case SAME -> answers[this.a] == answers[this.b];
                case DIFFER -> answers[this.a] != answers[this.b];
                case ONE_OF3 ->
                        (answers[this.a] == 1 ? 1 : 0)
                                        + (answers[this.b] == 1 ? 1 : 0)
                                        + (answers[this.c] == 1 ? 1 : 0)
                                == 1;
                case ANCHOR -> answers[this.a] == this.value;
            };
        }

        /** The lane indexes this clause names, in order. */
        public @NotNull List<Integer> lanes() {
            final List<Integer> lanes = new ArrayList<>(MAX_LANES_PER_CLAUSE);
            lanes.add(this.a);
            if (this.b >= 0) {
                lanes.add(this.b);
            }
            if (this.c >= 0) {
                lanes.add(this.c);
            }
            return lanes;
        }

        /** This clause as marker text, e.g. {@code same/0/2/-1/-1}. */
        public @NotNull String encode() {
            return this.kind.name().toLowerCase(Locale.ROOT)
                    + "/"
                    + this.a
                    + "/"
                    + this.b
                    + "/"
                    + this.c
                    + "/"
                    + this.value;
        }

        /** The clause {@code text} states, or empty when it is not a clause marker. */
        public static @NotNull Optional<Clause> decode(final @NotNull String text) {
            final String[] parts = text.split("/");
            if (parts.length != ENCODED_PART_COUNT) {
                return Optional.empty();
            }
            try {
                final EnumKind kind = EnumKind.valueOf(parts[PART_KIND].toUpperCase(Locale.ROOT));
                return Optional.of(
                        new Clause(
                                kind,
                                Integer.parseInt(parts[PART_FIRST_LANE]),
                                Integer.parseInt(parts[PART_SECOND_LANE]),
                                Integer.parseInt(parts[PART_THIRD_LANE]),
                                Integer.parseInt(parts[PART_VALUE])));
            } catch (IllegalArgumentException notAClause) {
                return Optional.empty();
            }
        }

        static @NotNull Clause same(final int a, final int b) {
            return new Clause(EnumKind.SAME, a, b, -1, -1);
        }

        static @NotNull Clause differ(final int a, final int b) {
            return new Clause(EnumKind.DIFFER, a, b, -1, -1);
        }

        static @NotNull Clause oneOf3(final int a, final int b, final int c) {
            return new Clause(EnumKind.ONE_OF3, a, b, c, -1);
        }

        static @NotNull Clause anchor(final int a, final int value) {
            return new Clause(EnumKind.ANCHOR, a, -1, -1, value);
        }
    }

    /** Every answer of {@code lanes} lanes over {@code domain} values that satisfies the clue. */
    public static @NotNull List<int[]> solutions(
            final @NotNull List<Clause> clue, final int lanes, final int domain) {
        final List<int[]> solutions = new ArrayList<>();
        final int[] answer = new int[lanes];
        collect(clue, answer, 0, domain, solutions);
        return solutions;
    }

    private static void collect(
            final @NotNull List<Clause> clue,
            final int @NotNull [] answer,
            final int index,
            final int domain,
            final @NotNull List<int[]> solutions) {
        if (index == answer.length) {
            for (final Clause clause : clue) {
                if (!clause.holds(answer)) {
                    return;
                }
            }
            solutions.add(answer.clone());
            return;
        }
        for (int value = 0; value < domain; value++) {
            answer[index] = value;
            collect(clue, answer, index + 1, domain, solutions);
        }
    }

    /**
     * A random answer for {@code lanes} controls with at least {@code minOnes} of them at answer 1.
     * A room with two or more controls never gets "every control on" or "every control off": those
     * are the answers a player reaches without reading a sign.
     */
    public static int @NotNull [] drawAnswers(
            final @NotNull Random random, final int lanes, final int minOnes) {
        if (minOnes > lanes || (lanes >= 2 && minOnes >= lanes)) {
            // Asking for every lane on leaves only "every control on", which is never drawn: the
            // loop below would never end.
            throw new IllegalArgumentException(
                    minOnes + " ones leave no answer to draw for " + lanes + " lanes");
        }
        while (true) {
            final int[] answers = new int[lanes];
            int ones = 0;
            for (int lane = 0; lane < lanes; lane++) {
                answers[lane] = random.nextBoolean() ? 1 : 0;
                ones += answers[lane];
            }
            if (ones < minOnes || (lanes >= 2 && (ones == 0 || ones == lanes))) {
                continue;
            }
            return answers;
        }
    }

    /**
     * A clause set that leaves {@code answers} as the only answer of its domain. Relations are
     * chosen first, at random among those that narrow the answer set and hold for {@code answers},
     * so a room states what its controls do relative to one another and its clue differs from room
     * to room; anchors are added only when no relation can narrow the answer further. Every clause
     * holds for {@code answers}, so the one answer the set leaves is the room's own.
     */
    public static @NotNull List<Clause> randomClues(
            final @NotNull Random random, final int @NotNull [] answers, final int domain) {
        final List<Clause> relations = new ArrayList<>();
        for (int a = 0; a < answers.length; a++) {
            for (int b = a + 1; b < answers.length; b++) {
                relations.add(Clause.same(a, b));
                if (domain == 2) {
                    relations.add(Clause.differ(a, b));
                }
            }
        }
        if (domain == 2) {
            for (int a = 0; a < answers.length; a++) {
                for (int b = a + 1; b < answers.length; b++) {
                    for (int c = b + 1; c < answers.length; c++) {
                        relations.add(Clause.oneOf3(a, b, c));
                    }
                }
            }
        }
        final List<Clause> anchors = new ArrayList<>();
        for (int lane = 0; lane < answers.length; lane++) {
            for (int value = 0; value < domain; value++) {
                anchors.add(Clause.anchor(lane, value));
            }
        }
        final List<Clause> chosen = new ArrayList<>();
        while (solutions(chosen, answers.length, domain).size() > 1) {
            Clause next = narrowing(random, relations, chosen, answers, domain);
            if (next == null) {
                next = narrowing(random, anchors, chosen, answers, domain);
            }
            if (next == null) {
                throw new IllegalStateException("No clause set pins answer " + List.of(answers));
            }
            chosen.add(next);
        }
        return chosen;
    }

    /**
     * A random candidate that narrows the clue's answer set while still holding for the room's own
     * answer, or {@code null} when no candidate narrows it.
     */
    private static @Nullable Clause narrowing(
            final @NotNull Random random,
            final @NotNull List<Clause> candidates,
            final @NotNull List<Clause> chosen,
            final int @NotNull [] answers,
            final int domain) {
        final int current = solutions(chosen, answers.length, domain).size();
        final List<Clause> narrowing = new ArrayList<>();
        for (final Clause candidate : candidates) {
            if (chosen.contains(candidate) || !candidate.holds(answers)) {
                continue;
            }
            final List<Clause> trial = new ArrayList<>(chosen);
            trial.add(candidate);
            final int size = solutions(trial, answers.length, domain).size();
            if (size > 0 && size < current) {
                narrowing.add(candidate);
            }
        }
        return narrowing.isEmpty() ? null : narrowing.get(random.nextInt(narrowing.size()));
    }
}
