package com.github.brainage04.procedural_dungeon.datagen.structure;

import static com.github.brainage04.procedural_dungeon.datagen.structure.StructureBuilder.properties;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms.EnumPuzzle;
import com.github.brainage04.procedural_dungeon.worldgen.structure.PuzzleClue;
import com.github.brainage04.procedural_dungeon.worldgen.structure.PuzzleClue.Clause;
import com.github.brainage04.procedural_dungeon.worldgen.structure.SignText;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.redstone.Redstone;
import org.jetbrains.annotations.NotNull;

enum PuzzleRoomTiers {
    ;

    private static final @NotNull String WALL = "minecraft:cobblestone";
    private static final @NotNull String AIR = "minecraft:cave_air";
    private static final @NotNull String FACE = "minecraft:reinforced_deepslate";
    private static final @NotNull String FILLER = "minecraft:glass";
    private static final @NotNull String SUPPORT = "minecraft:smooth_stone";
    private static final @NotNull String DUST = "minecraft:redstone_wire";

    static final int Y_SIZE = 9;
    static final int Z_SIZE = 17;

    private static final int TIER_3 = 3;
    private static final int TIER_2_WIDTH = 11;
    private static final int TIER_3_WIDTH = 13;
    private static final int WIDE_TIER_WIDTH = 15;
    private static final long SEED_PUZZLE_STRIDE = 1000L;

    private static final int MARKER_Y = 6;
    private static final int DOMAIN_MARKER_Z = Z_SIZE - 3;
    private static final int CLUE_MARKER_Z = Z_SIZE - 4;
    private static final int ANSWER_MARKER_Z = Z_SIZE - 5;

    private static final int MAX_CLUE_DRAW_ATTEMPTS = 500;
    private static final int LAST_LANE_WALL_MARGIN = 3;
    private static final int NARROW_EXACT_LANE_COUNT = 3;
    private static final int WIDE_EXACT_LANE_COUNT = 4;
    private static final int WIDE_LANE_STRIDE = 3;
    private static final int UPWARD_ARROW_ROTATION = 7;
    private static final int FRAME_SIGNAL_THRESHOLD = 7;
    private static final int SHELF_SIGNAL_THRESHOLD = 5;
    private static final int SUPPLY_BARREL_Z = 8;
    private static final int MAX_TARGET_LANES = 6;
    private static final int TARGETS_EXTRA_WINCH_COLUMN = 3;
    private static final int SLUICE_WINCH_START_COLUMN = 6;
    private static final int CRAFTER_COLUMN = 5;
    private static final int CRAFTER_CRAFT_STEPS = 10;
    private static final int DISC_FRAGMENT_RECIPE_COUNT = 9;
    private static final int CRAFTER_BARREL_X = 3;
    private static final int CRAFTER_BARREL_Z = 9;

    private static final int PIT_MIN_Z = 3;
    private static final int PIT_MAX_Z = 9;
    private static final int PIT_SPAN = PIT_MAX_Z - PIT_MIN_Z;
    private static final int PARKOUR_LEFT_COLUMN = 4;

    private static final int SCULK_MAX_Z = 9;
    private static final int SENSOR_MIN_Z = 3;
    private static final int SENSOR_MAX_Z = 7;

    private static final int SUBMIT_Z = 9;
    private static final int KEYED_CLUE_MIN_TIER = 4;
    private static final int SIGN_LINES = net.minecraft.world.level.block.entity.SignText.LINES;
    private static final int CLUE_BACK_SIGN_OFFSET = 3;
    private static final int CLUE_SIGN_LOW_Y = 5;
    private static final int CLUE_SIGN_HIGH_Y = 6;
    private static final int CLUE_SIDE_NEAR_Z = 4;
    private static final int CLUE_SIDE_FAR_Z = 7;
    private static final String @NotNull [] CLUE_SIGN_FACINGS = {
        "north", "north", "north", "east", "west", "east", "west", "east", "west", "east", "west"
    };

    private static final int CONTROL_Y = 3;
    private static final int UPPER_CONTROL_Y = 4;
    private static final int DOORWAY_TOP_Y = 4;
    private static final int INTERIOR_MAX_Y = 7;
    private static final int LANTERN_Z = 5;
    private static final int ROOM_BACK_Z = 10;
    private static final int MECHANISM_FRONT_Z = 11;
    private static final int MECHANISM_STAGE_1_Z = 12;
    private static final int MECHANISM_STAGE_2_Z = 13;
    private static final int LANE_OUTPUT_Z = 14;
    private static final int AND_GATE_BUS_Z = 15;

    private static final int NOTE_BLOCK_BASE_PITCH = 6;
    private static final int NOTE_BLOCK_PITCH_COUNT = 6;
    private static final int LAST_BOOKSHELF_SLOT =
            ChiseledBookShelfBlockEntity.MAX_BOOKS_IN_STORAGE - 1;
    private static final int BOOK_BARREL_SLOTS = 6;
    private static final int BOOK_BARREL_STACK_SIZE = 4;
    private static final int ARROW_BARREL_SLOTS = 9;
    private static final int ARROW_BARREL_STACK_SIZE = 8;

    private static final int SLUICE_CHANNEL_MAX_X = 3;
    private static final int SLUICE_UPPER_AIR_START_Z = 3;
    private static final int SLUICE_UPPER_END_Z = 5;
    private static final int SLUICE_LOWER_START_Z = 6;
    private static final int SLUICE_UPPER_GATE_Z = 4;
    private static final int SLUICE_LOWER_GATE_Z = 9;
    private static final int SLUICE_DRAIN_Z = 7;
    private static final int SLUICE_DRAIN_GATE_X = 4;

    private static final int BARREL_CONTAINER_SIZE = 27;

    static int width(final int tier) {
        return switch (tier) {
            case 2 -> TIER_2_WIDTH;
            case TIER_3 -> TIER_3_WIDTH;
            default -> WIDE_TIER_WIDTH;
        };
    }

    static int ladder(final int tier) {
        return tier + 2;
    }

    record Lane(
            int column, @NotNull String kind, int value, int steps, boolean decoy, boolean clued) {}

    record Plan(@NotNull List<Lane> lanes, int domain, @NotNull List<Clause> clue) {
        int steps() {
            int total = 0;
            for (final Lane lane : this.lanes) {
                total += lane.decoy() ? 0 : lane.steps();
            }
            return total;
        }

        int @NotNull [] cluedAnswers() {
            final List<Integer> answers = new ArrayList<>();
            for (final Lane lane : this.lanes) {
                if (lane.clued()) {
                    answers.add(lane.value());
                }
            }
            final int[] values = new int[answers.size()];
            for (int i = 0; i < values.length; i++) {
                values[i] = answers.get(i);
            }
            return values;
        }

        int cluedLanes() {
            return this.cluedAnswers().length;
        }
    }

    static @NotNull CompoundTag build(final @NotNull EnumPuzzle puzzle, final int tier) {
        final Room room =
                new Room(
                        width(tier),
                        tier,
                        new Random(SEED_PUZZLE_STRIDE * puzzle.ordinal() + tier));
        return switch (puzzle) {
            case FRAMES -> room.frames();
            case BOOKSHELVES -> room.bookshelves();
            case TARGETS -> room.targets();
            case CHORD -> room.chord();
            case SLUICE -> room.sluice();
            case CRAFTER -> room.crafter();
            case PARKOUR -> room.parkour();
            case STEALTH -> room.stealth();
        };
    }

    static void markers(final @NotNull StructureBuilder builder, final @NotNull Plan plan) {
        builder.dataMarker(1, MARKER_Y, DOMAIN_MARKER_Z, PuzzleClue.DOMAIN_MARKER + plan.domain());
        for (int i = 0; i < plan.lanes().size(); i++) {
            final Lane lane = plan.lanes().get(i);
            builder.dataMarker(
                    1 + i,
                    MARKER_Y,
                    ANSWER_MARKER_Z,
                    PuzzleClue.ANSWER_MARKER
                            + i
                            + "/"
                            + lane.kind()
                            + "/"
                            + lane.column()
                            + "/"
                            + lane.value()
                            + "/"
                            + (lane.decoy() ? 0 : lane.steps())
                            + "/"
                            + (lane.clued() ? 1 : 0));
        }
        for (int i = 0; i < plan.clue().size(); i++) {
            builder.dataMarker(
                    1 + i,
                    MARKER_Y,
                    CLUE_MARKER_Z,
                    PuzzleClue.CLUE_MARKER + plan.clue().get(i).encode());
        }
    }

    enum EnumWords {
        ARROWS("Arrow", "point at the sun", "point away", "aimed at the sun", "aimed away"),
        SHELVES(
                "Shelf",
                "end on the last book",
                "end on another book",
                "ending on the last book",
                "ending elsewhere"),
        TARGETS("Target", "be lit", "stay dark", "lit", "dark"),
        BELLS("Bell", "ring", "stay silent", "ringing", "silent"),
        WINCHES("Lever", "be up", "be down", "lever up", "lever down"),
        NONE("Stone", "", "", "", "");

        private final @NotNull String label;
        private final @NotNull String yes;
        private final @NotNull String no;
        private final @NotNull String sun;
        private final @NotNull String moon;

        EnumWords(
                final @NotNull String label,
                final @NotNull String yes,
                final @NotNull String no,
                final @NotNull String sun,
                final @NotNull String moon) {
            this.label = label;
            this.yes = yes;
            this.no = no;
            this.sun = sun;
            this.moon = moon;
        }
    }

    private static final class Room {
        private final @NotNull StructureBuilder builder;
        private final int width;
        private final int tier;
        private final int center;
        private final @NotNull Random random;

        private @NotNull List<Clause> clue = List.of();

        Room(final int width, final int tier, final @NotNull Random random) {
            this.builder = new StructureBuilder(width, Y_SIZE, Z_SIZE);
            this.width = width;
            this.tier = tier;
            this.center = width / 2;
            this.random = random;
        }

        private int @NotNull [] draw(final int lanes, final int ones) {
            for (int attempt = 0; attempt < MAX_CLUE_DRAW_ATTEMPTS; attempt++) {
                final int[] answers = PuzzleClue.drawAnswers(this.random, lanes, ones);
                final List<Clause> drawn = PuzzleClue.randomClues(this.random, answers, 2);
                if (drawn.size() <= lanes + 1) {
                    this.clue = drawn;
                    return answers;
                }
            }
            throw new IllegalStateException("No short clue found for " + lanes + " lanes");
        }

        private int extra(final int lanes) {
            return ladder(this.tier) - lanes;
        }

        private static int @NotNull [] costs(final int @NotNull [] answers, final int extra) {
            final int[] costs = new int[answers.length];
            Arrays.fill(costs, 1);
            int remainingExtra = extra;
            for (int i = 0; i < answers.length && remainingExtra > 0; i++) {
                if (answers[i] == 1) {
                    costs[i] = 2;
                    remainingExtra--;
                }
            }
            if (remainingExtra > 0) {
                throw new IllegalStateException("Too few answer-1 controls for the ladder");
            }
            return costs;
        }

        private int output() {
            return this.width - 2;
        }

        private int lastLane() {
            return this.width - LAST_LANE_WALL_MARGIN;
        }

        @NotNull
        CompoundTag frames() {
            this.shell();
            final int count = this.tier <= TIER_3 ? NARROW_EXACT_LANE_COUNT : WIDE_EXACT_LANE_COUNT;
            final int[] answers = this.draw(count, this.extra(count));
            final int[] costs = costs(answers, this.extra(count));
            final List<Lane> lanes = new ArrayList<>();
            for (int i = 0; i < costs.length; i++) {
                final int column = 2 + WIDE_LANE_STRIDE * i;
                final int answer = answers[i];
                final int start =
                        answer == 1
                                ? Math.floorMod(
                                        UPWARD_ARROW_ROTATION - costs[i], ItemFrame.NUM_ROTATIONS)
                                : UPWARD_ARROW_ROTATION;
                this.builder.dataMarker(
                        column, CONTROL_Y, ROOM_BACK_Z, DungeonPuzzleRooms.FRAME_MARKER + start);
                this.exactSignalLane(column, FRAME_SIGNAL_THRESHOLD);
                this.laneEnd(column, answer == 1);
                lanes.add(new Lane(column, "frame", answer, costs[i], false, true));
            }
            this.andGate();
            return this.finish(lanes, EnumWords.ARROWS);
        }

        @NotNull
        CompoundTag bookshelves() {
            this.shell();
            final int count = this.tier <= TIER_3 ? NARROW_EXACT_LANE_COUNT : WIDE_EXACT_LANE_COUNT;
            final int[] answers = this.draw(count, this.extra(count));
            final int[] costs = costs(answers, this.extra(count));
            final List<Lane> lanes = new ArrayList<>();
            for (int i = 0; i < answers.length; i++) {
                final int column = 2 + WIDE_LANE_STRIDE * i;
                final boolean answer = answers[i] == 1;
                final boolean move = costs[i] == 2;
                this.shelf(column, answer, move);
                this.exactSignalLane(column, SHELF_SIGNAL_THRESHOLD);
                this.laneEnd(column, answer);
                lanes.add(new Lane(column, "shelf", answers[i], move ? 2 : 1, false, true));
            }
            this.andGate();
            this.bookBarrel(2, SUPPLY_BARREL_Z);
            return this.finish(lanes, EnumWords.SHELVES);
        }

        @NotNull
        CompoundTag targets() {
            this.shell();
            final List<Lane> lanes = new ArrayList<>();
            final int count =
                    this.tier == DungeonPuzzleRooms.TIERS
                            ? MAX_TARGET_LANES
                            : Math.min(ladder(this.tier), this.lastLane() / 2);
            final int[] answers = this.draw(ladder(this.tier), 0);
            for (int i = 0; i < count; i++) {
                final int column = 2 + 2 * i;
                this.targetLane(column, answers[i] == 1);
                lanes.add(new Lane(column, "target", answers[i], 1, false, true));
            }
            if (count < ladder(this.tier)) {
                this.winchLane(TARGETS_EXTRA_WINCH_COLUMN, answers[count] == 0);
                lanes.add(
                        new Lane(
                                TARGETS_EXTRA_WINCH_COLUMN,
                                "winch",
                                answers[count],
                                1,
                                false,
                                true));
            }
            this.andGate();
            this.arrowBarrel(2, SUPPLY_BARREL_Z);
            return this.finish(lanes, EnumWords.TARGETS);
        }

        @NotNull
        CompoundTag chord() {
            this.shell();
            final List<Lane> lanes = new ArrayList<>();
            final int[] answers = this.draw(ladder(this.tier), 0);
            for (int i = 0; i < answers.length; i++) {
                final int column = 2 + i;
                this.winchLane(column, answers[i] == 1);
                lanes.add(new Lane(column, "lever", answers[i], 1, false, true));
            }
            this.andGate();
            return this.finish(lanes, EnumWords.BELLS);
        }

        @NotNull
        CompoundTag sluice() {
            this.shell();
            this.sluiceChannel();
            final List<Lane> lanes = new ArrayList<>();
            lanes.add(new Lane(2, "water", 1, 2, false, false));
            final int[] answers = this.draw(this.tier - 1, 0);
            for (int i = 0; i < answers.length; i++) {
                final int column = SLUICE_WINCH_START_COLUMN + i;
                this.winchLane(column, answers[i] == 0);
                lanes.add(new Lane(column, "winch", answers[i], 1, false, true));
            }
            this.andGate();
            return this.finish(lanes, EnumWords.WINCHES);
        }

        @NotNull
        CompoundTag crafter() {
            this.shell();
            this.crafterLane();
            final List<Lane> lanes = new ArrayList<>();
            lanes.add(new Lane(CRAFTER_COLUMN, "craft", 1, CRAFTER_CRAFT_STEPS, false, false));
            final int[] answers = this.draw(this.tier - 1, 0);
            for (int i = 0; i < answers.length; i++) {
                final int column = i < 2 ? 2 + i : CRAFTER_COLUMN + i;
                this.winchLane(column, answers[i] == 0);
                lanes.add(new Lane(column, "winch", answers[i], 1, false, true));
            }
            this.andGate();
            return this.finish(lanes, EnumWords.WINCHES);
        }

        @NotNull
        CompoundTag parkour() {
            this.shell();
            this.builder.fill(1, 1, PIT_MIN_Z, this.width - 2, 1, PIT_MAX_Z, "minecraft:lava");
            final int jumps = ladder(this.tier);
            for (int i = 0; i < jumps; i++) {
                final int column = PARKOUR_LEFT_COLUMN + (i % 2 == 0 ? 2 : 0);
                final int depth = PIT_MIN_Z + (i * PIT_SPAN) / (jumps - 1);
                this.builder.block(
                        column, 1, depth, i == jumps - 1 ? "minecraft:slime_block" : SUPPORT);
            }
            this.sign(this.center, CLUE_SIGN_LOW_Y, ROOM_BACK_Z, "north", "Mind the gap.");
            return this.builder.build();
        }

        @NotNull
        CompoundTag stealth() {
            this.shell();
            this.builder.fill(1, 1, 2, this.width - 2, 1, SCULK_MAX_Z, "minecraft:sculk");
            for (int x = 2; x <= this.lastLane(); x += 2) {
                for (int z = SENSOR_MIN_Z; z <= SENSOR_MAX_Z; z += 2) {
                    this.builder.block(
                            x,
                            1,
                            z,
                            "minecraft:sculk_sensor",
                            properties(
                                    "sculk_sensor_phase",
                                    "inactive",
                                    "power",
                                    "0",
                                    "waterlogged",
                                    "false"));
                }
            }
            this.builder.block(
                    1,
                    1,
                    SCULK_MAX_Z,
                    "minecraft:sculk_shrieker",
                    properties("can_summon", "true", "shrieking", "false", "waterlogged", "false"));
            this.builder.block(
                    this.lastLane(),
                    1,
                    SCULK_MAX_Z,
                    "minecraft:sculk_shrieker",
                    properties("can_summon", "true", "shrieking", "false", "waterlogged", "false"));
            return this.builder.build();
        }

        private @NotNull CompoundTag finish(
                final @NotNull List<Lane> lanes, final @NotNull EnumWords words) {
            final List<Integer> clued = new ArrayList<>();
            for (final Lane lane : lanes) {
                if (lane.clued()) {
                    clued.add(lane.value());
                }
            }
            final int[] answers = new int[clued.size()];
            for (int i = 0; i < answers.length; i++) {
                answers[i] = clued.get(i);
            }
            final List<int[]> solutions = PuzzleClue.solutions(this.clue, answers.length, 2);
            if (solutions.size() != 1 || !Arrays.equals(solutions.getFirst(), answers)) {
                throw new IllegalStateException(
                        "The drawn clue does not pin the answer " + Arrays.toString(answers));
            }
            final Plan plan = new Plan(List.copyOf(lanes), 2, this.clue);
            this.writeClue(lanes, this.clue, words);
            markers(this.builder, plan);
            this.submitControl();
            return this.builder.build();
        }

        private void submitControl() {
            this.builder.block(0, CONTROL_Y, SUBMIT_Z, FACE);
            this.builder.block(0, UPPER_CONTROL_Y, SUBMIT_Z, FACE);
            this.builder.block(
                    1,
                    CONTROL_Y,
                    SUBMIT_Z,
                    "minecraft:polished_blackstone_button",
                    properties("face", "wall", "facing", "east", "powered", "false"));
            this.sign(
                    1,
                    UPPER_CONTROL_Y,
                    SUBMIT_Z,
                    "east",
                    "Press to submit",
                    "your answer.",
                    "A wrong answer",
                    "wakes the room.");
        }

        private void writeClue(
                final @NotNull List<Lane> lanes,
                final @NotNull List<Clause> clue,
                final @NotNull EnumWords words) {
            final boolean keyed = this.tier >= KEYED_CLUE_MIN_TIER;
            final int[] numbers = numbers(lanes);
            int index = 0;
            for (final Lane lane : lanes) {
                if (lane.clued()) {
                    final String number = Integer.toString(numbers[index++]);
                    this.sign(
                            lane.column(),
                            UPPER_CONTROL_Y,
                            ROOM_BACK_Z,
                            "north",
                            laneWords(words, lane).label,
                            number);
                }
            }
            final List<List<String>> groups = new ArrayList<>();
            if (keyed) {
                groups.add(key(words, lanes));
            }
            List<String> current = new ArrayList<>();
            for (final Clause clause : clue) {
                final List<String> clauseLines =
                        SignText.wrap(
                                sentence(clause, numbers, words, keyed), SignText.MAX_LINE_WIDTH);
                if (clauseLines.size() > SIGN_LINES) {
                    throw new IllegalStateException("A clause needs more than a sign: " + clause);
                }
                if (!current.isEmpty() && current.size() + clauseLines.size() > SIGN_LINES) {
                    groups.add(current);
                    current = new ArrayList<>();
                }
                current.addAll(clauseLines);
            }
            if (!current.isEmpty()) {
                groups.add(current);
            }
            final int[][] spots = {
                {this.center, CLUE_SIGN_LOW_Y, ROOM_BACK_Z},
                {this.center - CLUE_BACK_SIGN_OFFSET, CLUE_SIGN_LOW_Y, ROOM_BACK_Z},
                {this.center + CLUE_BACK_SIGN_OFFSET, CLUE_SIGN_LOW_Y, ROOM_BACK_Z},
                {1, CLUE_SIGN_LOW_Y, CLUE_SIDE_NEAR_Z},
                {this.output(), CLUE_SIGN_LOW_Y, CLUE_SIDE_NEAR_Z},
                {1, CLUE_SIGN_LOW_Y, CLUE_SIDE_FAR_Z},
                {this.output(), CLUE_SIGN_LOW_Y, CLUE_SIDE_FAR_Z},
                {1, CLUE_SIGN_HIGH_Y, CLUE_SIDE_NEAR_Z},
                {this.output(), CLUE_SIGN_HIGH_Y, CLUE_SIDE_NEAR_Z},
                {1, CLUE_SIGN_HIGH_Y, CLUE_SIDE_FAR_Z},
                {this.output(), CLUE_SIGN_HIGH_Y, CLUE_SIDE_FAR_Z}
            };
            if (groups.size() > spots.length) {
                throw new IllegalStateException(
                        "The clue needs " + groups.size() + " signs, the room has " + spots.length);
            }
            for (int spot = 0; spot < groups.size(); spot++) {
                this.sign(
                        spots[spot][0],
                        spots[spot][1],
                        spots[spot][2],
                        CLUE_SIGN_FACINGS[spot],
                        lines(groups.get(spot)));
            }
        }

        private static int @NotNull [] numbers(final @NotNull List<Lane> lanes) {
            final List<Integer> columns = new ArrayList<>();
            for (final Lane lane : lanes) {
                if (lane.clued()) {
                    columns.add(lane.column());
                }
            }
            final int[] numbers = new int[columns.size()];
            for (int i = 0; i < numbers.length; i++) {
                int left = 0;
                for (final int column : columns) {
                    if (column > columns.get(i)) {
                        left++;
                    }
                }
                numbers[i] = left + 1;
            }
            return numbers;
        }

        private static @NotNull EnumWords laneWords(
                final @NotNull EnumWords room, final @NotNull Lane lane) {
            return room == EnumWords.TARGETS && lane.kind().equals("winch")
                    ? EnumWords.WINCHES
                    : room;
        }

        private static @NotNull List<String> key(
                final @NotNull EnumWords words, final @NotNull List<Lane> lanes) {
            String sun = words.sun;
            String moon = words.moon;
            for (final Lane lane : lanes) {
                final EnumWords other = laneWords(words, lane);
                if (lane.clued() && other != words) {
                    sun += " or " + other.sun;
                    moon += " or " + other.moon;
                    break;
                }
            }
            final List<String> lines = new ArrayList<>();
            lines.addAll(SignText.wrap("Sun: " + sun + ".", SignText.MAX_LINE_WIDTH));
            lines.addAll(SignText.wrap("Moon: " + moon + ".", SignText.MAX_LINE_WIDTH));
            return lines;
        }

        private static String @NotNull [] lines(final @NotNull List<String> group) {
            if (group.size() > SIGN_LINES) {
                throw new IllegalStateException("More than four lines on a sign: " + group);
            }
            final String[] result = new String[SIGN_LINES];
            for (int i = 0; i < SIGN_LINES; i++) {
                result[i] = i < group.size() ? group.get(i) : "";
            }
            return result;
        }

        private static @NotNull String sentence(
                final @NotNull Clause clause,
                final int @NotNull [] numbers,
                final @NotNull EnumWords words,
                final boolean keyed) {
            final int a = numbers[clause.a()];
            return switch (clause.kind()) {
                case SAME -> "Controls " + pair(a, numbers[clause.b()]) + " match.";
                case DIFFER -> "Controls " + pair(a, numbers[clause.b()]) + " differ.";
                case ONE_OF3 -> {
                    final int[] three = {a, numbers[clause.b()], numbers[clause.c()]};
                    Arrays.sort(three);
                    yield "Exactly one of controls "
                            + three[0]
                            + ", "
                            + three[1]
                            + " and "
                            + three[2]
                            + (keyed ? " wears the sun." : " must " + words.yes + ".");
                }
                case ANCHOR ->
                        keyed
                                ? "Control "
                                        + a
                                        + " wears the "
                                        + (clause.value() == 1 ? "sun." : "moon.")
                                : "Control "
                                        + a
                                        + " must "
                                        + (clause.value() == 1 ? words.yes : words.no)
                                        + ".";
            };
        }

        private static @NotNull String pair(final int a, final int b) {
            return Math.min(a, b) + " and " + Math.max(a, b);
        }

        private void sign(
                final int x,
                final int y,
                final int z,
                final @NotNull String facing,
                final @NotNull String... text) {
            for (final String line : text) {
                if (SignText.width(line) > SignText.MAX_LINE_WIDTH) {
                    throw new IllegalStateException(
                            "A sign line is cut off in the client: " + line);
                }
            }
            final ListTag messages = new ListTag();
            for (int i = 0; i < SIGN_LINES; i++) {
                messages.add(StringTag.valueOf(i < text.length ? text[i] : ""));
            }
            final CompoundTag front = new CompoundTag();
            front.put("messages", messages);
            front.putString("color", "black");
            front.putBoolean("has_glowing_text", false);
            final CompoundTag back = front.copy();
            final ListTag blank = new ListTag();
            for (int i = 0; i < SIGN_LINES; i++) {
                blank.add(StringTag.valueOf(""));
            }
            back.put("messages", blank);
            final CompoundTag nbt = new CompoundTag();
            nbt.put("front_text", front);
            nbt.put("back_text", back);
            nbt.putBoolean("is_waxed", true);
            nbt.putString("id", "minecraft:sign");
            this.builder.blockEntity(
                    x,
                    y,
                    z,
                    "minecraft:oak_wall_sign",
                    properties("facing", facing, "waterlogged", "false"),
                    nbt);
        }

        private void shell() {
            this.builder.fill(0, 0, 0, this.width - 1, Y_SIZE - 1, ROOM_BACK_Z, WALL);
            this.builder.fill(1, 2, 1, this.width - 2, INTERIOR_MAX_Y, ROOM_BACK_Z, AIR);
            this.builder.fill(this.center - 1, 2, 0, this.center + 1, DOORWAY_TOP_Y, 0, AIR);
            this.builder.jigsaw(
                    this.center,
                    1,
                    0,
                    "north_up",
                    "minecraft:room",
                    "minecraft:empty",
                    "minecraft:empty",
                    WALL,
                    "rollable");

            this.builder.fill(
                    0, 0, MECHANISM_FRONT_Z, this.width - 1, Y_SIZE - 1, Z_SIZE - 1, FACE);
            this.builder.fill(
                    1,
                    1,
                    MECHANISM_STAGE_1_Z,
                    this.width - 2,
                    INTERIOR_MAX_Y,
                    AND_GATE_BUS_Z,
                    FILLER);

            final CompoundTag chest = new CompoundTag();
            chest.putString("LootTable", "procedural_dungeon:" + DungeonPuzzleRooms.LOOT_TABLE);
            chest.put("components", new CompoundTag());
            chest.putString("id", "minecraft:chest");
            this.builder.blockEntity(
                    this.output(),
                    2,
                    ROOM_BACK_Z,
                    "minecraft:chest",
                    properties("facing", "north", "type", "single", "waterlogged", "false"),
                    chest);

            this.builder.block(
                    this.center - 2,
                    INTERIOR_MAX_Y,
                    LANTERN_Z,
                    "minecraft:lantern",
                    properties("hanging", "true", "waterlogged", "false"));
            this.builder.block(
                    this.center + 2,
                    INTERIOR_MAX_Y,
                    LANTERN_Z,
                    "minecraft:lantern",
                    properties("hanging", "true", "waterlogged", "false"));
        }

        private void andGate() {
            this.builder.fill(2, 2, AND_GATE_BUS_Z, this.output(), 2, AND_GATE_BUS_Z, DUST);
            this.builder.block(this.output(), 1, LANE_OUTPUT_Z, SUPPORT);
            this.builder.block(this.output(), 2, LANE_OUTPUT_Z, DUST);
            this.builder.block(
                    this.output(),
                    1,
                    MECHANISM_STAGE_2_Z,
                    "minecraft:redstone_wall_torch",
                    properties("facing", "north", "lit", "false"));
            PuzzleRoomStructureProvider.repeater(
                    this.builder, this.output(), 1, MECHANISM_STAGE_1_Z, "south");
            PuzzleRoomStructureProvider.repeater(
                    this.builder, this.output(), 1, MECHANISM_FRONT_Z, "south");
        }

        private void winchLane(final int column, final boolean poweredAnswer) {
            this.builder.block(
                    column,
                    CONTROL_Y,
                    ROOM_BACK_Z,
                    "minecraft:lever",
                    properties(
                            "face",
                            "wall",
                            "facing",
                            "north",
                            "powered",
                            poweredAnswer ? "false" : "true"));
            this.builder.block(column, CONTROL_Y, MECHANISM_FRONT_Z, "minecraft:clay");
            this.builder.block(
                    column,
                    UPPER_CONTROL_Y,
                    MECHANISM_FRONT_Z,
                    "minecraft:note_block",
                    properties(
                            "instrument",
                            "flute",
                            "note",
                            Integer.toString(
                                    NOTE_BLOCK_BASE_PITCH + 2 * (column % NOTE_BLOCK_PITCH_COUNT)),
                            "powered",
                            "false"));
            PuzzleRoomStructureProvider.repeater(
                    this.builder, column, CONTROL_Y, MECHANISM_STAGE_1_Z, "north");
            PuzzleRoomStructureProvider.repeater(
                    this.builder, column, CONTROL_Y, MECHANISM_STAGE_2_Z, "north");
            this.laneEnd(column, poweredAnswer);
        }

        private void targetLane(final int column, final boolean answerOn) {
            this.builder.block(
                    column,
                    CONTROL_Y,
                    MECHANISM_FRONT_Z,
                    "minecraft:target",
                    properties("power", "0"));
            this.builder.block(
                    column,
                    UPPER_CONTROL_Y,
                    MECHANISM_FRONT_Z,
                    "minecraft:waxed_copper_bulb",
                    properties("lit", Boolean.toString(!answerOn), "powered", "false"));
            PuzzleRoomStructureProvider.comparator(
                    this.builder, column, UPPER_CONTROL_Y, MECHANISM_STAGE_1_Z, "north", "compare");
            this.builder.block(column, UPPER_CONTROL_Y, MECHANISM_STAGE_2_Z, DUST);
            this.builder.block(column, UPPER_CONTROL_Y, LANE_OUTPUT_Z, DUST);
            this.laneEnd(column, answerOn);
        }

        private void shelf(final int column, final boolean endsOnLast, final boolean move) {
            final CompoundTag nbt = new CompoundTag();
            final ListTag items = new ListTag();
            for (int slot = 0;
                    slot
                            < (move
                                    ? LAST_BOOKSHELF_SLOT
                                    : ChiseledBookShelfBlockEntity.MAX_BOOKS_IN_STORAGE);
                    slot++) {
                if (slot == LAST_BOOKSHELF_SLOT && endsOnLast && !move) {
                    items.add(PuzzleRoomStructureProvider.item(slot, "minecraft:book", 1));
                } else if (slot < LAST_BOOKSHELF_SLOT) {
                    items.add(PuzzleRoomStructureProvider.item(slot, "minecraft:book", 1));
                }
            }
            nbt.put("Items", items);
            nbt.putInt("last_interacted_slot", endsOnLast ? 0 : LAST_BOOKSHELF_SLOT);
            nbt.putString("id", "minecraft:chiseled_bookshelf");
            this.builder.blockEntity(
                    column,
                    CONTROL_Y,
                    MECHANISM_FRONT_Z,
                    "minecraft:chiseled_bookshelf",
                    properties(
                            "facing",
                            "north",
                            "slot_0_occupied",
                            "true",
                            "slot_1_occupied",
                            "true",
                            "slot_2_occupied",
                            "true",
                            "slot_3_occupied",
                            "true",
                            "slot_4_occupied",
                            "true",
                            "slot_5_occupied",
                            Boolean.toString(endsOnLast && !move)),
                    nbt);
        }

        private void laneEnd(final int column, final boolean answerOn) {
            if (answerOn) {
                this.onLane(column);
            } else {
                this.offLane(column);
            }
        }

        private void bookBarrel(final int x, final int z) {
            PuzzleRoomStructureProvider.barrel(
                    this.builder,
                    x,
                    2,
                    z,
                    "minecraft:book",
                    BOOK_BARREL_STACK_SIZE,
                    BOOK_BARREL_SLOTS);
        }

        private void arrowBarrel(final int x, final int z) {
            PuzzleRoomStructureProvider.barrel(
                    this.builder,
                    x,
                    2,
                    z,
                    "minecraft:arrow",
                    ARROW_BARREL_STACK_SIZE,
                    ARROW_BARREL_SLOTS);
        }

        private void sluiceChannel() {
            this.builder.fill(1, 1, 1, SLUICE_CHANNEL_MAX_X, 1, ROOM_BACK_Z, SUPPORT);
            this.builder.fill(
                    1, 2, 1, SLUICE_CHANNEL_MAX_X, CONTROL_Y, SLUICE_UPPER_END_Z, SUPPORT);
            this.builder.block(2, CONTROL_Y, 2, "minecraft:water", properties("level", "0"));
            this.builder.fill(
                    2, CONTROL_Y, SLUICE_UPPER_AIR_START_Z, 2, CONTROL_Y, SLUICE_UPPER_END_Z, AIR);
            this.builder.block(2, CONTROL_Y, SLUICE_LOWER_START_Z, AIR);
            this.builder.fill(
                    1, 2, SLUICE_LOWER_START_Z, SLUICE_CHANNEL_MAX_X, 2, ROOM_BACK_Z, SUPPORT);
            this.builder.fill(2, 2, SLUICE_LOWER_START_Z, 2, 2, ROOM_BACK_Z, AIR);
            this.gate(SLUICE_CHANNEL_MAX_X, CONTROL_Y, SLUICE_UPPER_GATE_Z);
            this.gate(SLUICE_CHANNEL_MAX_X, 2, SLUICE_LOWER_GATE_Z);
            this.builder.block(SLUICE_CHANNEL_MAX_X, 1, SLUICE_DRAIN_Z, AIR);
            this.gate(SLUICE_DRAIN_GATE_X, 2, SLUICE_DRAIN_Z);
            this.builder.block(2, 2, MECHANISM_STAGE_1_Z, FACE);
            this.builder.block(
                    2, 2, MECHANISM_FRONT_Z, "minecraft:redstone_torch", properties("lit", "true"));
            PuzzleRoomStructureProvider.repeater(
                    this.builder, 2, CONTROL_Y, MECHANISM_STAGE_1_Z, "north");
            PuzzleRoomStructureProvider.repeater(
                    this.builder, 2, CONTROL_Y, MECHANISM_STAGE_2_Z, "north");
            this.offLane(2);
        }

        private void gate(final int pistonX, final int y, final int z) {
            this.builder.block(
                    pistonX,
                    y,
                    z,
                    "minecraft:piston",
                    properties("facing", "west", "extended", "true"));
            this.builder.block(
                    pistonX - 1,
                    y,
                    z,
                    "minecraft:piston_head",
                    properties("facing", "west", "short", "false", "type", "normal"));
            this.builder.block(pistonX + 1, y, z, SUPPORT);
            this.builder.block(
                    pistonX + 1,
                    y + 1,
                    z,
                    "minecraft:lever",
                    properties("face", "floor", "facing", "north", "powered", "true"));
        }

        private void crafterLane() {
            final CompoundTag crafter = new CompoundTag();
            crafter.putString("id", "minecraft:crafter");
            this.builder.blockEntity(
                    CRAFTER_COLUMN,
                    CONTROL_Y,
                    MECHANISM_FRONT_Z,
                    "minecraft:crafter",
                    properties(
                            "orientation", "south_up", "crafting", "false", "triggered", "false"),
                    crafter);
            this.builder.block(
                    CRAFTER_COLUMN,
                    CONTROL_Y,
                    ROOM_BACK_Z,
                    "minecraft:stone_button",
                    properties("face", "wall", "facing", "north", "powered", "false"));
            final CompoundTag jukebox = new CompoundTag();
            jukebox.putString("id", "minecraft:jukebox");
            this.builder.blockEntity(
                    CRAFTER_COLUMN,
                    CONTROL_Y,
                    MECHANISM_STAGE_1_Z,
                    "minecraft:jukebox",
                    properties("has_record", "false"),
                    jukebox);
            PuzzleRoomStructureProvider.comparator(
                    this.builder,
                    CRAFTER_COLUMN,
                    CONTROL_Y,
                    MECHANISM_STAGE_2_Z,
                    "north",
                    "compare");
            this.onLane(CRAFTER_COLUMN);

            PuzzleRoomStructureProvider.barrel(
                    this.builder,
                    CRAFTER_BARREL_X,
                    2,
                    CRAFTER_BARREL_Z,
                    "minecraft:disc_fragment_5",
                    DISC_FRAGMENT_RECIPE_COUNT,
                    1);
        }

        private void exactSignalLane(final int x, final int threshold) {
            PuzzleRoomStructureProvider.comparator(
                    this.builder, x, CONTROL_Y, MECHANISM_STAGE_1_Z, "north", "subtract");
            PuzzleRoomStructureProvider.comparator(
                    this.builder, x + 1, CONTROL_Y, MECHANISM_STAGE_1_Z, "east", "compare");
            final int stacks =
                    (int)
                            Math.ceil(
                                    (threshold - 1)
                                            * BARREL_CONTAINER_SIZE
                                            / (double) (Redstone.SIGNAL_MAX - 1));
            PuzzleRoomStructureProvider.barrel(
                    this.builder,
                    x + 2,
                    CONTROL_Y,
                    MECHANISM_STAGE_1_Z,
                    "minecraft:cobblestone",
                    Item.DEFAULT_MAX_STACK_SIZE,
                    stacks);
            PuzzleRoomStructureProvider.repeater(
                    this.builder, x, CONTROL_Y, MECHANISM_STAGE_2_Z, "north");
        }

        private void onLane(final int x) {
            this.builder.block(x, CONTROL_Y, LANE_OUTPUT_Z, SUPPORT);
            this.builder.block(
                    x,
                    CONTROL_Y,
                    AND_GATE_BUS_Z,
                    "minecraft:redstone_wall_torch",
                    properties("facing", "south", "lit", "true"));
        }

        private void offLane(final int x) {
            this.builder.block(x, CONTROL_Y, LANE_OUTPUT_Z, SUPPORT);
            this.builder.block(x, 2, LANE_OUTPUT_Z, DUST);
        }
    }
}
