package com.github.brainage04.procedural_dungeon.worldgen.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum PuzzleClue {
    ;

    public static final @NotNull String ANSWER_MARKER = "procedural_dungeon:puzzle_answer/";

    public static final @NotNull String CLUE_MARKER = "procedural_dungeon:puzzle_clue/";

    public static final @NotNull String DOMAIN_MARKER = "procedural_dungeon:puzzle_domain/";

    public enum EnumKind {
        SAME,
        DIFFER,
        ONE_OF3,
        ANCHOR
    }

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

    public static int @NotNull [] drawAnswers(
            final @NotNull Random random, final int lanes, final int minOnes) {
        if (minOnes > lanes || (lanes >= 2 && minOnes >= lanes)) {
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
