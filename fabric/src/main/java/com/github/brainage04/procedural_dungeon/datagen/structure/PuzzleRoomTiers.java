package com.github.brainage04.procedural_dungeon.datagen.structure;

import static com.github.brainage04.procedural_dungeon.datagen.structure.StructureBuilder.properties;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms.Puzzle;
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

/**
 * The puzzle rooms from tier 2 up: the same shell as the first tier's rooms, wider as the tier
 * rises, with more controls, and a clue that states relations between the controls instead of
 * printing the answer.
 *
 * <p>Every lane is built from hardware that already ships and is covered by in-game tests in the
 * first tier's rooms: a lever lane (a wall lever on a clay block, two repeaters, then the gate's
 * torches) or an exact-signal lane (a comparator in subtract mode against a barrel's signal, the
 * frames and shelves rooms' lane). A lane can be satisfied at high input ({@link #onLane}) or at
 * low input ({@link #offLane}), so a lane's answer is one of two states, and every lane starts in
 * the state opposite to its answer: one interaction per lane, except an arrow frame, which costs
 * the number of quarter turns it needs.
 *
 * <p>A room's answer is drawn from the room's own seed in {@link #build} ({@link
 * PuzzleClue#drawAnswers}: never "every control on"), its clue by {@link PuzzleClue#randomClues},
 * and both are written into the template as data markers that the placement processors drop, so the
 * {@code puzzle_ladder_*} GameTests can re-check the clue and the machine from the shipped template
 * alone. A lane that cannot be deduced from the clue (the craft of the crafter room, the water lane
 * of the sluice room) is marked as not part of the clue: its requirement is the room's own
 * mechanic, and it is described by the room's shape, not by a sign.
 *
 * <p>The minimum number of interactions is 3, 4, 5, 6 and 7 for tiers 1-5 in every family.
 */
final class PuzzleRoomTiers {
    private static final String WALL = "minecraft:cobblestone";
    private static final String AIR = "minecraft:cave_air";
    private static final String FACE = "minecraft:reinforced_deepslate";
    private static final String FILLER = "minecraft:glass";
    private static final String SUPPORT = "minecraft:smooth_stone";
    private static final String DUST = "minecraft:redstone_wire";

    static final int Y_SIZE = 9;
    static final int Z_SIZE = 17;

    /** Each tier's room width; the interior is {@code width - 2} wide. */
    static int width(int tier) {
        return switch (tier) {
            case 2 -> 11;
            case 3 -> 13;
            default -> 15;
        };
    }

    /** The interactions a room of {@code tier} must cost: 3, 4, 5, 6, 7. */
    static int ladder(int tier) {
        return tier + 2;
    }

    /** One control of a room, as datagen and tests see it. */
    record Lane(int column, String kind, int value, int steps, boolean decoy, boolean clued) {}

    /** A room's answer, its clue and the lanes it is made of. */
    record Plan(List<Lane> lanes, int domain, List<Clause> clue) {
        int steps() {
            int total = 0;
            for (Lane lane : lanes) {
                total += lane.decoy() ? 0 : lane.steps();
            }
            return total;
        }

        /** The answers of the lanes the clue is about, in lane order. */
        int[] cluedAnswers() {
            List<Integer> answers = new ArrayList<>();
            for (Lane lane : lanes) {
                if (lane.clued()) answers.add(lane.value());
            }
            int[] values = new int[answers.size()];
            for (int i = 0; i < values.length; i++) values[i] = answers.get(i);
            return values;
        }

        int cluedLanes() {
            return cluedAnswers().length;
        }
    }

    /** The room of {@code puzzle} at {@code tier} (2-{@value DungeonPuzzleRooms#TIERS}). */
    static CompoundTag build(Puzzle puzzle, int tier) {
        // A room's answer comes from a seed of its own, so every run of datagen writes the same
        // room and rooms differ from one another.
        Room room = new Room(width(tier), tier, new Random(1000L * puzzle.ordinal() + tier));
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

    /** Writes a plan's answer and clue as data markers inside the machine. */
    static void markers(StructureBuilder builder, Plan plan) {
        builder.dataMarker(1, 6, Z_SIZE - 3, PuzzleClue.DOMAIN_MARKER + plan.domain());
        for (int i = 0; i < plan.lanes().size(); i++) {
            Lane lane = plan.lanes().get(i);
            builder.dataMarker(
                    1 + i,
                    6,
                    Z_SIZE - 5,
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
                    1 + i, 6, Z_SIZE - 4, PuzzleClue.CLUE_MARKER + plan.clue().get(i).encode());
        }
    }

    /**
     * The wording a room uses for its controls and their two answers. {@code yes} and {@code no}
     * are verb phrases that follow "must" ("Control 2 must be lit"); {@code sun} and {@code moon}
     * are what the key sign of the upper tiers says the two symbols mean.
     */
    enum Words {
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

        private final String label;
        private final String yes;
        private final String no;
        private final String sun;
        private final String moon;

        Words(String label, String yes, String no, String sun, String moon) {
            this.label = label;
            this.yes = yes;
            this.no = no;
            this.sun = sun;
            this.moon = moon;
        }
    }

    private static final class Room {
        private final StructureBuilder builder;
        private final int width;
        private final int tier;
        private final int center;
        private final Random random;

        /** The clue drawn together with the answer the room's family asked for. */
        private List<Clause> clue = List.of();

        Room(int width, int tier, Random random) {
            this.builder = new StructureBuilder(width, Y_SIZE, Z_SIZE);
            this.width = width;
            this.tier = tier;
            this.center = width / 2;
            this.random = random;
        }

        /**
         * Draws the answers of {@code lanes} clued controls, with at least {@code ones} of them at
         * answer 1, together with a clue that pins them and fits the room's signs. The clue is kept
         * for {@link #finish}.
         */
        private int[] draw(int lanes, int ones) {
            for (int attempt = 0; attempt < 500; attempt++) {
                int[] answers = PuzzleClue.drawAnswers(random, lanes, ones);
                List<Clause> drawn = PuzzleClue.randomClues(random, answers, 2);
                if (drawn.size() <= lanes + 1) {
                    clue = drawn;
                    return answers;
                }
            }
            throw new IllegalStateException("No short clue found for " + lanes + " lanes");
        }

        /** The answer-1 controls the ladder needs beyond one interaction each, by tier. */
        private int extra(int lanes) {
            return ladder(tier) - lanes;
        }

        /**
         * The interactions of each control: one, and two for the first {@code extra} controls whose
         * answer is 1 (an arrow turned twice, a shelf that needs a book moved), so the room's total
         * is the tier's rung of the ladder. A control whose answer is 0 always costs one.
         */
        private static int[] costs(int[] answers, int extra) {
            int[] costs = new int[answers.length];
            Arrays.fill(costs, 1);
            for (int i = 0; i < answers.length && extra > 0; i++) {
                if (answers[i] == 1) {
                    costs[i] = 2;
                    extra--;
                }
            }
            if (extra > 0) {
                throw new IllegalStateException("Too few answer-1 controls for the ladder");
            }
            return costs;
        }

        private int output() {
            return width - 2;
        }

        private int lastLane() {
            return width - 3;
        }

        // ---- families ----------------------------------------------------------------------

        CompoundTag frames() {
            shell();
            int count = tier <= 3 ? 3 : 4;
            int[] answers = draw(count, extra(count));
            int[] costs = costs(answers, extra(count));
            List<Lane> lanes = new ArrayList<>();
            for (int i = 0; i < costs.length; i++) {
                int column = 2 + 3 * i;
                int answer = answers[i];
                // An upward arrow is rotation 7. A frame whose answer is "up" starts a quarter turn
                // or two short of it; a frame whose answer is "away" starts up, so one turn takes
                // it away. Either way every frame must be turned and the room never starts
                // satisfied.
                int start = answer == 1 ? Math.floorMod(7 - costs[i], 8) : 7;
                builder.dataMarker(column, 3, 10, DungeonPuzzleRooms.FRAME_MARKER + start);
                exactSignalLane(column, 7);
                laneEnd(column, answer == 1);
                lanes.add(new Lane(column, "frame", answer, costs[i], false, true));
            }
            andGate();
            return finish(lanes, Words.ARROWS);
        }

        CompoundTag bookshelves() {
            shell();
            int count = tier <= 3 ? 3 : 4;
            int[] answers = draw(count, extra(count));
            int[] costs = costs(answers, extra(count));
            List<Lane> lanes = new ArrayList<>();
            for (int i = 0; i < answers.length; i++) {
                int column = 2 + 3 * i;
                boolean answer = answers[i] == 1;
                boolean move = costs[i] == 2;
                shelf(column, answer, move);
                exactSignalLane(column, 5);
                laneEnd(column, answer);
                lanes.add(new Lane(column, "shelf", answers[i], move ? 2 : 1, false, true));
            }
            andGate();
            bookBarrel(2, 8);
            return finish(lanes, Words.SHELVES);
        }

        CompoundTag targets() {
            shell();
            List<Lane> lanes = new ArrayList<>();
            int count = tier == 5 ? 6 : Math.min(ladder(tier), lastLane() / 2);
            int[] answers = draw(ladder(tier), 0);
            for (int i = 0; i < count; i++) {
                int column = 2 + 2 * i;
                targetLane(column, answers[i] == 1);
                lanes.add(new Lane(column, "target", answers[i], 1, false, true));
            }
            if (count < ladder(tier)) {
                // The fifth tier's seventh step is a winch squeezed between the targets.
                winchLane(3, answers[count] == 0);
                lanes.add(new Lane(3, "winch", answers[count], 1, false, true));
            }
            andGate();
            arrowBarrel(2, 8);
            return finish(lanes, Words.TARGETS);
        }

        CompoundTag chord() {
            shell();
            List<Lane> lanes = new ArrayList<>();
            int[] answers = draw(ladder(tier), 0);
            for (int i = 0; i < answers.length; i++) {
                int column = 2 + i;
                winchLane(column, answers[i] == 1);
                lanes.add(new Lane(column, "lever", answers[i], 1, false, true));
            }
            andGate();
            return finish(lanes, Words.BELLS);
        }

        CompoundTag sluice() {
            shell();
            sluiceChannel();
            List<Lane> lanes = new ArrayList<>();
            // The channel is the room's own mechanic: two gates to open, the drain to spare.
            lanes.add(new Lane(2, "water", 1, 2, false, false));
            int[] answers = draw(tier - 1, 0);
            for (int i = 0; i < answers.length; i++) {
                int column = 6 + i;
                winchLane(column, answers[i] == 0);
                lanes.add(new Lane(column, "winch", answers[i], 1, false, true));
            }
            andGate();
            return finish(lanes, Words.WINCHES);
        }

        CompoundTag crafter() {
            shell();
            crafterLane();
            List<Lane> lanes = new ArrayList<>();
            // The craft is the room's own mechanic: nine pieces into the machine, then its button.
            lanes.add(new Lane(5, "craft", 1, 10, false, false));
            int[] answers = draw(tier - 1, 0);
            for (int i = 0; i < answers.length; i++) {
                int column = i < 3 ? 2 + i : 4 + i;
                winchLane(column, answers[i] == 0);
                lanes.add(new Lane(column, "winch", answers[i], 1, false, true));
            }
            andGate();
            return finish(lanes, Words.WINCHES);
        }

        CompoundTag parkour() {
            shell();
            // The pit is the room's hazard, as in the first tier's room; every tier widens it with
            // the room and adds a stone, so the crossing grows by one jump per tier. Without this
            // fill the shell's floor at y=1 stands and the room is a flat walk to the chest.
            builder.fill(1, 1, 3, width - 2, 1, 9, "minecraft:lava");
            int jumps = ladder(tier);
            for (int i = 0; i < jumps; i++) {
                int column = 4 + (i % 2 == 0 ? 2 : 0);
                // From the near lip of the pit to its far lip, one landing per jump. The old
                // stride overshot the pit from the second tier up, so stones landed in the shell
                // and the room cost fewer jumps than its tier.
                int depth = 3 + (i * 6) / (jumps - 1);
                builder.block(column, 1, depth, i == jumps - 1 ? "minecraft:slime_block" : SUPPORT);
            }
            sign(center, 5, 10, "north", "Mind the gap.");
            return builder.build();
        }

        CompoundTag stealth() {
            shell();
            builder.fill(1, 1, 2, width - 2, 1, 9, "minecraft:sculk");
            for (int x = 2; x <= lastLane(); x += 2) {
                for (int z = 3; z <= 7; z += 2) {
                    builder.block(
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
            builder.block(
                    1,
                    1,
                    9,
                    "minecraft:sculk_shrieker",
                    properties("can_summon", "true", "shrieking", "false", "waterlogged", "false"));
            builder.block(
                    lastLane(),
                    1,
                    9,
                    "minecraft:sculk_shrieker",
                    properties("can_summon", "true", "shrieking", "false", "waterlogged", "false"));
            return builder.build();
        }

        // ---- clue --------------------------------------------------------------------------

        private CompoundTag finish(List<Lane> lanes, Words words) {
            List<Integer> clued = new ArrayList<>();
            for (Lane lane : lanes) if (lane.clued()) clued.add(lane.value());
            int[] answers = new int[clued.size()];
            for (int i = 0; i < answers.length; i++) answers[i] = clued.get(i);
            List<int[]> solutions = PuzzleClue.solutions(clue, answers.length, 2);
            if (solutions.size() != 1 || !Arrays.equals(solutions.getFirst(), answers)) {
                throw new IllegalStateException(
                        "The drawn clue does not pin the answer " + Arrays.toString(answers));
            }
            Plan plan = new Plan(List.copyOf(lanes), 2, clue);
            writeClue(lanes, clue, words);
            markers(builder, plan);
            submitControl();
            return builder.build();
        }

        /**
         * The room's submit control: a blackstone button on the room's west wall, near the back,
         * that asks for the wave of mobs a wrong answer costs, and the sign above it that says so.
         * The button is blackstone because arrows press wooden buttons. Only the machine rooms call
         * this; the parkour and stealth rooms have no mechanism to submit to.
         */
        private void submitControl() {
            // The wall behind them is reinforced deepslate, which no theme rewrites: a cobblestone
            // wall turns into sculk, sensors or catalysts in some themes, and a button on a sensor
            // falls off.
            builder.block(0, 3, 9, FACE);
            builder.block(0, 4, 9, FACE);
            builder.block(
                    1,
                    3,
                    9,
                    "minecraft:polished_blackstone_button",
                    properties("face", "wall", "facing", "east", "powered", "false"));
            sign(
                    1,
                    4,
                    9,
                    "east",
                    "Press to submit",
                    "your answer.",
                    "A wrong answer",
                    "wakes the room.");
        }

        /**
         * Writes the clue. Every clued control wears a small sign with its number, so a clause can
         * name "control 3" without anyone counting from a side ({@link #numbers}), and the
         * sentences of the clue are wrapped to the width a sign shows whole ({@link
         * SignText#MAX_LINE_WIDTH}) and spread over the room's back and side walls, so reading it
         * means walking the room. A clause is never split across signs. From the fourth tier up the
         * first sign is a key that says what the sun and the moon mean, and the clauses talk in the
         * key's words.
         */
        private void writeClue(List<Lane> lanes, List<Clause> clue, Words words) {
            boolean keyed = tier >= 4;
            int[] numbers = numbers(lanes);
            int index = 0;
            for (Lane lane : lanes) {
                if (lane.clued()) {
                    String number = Integer.toString(numbers[index++]);
                    sign(lane.column(), 4, 10, "north", laneWords(words, lane).label, number);
                }
            }
            List<List<String>> groups = new ArrayList<>();
            if (keyed) {
                groups.add(key(words, lanes));
            }
            List<String> current = new ArrayList<>();
            for (Clause clause : clue) {
                List<String> clauseLines =
                        SignText.wrap(
                                sentence(clause, numbers, words, keyed), SignText.MAX_LINE_WIDTH);
                if (clauseLines.size() > 4) {
                    throw new IllegalStateException("A clause needs more than a sign: " + clause);
                }
                if (!current.isEmpty() && current.size() + clauseLines.size() > 4) {
                    groups.add(current);
                    current = new ArrayList<>();
                }
                current.addAll(clauseLines);
            }
            if (!current.isEmpty()) {
                groups.add(current);
            }
            int[][] spots = {
                {center, 5, 10},
                {center - 3, 5, 10},
                {center + 3, 5, 10},
                {1, 5, 4},
                {output(), 5, 4},
                {1, 5, 7},
                {output(), 5, 7},
                {1, 6, 4},
                {output(), 6, 4},
                {1, 6, 7},
                {output(), 6, 7}
            };
            String[] facings = {
                "north", "north", "north", "east", "west", "east", "west", "east", "west", "east",
                "west"
            };
            if (groups.size() > spots.length) {
                throw new IllegalStateException(
                        "The clue needs " + groups.size() + " signs, the room has " + spots.length);
            }
            for (int spot = 0; spot < groups.size(); spot++) {
                sign(
                        spots[spot][0],
                        spots[spot][1],
                        spots[spot][2],
                        facings[spot],
                        lines(groups.get(spot)));
            }
        }

        /**
         * The number on each clued control's sign, in lane order. The signs face the door, so a
         * player reading them looks south, with the room's east wall (the high x) on the left; the
         * numbers count 1, 2, 3 from there.
         */
        private static int[] numbers(List<Lane> lanes) {
            List<Integer> columns = new ArrayList<>();
            for (Lane lane : lanes) {
                if (lane.clued()) {
                    columns.add(lane.column());
                }
            }
            int[] numbers = new int[columns.size()];
            for (int i = 0; i < numbers.length; i++) {
                int left = 0;
                for (int column : columns) {
                    if (column > columns.get(i)) {
                        left++;
                    }
                }
                numbers[i] = left + 1;
            }
            return numbers;
        }

        /** The words of a control: the winch squeezed into the targets room is not a target. */
        private static Words laneWords(Words room, Lane lane) {
            return room == Words.TARGETS && lane.kind().equals("winch") ? Words.WINCHES : room;
        }

        /** The key sign: what the sun and the moon stand for in this room. */
        private static List<String> key(Words words, List<Lane> lanes) {
            String sun = words.sun;
            String moon = words.moon;
            for (Lane lane : lanes) {
                Words other = laneWords(words, lane);
                if (lane.clued() && other != words) {
                    sun += " or " + other.sun;
                    moon += " or " + other.moon;
                    break;
                }
            }
            List<String> lines = new ArrayList<>();
            lines.addAll(SignText.wrap("Sun: " + sun + ".", SignText.MAX_LINE_WIDTH));
            lines.addAll(SignText.wrap("Moon: " + moon + ".", SignText.MAX_LINE_WIDTH));
            return lines;
        }

        private static String[] lines(List<String> group) {
            if (group.size() > 4) {
                throw new IllegalStateException("More than four lines on a sign: " + group);
            }
            return new String[] {
                group.size() > 0 ? group.get(0) : "",
                group.size() > 1 ? group.get(1) : "",
                group.size() > 2 ? group.get(2) : "",
                group.size() > 3 ? group.get(3) : ""
            };
        }

        /** One clause as a sentence over the numbers the controls' signs show. */
        private static String sentence(Clause clause, int[] numbers, Words words, boolean keyed) {
            int a = numbers[clause.a()];
            return switch (clause.kind()) {
                case SAME -> "Controls " + pair(a, numbers[clause.b()]) + " match.";
                case DIFFER -> "Controls " + pair(a, numbers[clause.b()]) + " differ.";
                case ONE_OF3 -> {
                    int[] three = {a, numbers[clause.b()], numbers[clause.c()]};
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

        /** Two control numbers, the smaller first: "1 and 3". */
        private static String pair(int a, int b) {
            return Math.min(a, b) + " and " + Math.max(a, b);
        }

        private void sign(int x, int y, int z, String facing, String... text) {
            for (String line : text) {
                if (SignText.width(line) > SignText.MAX_LINE_WIDTH) {
                    throw new IllegalStateException(
                            "A sign line is cut off in the client: " + line);
                }
            }
            ListTag messages = new ListTag();
            for (int i = 0; i < 4; i++) {
                messages.add(StringTag.valueOf(i < text.length ? text[i] : ""));
            }
            CompoundTag front = new CompoundTag();
            front.put("messages", messages);
            front.putString("color", "black");
            front.putBoolean("has_glowing_text", false);
            CompoundTag back = front.copy();
            ListTag blank = new ListTag();
            for (int i = 0; i < 4; i++) blank.add(StringTag.valueOf(""));
            back.put("messages", blank);
            CompoundTag nbt = new CompoundTag();
            nbt.put("front_text", front);
            nbt.put("back_text", back);
            nbt.putBoolean("is_waxed", true);
            nbt.putString("id", "minecraft:sign");
            builder.blockEntity(
                    x,
                    y,
                    z,
                    "minecraft:oak_wall_sign",
                    properties("facing", facing, "waterlogged", "false"),
                    nbt);
        }

        // ---- shell and gate ----------------------------------------------------------------

        private void shell() {
            builder.fill(0, 0, 0, width - 1, Y_SIZE - 1, 10, WALL);
            builder.fill(1, 2, 1, width - 2, 7, 10, AIR);
            builder.fill(center - 1, 2, 0, center + 1, 4, 0, AIR);
            builder.jigsaw(
                    center,
                    1,
                    0,
                    "north_up",
                    "minecraft:room",
                    "minecraft:empty",
                    "minecraft:empty",
                    WALL,
                    "rollable");

            builder.fill(0, 0, 11, width - 1, Y_SIZE - 1, Z_SIZE - 1, FACE);
            builder.fill(1, 1, 12, width - 2, 7, 15, FILLER);

            CompoundTag chest = new CompoundTag();
            chest.putString("LootTable", "procedural_dungeon:" + DungeonPuzzleRooms.LOOT_TABLE);
            chest.put("components", new CompoundTag());
            chest.putString("id", "minecraft:chest");
            builder.blockEntity(
                    output(),
                    2,
                    10,
                    "minecraft:chest",
                    properties("facing", "north", "type", "single", "waterlogged", "false"),
                    chest);

            builder.block(
                    center - 2,
                    7,
                    5,
                    "minecraft:lantern",
                    properties("hanging", "true", "waterlogged", "false"));
            builder.block(
                    center + 2,
                    7,
                    5,
                    "minecraft:lantern",
                    properties("hanging", "true", "waterlogged", "false"));
        }

        /** The gate: every lane's torch joins the dust line at y 2, which feeds the chest's tap. */
        private void andGate() {
            builder.fill(2, 2, 15, output(), 2, 15, DUST);
            builder.block(output(), 1, 14, SUPPORT);
            builder.block(output(), 2, 14, DUST);
            builder.block(
                    output(),
                    1,
                    13,
                    "minecraft:redstone_wall_torch",
                    properties("facing", "north", "lit", "false"));
            repeater(output(), 1, 12, "south");
            repeater(output(), 1, 11, "south");
        }

        // ---- lanes -------------------------------------------------------------------------

        /**
         * A lever lane that rings a note block. {@code poweredAnswer} is whether the lever must be
         * on (drawn down) to satisfy it; the lever starts in the other state.
         */
        private void winchLane(int column, boolean poweredAnswer) {
            builder.block(
                    column,
                    3,
                    10,
                    "minecraft:lever",
                    properties(
                            "face",
                            "wall",
                            "facing",
                            "north",
                            "powered",
                            poweredAnswer ? "false" : "true"));
            builder.block(column, 3, 11, "minecraft:clay");
            builder.block(
                    column,
                    4,
                    11,
                    "minecraft:note_block",
                    properties(
                            "instrument",
                            "flute",
                            "note",
                            Integer.toString(6 + 2 * (column % 6)),
                            "powered",
                            "false"));
            repeater(column, 3, 12, "north");
            repeater(column, 3, 13, "north");
            laneEnd(column, poweredAnswer);
        }

        /** A target lane: the bulb over the target latches, and its comparator is the lane. */
        private void targetLane(int column, boolean answerOn) {
            builder.block(column, 3, 11, "minecraft:target", properties("power", "0"));
            // The bulb is the lane's state: it starts dark, opposite its answer, so a party must
            // hit the target once to light it rather than find the room already satisfied.
            builder.block(
                    column,
                    4,
                    11,
                    "minecraft:waxed_copper_bulb",
                    properties("lit", Boolean.toString(!answerOn), "powered", "false"));
            comparator(column, 4, 12, "north", "compare");
            builder.block(column, 4, 13, DUST);
            builder.block(column, 4, 14, DUST);
            laneEnd(column, answerOn);
        }

        /**
         * A shelf lane. "Ends on its last book" starts with its last slot already holding a book
         * and its last touch elsewhere, so one click takes that book out; the two-click variant
         * starts with the last slot empty and the book beside it, so the player moves it over. The
         * opposite answer starts with the last touch on the last slot, and any other click moves
         * the last touch away.
         */
        private void shelf(int column, boolean endsOnLast, boolean move) {
            CompoundTag nbt = new CompoundTag();
            ListTag items = new ListTag();
            for (int slot = 0; slot < (move ? 5 : 6); slot++) {
                if (slot == 5 && endsOnLast && !move) {
                    items.add(item(slot, "minecraft:book", 1));
                } else if (slot < 5) {
                    items.add(item(slot, "minecraft:book", 1));
                }
            }
            nbt.put("Items", items);
            nbt.putInt("last_interacted_slot", endsOnLast ? 0 : 5);
            nbt.putString("id", "minecraft:chiseled_bookshelf");
            builder.blockEntity(
                    column,
                    3,
                    11,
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

        /** The lane's ending: high input satisfies it, or low input does. */
        private void laneEnd(int column, boolean answerOn) {
            if (answerOn) {
                onLane(column);
            } else {
                offLane(column);
            }
        }

        private void bookBarrel(int x, int z) {
            CompoundTag barrel = new CompoundTag();
            ListTag items = new ListTag();
            for (int slot = 0; slot < 6; slot++) items.add(item(slot, "minecraft:book", 4));
            barrel.put("Items", items);
            barrel.putString("id", "minecraft:barrel");
            builder.blockEntity(
                    x,
                    2,
                    z,
                    "minecraft:barrel",
                    properties("facing", "up", "open", "false"),
                    barrel);
        }

        private void arrowBarrel(int x, int z) {
            CompoundTag barrel = new CompoundTag();
            ListTag items = new ListTag();
            for (int slot = 0; slot < 9; slot++) items.add(item(slot, "minecraft:arrow", 8));
            barrel.put("Items", items);
            barrel.putString("id", "minecraft:barrel");
            builder.blockEntity(
                    x,
                    2,
                    z,
                    "minecraft:barrel",
                    properties("facing", "up", "open", "false"),
                    barrel);
        }

        private void sluiceChannel() {
            builder.fill(1, 1, 1, 3, 1, 10, SUPPORT);
            builder.fill(1, 2, 1, 3, 3, 5, SUPPORT);
            builder.block(2, 3, 2, "minecraft:water", properties("level", "0"));
            builder.fill(2, 3, 3, 2, 3, 5, AIR);
            builder.block(2, 3, 6, AIR);
            builder.fill(1, 2, 6, 3, 2, 10, SUPPORT);
            builder.fill(2, 2, 6, 2, 2, 10, AIR);
            gate(3, 3, 4);
            gate(3, 2, 9);
            builder.block(3, 1, 7, AIR);
            gate(4, 2, 7);
            builder.block(2, 2, 12, FACE);
            builder.block(2, 2, 11, "minecraft:redstone_torch", properties("lit", "true"));
            repeater(2, 3, 12, "north");
            repeater(2, 3, 13, "north");
            offLane(2);
        }

        private void gate(int pistonX, int y, int z) {
            builder.block(
                    pistonX,
                    y,
                    z,
                    "minecraft:piston",
                    properties("facing", "west", "extended", "true"));
            builder.block(
                    pistonX - 1,
                    y,
                    z,
                    "minecraft:piston_head",
                    properties("facing", "west", "short", "false", "type", "normal"));
            builder.block(pistonX + 1, y, z, SUPPORT);
            builder.block(
                    pistonX + 1,
                    y + 1,
                    z,
                    "minecraft:lever",
                    properties("face", "floor", "facing", "north", "powered", "true"));
        }

        private void crafterLane() {
            CompoundTag crafter = new CompoundTag();
            crafter.putString("id", "minecraft:crafter");
            builder.blockEntity(
                    5,
                    3,
                    11,
                    "minecraft:crafter",
                    properties(
                            "orientation", "south_up", "crafting", "false", "triggered", "false"),
                    crafter);
            builder.block(
                    5,
                    3,
                    10,
                    "minecraft:stone_button",
                    properties("face", "wall", "facing", "north", "powered", "false"));
            CompoundTag jukebox = new CompoundTag();
            jukebox.putString("id", "minecraft:jukebox");
            builder.blockEntity(
                    5, 3, 12, "minecraft:jukebox", properties("has_record", "false"), jukebox);
            comparator(5, 3, 13, "north", "compare");
            onLane(5);

            CompoundTag barrel = new CompoundTag();
            ListTag items = new ListTag();
            items.add(item(0, "minecraft:disc_fragment_5", 9));
            barrel.put("Items", items);
            barrel.putString("id", "minecraft:barrel");
            builder.blockEntity(
                    3,
                    2,
                    9,
                    "minecraft:barrel",
                    properties("facing", "up", "open", "false"),
                    barrel);
        }

        // ---- gate parts --------------------------------------------------------------------

        private void exactSignalLane(int x, int threshold) {
            comparator(x, 3, 12, "north", "subtract");
            comparator(x + 1, 3, 12, "east", "compare");
            int stacks = (int) Math.ceil((threshold - 1) * 27 / 14.0);
            CompoundTag barrel = new CompoundTag();
            ListTag items = new ListTag();
            for (int slot = 0; slot < stacks; slot++) {
                items.add(item(slot, "minecraft:cobblestone", 64));
            }
            barrel.put("Items", items);
            barrel.putString("id", "minecraft:barrel");
            builder.blockEntity(
                    x + 2,
                    3,
                    12,
                    "minecraft:barrel",
                    properties("facing", "up", "open", "false"),
                    barrel);
            repeater(x, 3, 13, "north");
        }

        private void onLane(int x) {
            builder.block(x, 3, 14, SUPPORT);
            builder.block(
                    x,
                    3,
                    15,
                    "minecraft:redstone_wall_torch",
                    properties("facing", "south", "lit", "true"));
        }

        private void offLane(int x) {
            builder.block(x, 3, 14, SUPPORT);
            builder.block(x, 2, 14, DUST);
        }

        private void repeater(int x, int y, int z, String facing) {
            builder.block(
                    x,
                    y,
                    z,
                    "minecraft:repeater",
                    properties(
                            "delay", "1", "facing", facing, "locked", "false", "powered", "false"));
        }

        private void comparator(int x, int y, int z, String facing, String mode) {
            CompoundTag nbt = new CompoundTag();
            nbt.putString("id", "minecraft:comparator");
            nbt.putInt("OutputSignal", 0);
            builder.blockEntity(
                    x,
                    y,
                    z,
                    "minecraft:comparator",
                    properties("facing", facing, "mode", mode, "powered", "false"),
                    nbt);
        }
    }

    private static CompoundTag item(int slot, String id, int count) {
        CompoundTag item = new CompoundTag();
        item.putByte("Slot", (byte) slot);
        item.putString("id", id);
        item.putInt("count", count);
        return item;
    }
}
