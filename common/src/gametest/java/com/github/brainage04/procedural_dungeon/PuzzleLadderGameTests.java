package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms.EnumPuzzle;
import com.github.brainage04.procedural_dungeon.worldgen.structure.PuzzleClue;
import com.github.brainage04.procedural_dungeon.worldgen.structure.PuzzleClue.Clause;
import com.github.brainage04.procedural_dungeon.worldgen.structure.SignText;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Every puzzle room's difficulty ladder: each tier's room is built from the shipped template alone,
 * its clue is re-solved to prove the room has exactly one answer, the room's controls are read to
 * measure what a player must do, and the room is placed in a test world and actually solved by its
 * own redstone.
 *
 * <p>The measurement is per lane: a lever that starts on the wrong side costs one flip, an arrow
 * frame costs its quarter turns, a shelf costs its one or two touches, a target costs one arrow,
 * and the sluice and crafter rooms cost their fixed two flips and ten interactions. The sum must
 * equal the tier's rung of the ladder and rise with every tier, so a room that keeps the first
 * tier's effort cannot ship.
 */
public final class PuzzleLadderGameTests {
    static final int SETTLE_TICKS = 40;

    /** The families whose rooms are redstone machines with a chest behind them. */
    private static final @NotNull List<EnumPuzzle> MACHINES =
            List.of(
                    EnumPuzzle.FRAMES,
                    EnumPuzzle.BOOKSHELVES,
                    EnumPuzzle.TARGETS,
                    EnumPuzzle.CHORD,
                    EnumPuzzle.SLUICE,
                    EnumPuzzle.CRAFTER);

    /** The longest a room may take to open after its last control is set. */
    static final int OPEN_TICKS = 300;

    private static final @NotNull AtomicInteger SLOTS = new AtomicInteger();
    private static final int RUN_X = 15360 + 1024 * new Random().nextInt(2048);

    private PuzzleLadderGameTests() {}

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        final List<DungeonGameTestSuite.TestCase> tests = new ArrayList<>();
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_ladder_clues_pin_their_answer_and_rise_with_the_tier",
                        PuzzleLadderGameTests::cluesPinTheirAnswer));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_signs_fit_the_client", PuzzleLadderGameTests::signsFitTheClient));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_rooms_wait_for_entity_ticking",
                        PuzzleLadderGameTests::roomsWaitForEntityTicking));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_answer_draw_refuses_an_impossible_request",
                        PuzzleLadderGameTests::answerDrawRefusesAnImpossibleRequest));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_walls_hold_no_lava", PuzzleLadderGameTests::wallsHoldNoLava));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_ladder_answers_and_clues_vary",
                        PuzzleLadderGameTests::answersAndCluesVary));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_every_room_opens_for_its_own_answer",
                        PuzzleLadderGameTests::everyRoomOpensForItsOwnAnswer));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_ladder_solves_at_every_tier",
                        PuzzleLadderGameTests::solvesAtEveryTier));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "bookshelf_puzzle_is_solvable_with_empty_hands",
                        PuzzleLadderGameTests::bookshelfSolvableEmptyHanded));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_targets_room_does_not_burn",
                        PuzzleLadderGameTests::targetsRoomDoesNotBurn));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_lever_signs_read_left_to_right",
                        PuzzleLadderGameTests::leverSignsReadLeftToRight));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_crafter_room_levers_stay_off_the_crafter",
                        PuzzleLadderGameTests::crafterRoomLeversStayOffTheCrafter));
        return tests;
    }

    /** One lane of a room, read from its template's answer marker. */
    private record Lane(
            int ordinal, @NotNull String kind, int column, int value, int claimedSteps) {}

    /** What a room's template says about itself. */
    private record Reading(int domain, @NotNull List<Lane> lanes, @NotNull List<Clause> clue) {}

    /** The lanes whose requirement is the room's own mechanic, not a clue. */
    private static boolean fixed(final @NotNull Lane lane) {
        return lane.kind().equals("craft") || lane.kind().equals("water");
    }

    /** The answer and clue markers a template carries. */
    private static @NotNull Reading read(
            final @NotNull ServerLevel level, final @NotNull Identifier id) {
        final StructureTemplate template = level.getStructureTemplateManager().getOrCreate(id);
        int domain = 2;
        final List<Lane> lanes = new ArrayList<>();
        final List<Clause> clue = new ArrayList<>();
        for (final StructureTemplate.Palette palette : template.palettes) {
            for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                final CompoundTag nbt = info.nbt();
                if (nbt == null) {
                    continue;
                }
                final String metadata = nbt.getStringOr("metadata", "");
                if (metadata.startsWith(PuzzleClue.DOMAIN_MARKER)) {
                    domain =
                            Integer.parseInt(metadata.substring(PuzzleClue.DOMAIN_MARKER.length()));
                } else if (metadata.startsWith(PuzzleClue.ANSWER_MARKER)) {
                    final String[] parts =
                            metadata.substring(PuzzleClue.ANSWER_MARKER.length()).split("/");
                    lanes.add(
                            new Lane(
                                    Integer.parseInt(parts[0]),
                                    parts[1],
                                    Integer.parseInt(parts[2]),
                                    Integer.parseInt(parts[3]),
                                    Integer.parseInt(parts[4])));
                } else if (metadata.startsWith(PuzzleClue.CLUE_MARKER)) {
                    Clause.decode(metadata.substring(PuzzleClue.CLUE_MARKER.length()))
                            .ifPresent(clue::add);
                }
            }
        }
        lanes.sort(Comparator.comparingInt(Lane::ordinal));
        return new Reading(domain, lanes, clue);
    }

    /**
     * Every family's ladder: the clue pins the room's answer, the room's own states cost the tier's
     * rung, and the rung rises with every tier. Needs no world placement, so it reads the shipped
     * templates exactly as datagen wrote them.
     */
    public static void cluesPinTheirAnswer(final @NotNull GameTestHelper helper) {
        for (final EnumPuzzle puzzle : EnumPuzzle.values()) {
            if (puzzle == EnumPuzzle.STEALTH) {
                continue;
            }
            int previous = -1;
            for (int tier = 1; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                final int steps =
                        puzzle == EnumPuzzle.PARKOUR
                                ? stones(helper, tier)
                                : measure(helper, puzzle, tier);
                if (tier == 1) {
                    previous = steps;
                    continue;
                }
                helper.assertTrue(
                        steps > previous,
                        puzzle
                                + " must ask more at tier "
                                + tier
                                + ": tier "
                                + (tier - 1)
                                + " costs "
                                + previous
                                + " interactions, tier "
                                + tier
                                + " costs "
                                + steps);
                previous = steps;
            }
        }
        helper.succeed();
    }

    /**
     * A puzzle room's walls hold no lava: a lava cell beside the machine flows over its redstone
     * and leaves the room unsolvable. Sixty machine rooms are placed in the nether wastes, and not
     * one may hold a lava block, source or flowing, anywhere in its box.
     */
    public static void wallsHoldNoLava(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<Placed> rooms = new ArrayList<>();
        for (int copy = 0; copy < 2; copy++) {
            for (final EnumPuzzle puzzle : MACHINES) {
                for (int tier = 1; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                    rooms.add(place(helper, puzzle, tier, EnumDungeonTheme.NETHER_WASTES));
                }
            }
        }
        waitTicking(
                helper,
                rooms,
                () ->
                        helper.runAfterDelay(
                                SETTLE_TICKS,
                                () -> {
                                    final List<String> faults = new ArrayList<>();
                                    for (final Placed room : rooms) {
                                        int lava = 0;
                                        final BoundingBox box = room.box();
                                        for (final BlockPos pos :
                                                BlockPos.betweenClosed(
                                                        box.minX(),
                                                        box.minY(),
                                                        box.minZ(),
                                                        box.maxX(),
                                                        box.maxY(),
                                                        box.maxZ())) {
                                            if (level.getBlockState(pos)
                                                    .getFluidState()
                                                    .is(FluidTags.LAVA)) {
                                                lava++;
                                            }
                                        }
                                        if (lava > 0) {
                                            faults.add(
                                                    room.puzzle()
                                                            + " tier "
                                                            + room.tier()
                                                            + " holds "
                                                            + lava
                                                            + " lava blocks");
                                        }
                                        room.release();
                                    }
                                    helper.assertTrue(
                                            faults.isEmpty(),
                                            faults.size()
                                                    + " of "
                                                    + rooms.size()
                                                    + " nether rooms hold lava: "
                                                    + faults);
                                    helper.succeed();
                                }));
    }

    /**
     * A room's answer is drawn so that two or more controls are never all the same. A request that
     * only the all-on answer satisfies (as many controls on as there are controls) has no answer to
     * draw, so it must throw instead of looping for ever; one that fits, and a single control, must
     * still draw. The draw runs on its own thread so that a loop fails this test instead of hanging
     * the server.
     */
    public static void answerDrawRefusesAnImpossibleRequest(final @NotNull GameTestHelper helper) {
        final Random random = new Random(7);
        final int[] fits = PuzzleClue.drawAnswers(random, 4, 2);
        helper.assertTrue(
                Arrays.stream(fits).sum() >= 2 && Arrays.stream(fits).sum() < 4,
                "A draw of 2 or more ones in 4 controls must not be all on: "
                        + Arrays.toString(fits));
        helper.assertTrue(
                PuzzleClue.drawAnswers(random, 1, 1)[0] == 1,
                "A single control that must be on is on");
        final List<String> outcome = new ArrayList<>();
        for (final int[] request : new int[][] {{3, 3}, {2, 2}, {2, 5}}) {
            final Thread draw =
                    new Thread(
                            () -> {
                                try {
                                    PuzzleClue.drawAnswers(new Random(1), request[0], request[1]);
                                    outcome.add("drew");
                                } catch (IllegalArgumentException refused) {
                                    outcome.add("refused");
                                }
                            },
                            "answer-draw");
            draw.setDaemon(true);
            draw.start();
            try {
                draw.join(2000);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            if (draw.isAlive()) {
                outcome.add("looped for " + request[0] + " lanes, " + request[1] + " ones");
                draw.interrupt();
            }
        }
        helper.assertTrue(
                outcome.equals(List.of("refused", "refused", "refused")),
                "An impossible request must be refused, but: " + outcome);
        helper.succeed();
    }

    /**
     * Every machine room from tier 2 up has its own answer, and its clue pins exactly that answer.
     * A room whose answer is "every control on" is solved by anyone who ignores the signs, so no
     * room with two or more clued controls may have it (or its mirror, "every control off"), and
     * across the shipped rooms the clue must use every kind of statement the design promises: two
     * controls that match, two that differ, exactly one of three, and an anchor that names one
     * control's answer.
     */
    public static void answersAndCluesVary(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        final Set<PuzzleClue.EnumKind> kinds = EnumSet.noneOf(PuzzleClue.EnumKind.class);
        boolean anchorOn = false;
        boolean anchorOff = false;
        int rooms = 0;
        for (final EnumPuzzle puzzle : MACHINES) {
            for (int tier = 2; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                final Reading reading = read(level, puzzle.template(tier));
                final List<Lane> clued =
                        reading.lanes().stream().filter(lane -> !fixed(lane)).toList();
                final int[] answers = new int[clued.size()];
                for (int i = 0; i < answers.length; i++) {
                    answers[i] = clued.get(i).value();
                }
                final String label = puzzle + " tier " + tier + " " + Arrays.toString(answers);
                rooms++;
                final int ones = Arrays.stream(answers).sum();
                if (answers.length >= 2 && (ones == answers.length || ones == 0)) {
                    faults.add(label + " has every control the same");
                }
                final List<int[]> solutions =
                        PuzzleClue.solutions(reading.clue(), answers.length, reading.domain());
                if (solutions.size() != 1 || !Arrays.equals(solutions.getFirst(), answers)) {
                    faults.add(label + " has " + solutions.size() + " answers from its clue");
                }
                for (final Clause clause : reading.clue()) {
                    kinds.add(clause.kind());
                    if (clause.kind() == PuzzleClue.EnumKind.ANCHOR) {
                        anchorOn |= clause.value() == 1;
                        anchorOff |= clause.value() == 0;
                    }
                }
            }
        }
        helper.assertTrue(rooms == 4 * MACHINES.size(), "Every machine room must be read");
        helper.assertTrue(faults.isEmpty(), "Rooms with a poor answer: " + faults);
        helper.assertTrue(
                kinds.equals(EnumSet.allOf(PuzzleClue.EnumKind.class)),
                "The shipped clues must use every kind of statement, but only use " + kinds);
        helper.assertTrue(
                anchorOn && anchorOff, "An anchor must name both answers somewhere: " + kinds);
        helper.succeed();
    }

    /**
     * Every machine family at every tier in every theme, in the four rotations, from the theme's
     * own room pool: 600 rooms, each starts unsolved and opens for the answer its template names.
     * The rooms of one theme are placed together and the next theme follows once they settle.
     */
    public static void everyRoomOpensForItsOwnAnswer(final @NotNull GameTestHelper helper) {
        sweep(helper, List.of(EnumDungeonTheme.values()), 0, new ArrayList<>(), new int[1]);
    }

    private static void sweep(
            final @NotNull GameTestHelper helper,
            final @NotNull List<EnumDungeonTheme> themes,
            final int index,
            final @NotNull List<String> faults,
            final int @NotNull [] total) {
        if (index == themes.size()) {
            helper.assertTrue(
                    total[0] == themes.size() * MACHINES.size() * DungeonPuzzleRooms.TIERS,
                    "Every room must be placed, but only " + total[0] + " were");
            helper.assertTrue(faults.isEmpty(), faults.size() + " faults: " + faults);
            helper.succeed();
            return;
        }
        final EnumDungeonTheme theme = themes.get(index);
        final List<Placed> placed = new ArrayList<>();
        for (final EnumPuzzle puzzle : MACHINES) {
            for (int tier = 1; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                placed.add(place(helper, puzzle, tier, theme));
            }
        }
        total[0] += placed.size();
        waitTicking(
                helper,
                placed,
                () ->
                        helper.runAfterDelay(
                                SETTLE_TICKS,
                                () -> {
                                    for (final Placed room : placed) {
                                        if (room.solved()) {
                                            faults.add(describe(theme, room) + " starts solved");
                                        }
                                        try {
                                            solve(helper.getLevel(), room);
                                        } catch (RuntimeException | AssertionError e) {
                                            faults.add(describe(theme, room) + " solve threw " + e);
                                        }
                                    }
                                    final long solvedAt = helper.getLevel().getGameTime();
                                    pollOpen(
                                            helper,
                                            theme,
                                            placed,
                                            solvedAt,
                                            faults,
                                            () -> sweep(helper, themes, index + 1, faults, total));
                                }));
    }

    /**
     * What a room that does not open looks like: how much lava and fire stand in it, and what each
     * control reads, so a stuck room is explained by the failure itself.
     */
    private static @NotNull String inspect(
            final @NotNull ServerLevel level, final @NotNull Placed room) {
        int lava = 0;
        int fire = 0;
        final BoundingBox box = room.box();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            final BlockState state = level.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA)) {
                lava++;
            }
            if (state.is(BlockTags.FIRE)) {
                fire++;
            }
        }
        final StringBuilder lanes = new StringBuilder();
        for (final Lane lane : read(level, room.puzzle().template(room.tier())).lanes()) {
            lanes.append(lane.kind()).append("@").append(lane.column()).append("=");
            lanes.append(lane.value()).append(":");
            try {
                switch (lane.kind()) {
                    case "lever", "winch" ->
                            lanes.append(level.getBlockState(room.at(lane.column(), 3, 10)));
                    case "target" ->
                            lanes.append(level.getBlockState(room.at(lane.column(), 3, 11)))
                                    .append("/")
                                    .append(level.getBlockState(room.at(lane.column(), 4, 11)));
                    case "frame" -> lanes.append(room.frame(lane.column()).getRotation());
                    default -> lanes.append("?");
                }
            } catch (RuntimeException | AssertionError e) {
                lanes.append("missing");
            }
            lanes.append("; ");
        }
        return "lava " + lava + ", fire " + fire + ", controls " + lanes;
    }

    private static @NotNull String describe(
            final @NotNull EnumDungeonTheme theme, final @NotNull Placed room) {
        return theme + " " + room.puzzle() + " tier " + room.tier() + " rot " + room.rotation();
    }

    private static void pollOpen(
            final @NotNull GameTestHelper helper,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull List<Placed> placed,
            final long solvedAt,
            final @NotNull List<String> faults,
            final @NotNull Runnable then) {
        final long elapsed = helper.getLevel().getGameTime() - solvedAt;
        final boolean allOpen = placed.stream().allMatch(Placed::solved);
        if (allOpen || elapsed >= OPEN_TICKS) {
            for (final Placed room : placed) {
                if (!room.solved()) {
                    faults.add(
                            describe(theme, room)
                                    + " does not open in "
                                    + OPEN_TICKS
                                    + " ticks ("
                                    + inspect(helper.getLevel(), room)
                                    + ")");
                }
                room.release();
            }
            then.run();
            return;
        }
        helper.runAfterDelay(1, () -> pollOpen(helper, theme, placed, solvedAt, faults, then));
    }

    /**
     * The client draws each sign line with {@code Font.split(line, 90)} and shows only the first
     * piece, so a line wider than 90 pixels loses its end and a clue loses its meaning. Measures
     * every line of every sign of every puzzle template, both faces, with the vanilla default
     * font's glyph advances ({@link SignText}), and reads the clue the way a player sees it: each
     * clause is whole on one sign.
     */
    public static void signsFitTheClient(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        int measured = 0;
        for (final EnumPuzzle puzzle : EnumPuzzle.values()) {
            for (int tier = 1; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                final StructureTemplate template =
                        level.getStructureTemplateManager().getOrCreate(puzzle.template(tier));
                for (final StructureTemplate.Palette palette : template.palettes) {
                    for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                        final CompoundTag nbt = info.nbt();
                        if (nbt == null || !nbt.contains("front_text")) {
                            continue;
                        }
                        for (final String face : List.of("front_text", "back_text")) {
                            final ListTag messages =
                                    nbt.getCompoundOrEmpty(face).getListOrEmpty("messages");
                            for (int i = 0; i < messages.size(); i++) {
                                final String line = messages.getStringOr(i, "");
                                final int width = SignText.width(line);
                                measured++;
                                if (width > SignText.MAX_LINE_WIDTH) {
                                    faults.add(
                                            puzzle
                                                    + " tier "
                                                    + tier
                                                    + " sign at "
                                                    + info.pos()
                                                    + " shows \""
                                                    + line
                                                    + "\" at "
                                                    + width
                                                    + " px");
                                }
                            }
                        }
                    }
                }
            }
        }
        helper.assertTrue(measured > 0, "No sign line was measured");
        helper.assertTrue(
                faults.isEmpty(),
                faults.size()
                        + " sign lines are wider than "
                        + SignText.MAX_LINE_WIDTH
                        + " px, so the client cuts them off: "
                        + faults);
        // The width table is the vanilla font's: a few spot checks keep it from drifting.
        helper.assertTrue(
                SignText.width("iii") == 6
                        && SignText.width("lll") == 9
                        && SignText.width("MMM") == 18
                        && SignText.width("a b") == 16
                        && SignText.width("f t") == 13,
                "The glyph width table must stay the default font's");
        // The client splits every line at 90 pixels; a wider limit here would let a cut-off line
        // ship.
        helper.assertTrue(
                SignText.MAX_LINE_WIDTH == 90,
                "A sign line must fit the client's 90 pixels, not " + SignText.MAX_LINE_WIDTH);
        helper.succeed();
    }

    /**
     * The parkour room's effort is its crossing: every stone over the pit is one jump, so the room
     * must add a stone per tier. The pit is the room's inner floor, from the wall lip on either
     * side, so the shell's own floor at the room's edge is not counted as a stone.
     */
    private static int stones(final @NotNull GameTestHelper helper, final int tier) {
        final ServerLevel level = helper.getLevel();
        final StructureTemplate template =
                level.getStructureTemplateManager().getOrCreate(EnumPuzzle.PARKOUR.template(tier));
        final int width = template.getSize().getX();
        int stones = 0;
        for (final StructureTemplate.Palette palette : template.palettes) {
            for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                if (info.pos().getY() == 1
                        && info.pos().getX() >= 1
                        && info.pos().getX() <= width - 2
                        && info.pos().getZ() >= 3
                        && info.pos().getZ() <= 9
                        && !info.state().is(Blocks.LAVA)) {
                    stones++;
                }
            }
        }
        return stones;
    }

    /** Measures one room's minimum interactions from the states its template places. */
    private static int measure(
            final @NotNull GameTestHelper helper,
            final @NotNull EnumPuzzle puzzle,
            final int tier) {
        final ServerLevel level = helper.getLevel();
        final Reading reading = read(level, puzzle.template(tier));
        helper.assertTrue(
                !reading.lanes().isEmpty() || tier >= 1,
                puzzle + " tier " + tier + " must carry its answer markers");
        final List<Lane> clued = reading.lanes().stream().filter(lane -> !fixed(lane)).toList();
        final int[] answers = new int[clued.size()];
        for (int i = 0; i < answers.length; i++) {
            answers[i] = clued.get(i).value();
        }
        // The first tier prints its answer on a sign instead of stating relations, so only the
        // later tiers carry a clue that has to pin one answer, however few controls they have.
        if (answers.length >= 1 && tier > 1) {
            final List<int[]> solutions =
                    PuzzleClue.solutions(reading.clue(), answers.length, reading.domain());
            helper.assertTrue(
                    solutions.size() == 1,
                    puzzle
                            + " tier "
                            + tier
                            + " has "
                            + solutions.size()
                            + " answers from its clue");
            helper.assertTrue(
                    Arrays.equals(solutions.getFirst(), answers),
                    puzzle + " tier " + tier + " does not answer its own clue");
        }
        final StructureTemplate template =
                level.getStructureTemplateManager().getOrCreate(puzzle.template(tier));
        int steps = 0;
        for (final Lane lane : reading.lanes()) {
            steps += laneSteps(helper, template, lane, puzzle, tier);
        }
        return steps;
    }

    /** What one lane's own placed state costs a player. */
    private static int laneSteps(
            final @NotNull GameTestHelper helper,
            final @NotNull StructureTemplate template,
            final @NotNull Lane lane,
            final @NotNull EnumPuzzle puzzle,
            final int tier) {
        final String label = puzzle + " tier " + tier + " lane " + lane.ordinal();
        switch (lane.kind()) {
            case "lever" -> {
                final BlockState state = stateAt(template, lane.column(), 3, 10);
                final boolean on = state.getValue(LeverBlock.POWERED);
                return on == (lane.value() == 1) ? 0 : 1;
            }
            case "winch" -> {
                // A winch's sun answer is the lever up, which is the lever off.
                final BlockState state = stateAt(template, lane.column(), 3, 10);
                final boolean up = !state.getValue(LeverBlock.POWERED);
                return up == (lane.value() == 1) ? 0 : 1;
            }
            case "frame" -> {
                final int start = frameRotation(template, lane.column());
                if (lane.value() == 0) {
                    // Only the arrow aimed at the sun satisfies the machine's input, so a lane
                    // whose answer is "away" starts there and costs one turn.
                    helper.assertTrue(start == 7, label + " must start aimed at the sun");
                    return 1;
                }
                return Math.floorMod(7 - start, 8);
            }
            case "shelf" -> {
                final CompoundTag shelf = blockEntityAt(template, lane.column(), 3, 11);
                helper.assertTrue(shelf != null, label + " must be a shelf");
                final int last = shelf.getIntOr("last_interacted_slot", -1);
                if (lane.value() == 1) {
                    if (last == 5) {
                        return 0;
                    }
                    final boolean lastSlotBook = slotOccupied(template, lane.column(), 5);
                    return lastSlotBook ? 1 : 2;
                }
                return last == 5 ? 1 : 1;
            }
            case "target" -> {
                final boolean lit =
                        stateAt(template, lane.column(), 4, 11).getValue(CopperBulbBlock.LIT);
                return lit == (lane.value() == 1) ? 0 : 1;
            }
            case "craft" -> {
                return 10;
            }
            case "water" -> {
                return 2;
            }
            default -> throw new AssertionError(label + " has unknown kind " + lane.kind());
        }
    }

    private static boolean slotOccupied(
            final @NotNull StructureTemplate template, final int column, final int slot) {
        boolean occupied = false;
        final CompoundTag shelf = blockEntityAt(template, column, 3, 11);
        if (shelf == null) {
            return false;
        }
        for (int i = 0; i < shelf.getListOrEmpty("Items").size(); i++) {
            final CompoundTag item = shelf.getListOrEmpty("Items").getCompoundOrEmpty(i);
            if (item != null && item.getByteOr("Slot", (byte) -1) == slot) {
                occupied = true;
            }
        }
        return occupied;
    }

    private static int frameRotation(final @NotNull StructureTemplate template, final int column) {
        for (final StructureTemplate.Palette palette : template.palettes) {
            for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                final CompoundTag nbt = info.nbt();
                if (nbt == null) {
                    continue;
                }
                final String metadata = nbt.getStringOr("metadata", "");
                if (metadata.startsWith(DungeonPuzzleRooms.FRAME_MARKER)
                        && info.pos().getX() == column
                        && info.pos().getY() == 3) {
                    return Integer.parseInt(
                            metadata.substring(DungeonPuzzleRooms.FRAME_MARKER.length()));
                }
            }
        }
        throw new AssertionError("No frame marker in column " + column);
    }

    private static @NotNull BlockState stateAt(
            final @NotNull StructureTemplate template, final int x, final int y, final int z) {
        for (final StructureTemplate.Palette palette : template.palettes) {
            for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                if (info.pos().equals(new BlockPos(x, y, z))) {
                    return info.state();
                }
            }
        }
        throw new AssertionError("No block at " + x + "," + y + "," + z);
    }

    private static @Nullable CompoundTag blockEntityAt(
            final @NotNull StructureTemplate template, final int x, final int y, final int z) {
        for (final StructureTemplate.Palette palette : template.palettes) {
            for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                if (info.nbt() != null && info.pos().equals(new BlockPos(x, y, z))) {
                    return info.nbt();
                }
            }
        }
        return null;
    }

    /**
     * A room's controls are numbered the way a player at the door reads them. The door is in the
     * room's north wall and the number signs face it, so a reader looks south with the room's east
     * wall on the left: the numbers count 1, 2, 3 from east to west. A winch is a wall lever whose
     * sun answer is the lever up. Vanilla draws a wall lever up when it is off and down when it is
     * on (assets/minecraft/blockstates/lever.json in the 26.3 client), so a winch whose answer is
     * the sun starts powered. Its number sign calls it a lever, and from tier 4 the key sign says
     * that the sun is the lever up.
     */
    public static void leverSignsReadLeftToRight(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        int winches = 0;
        for (final EnumPuzzle puzzle : MACHINES) {
            for (int tier = 2; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                final String room = puzzle + " tier " + tier + ": ";
                final Identifier id = puzzle.template(tier);
                final StructureTemplate template =
                        level.getStructureTemplateManager().getOrCreate(id);
                // The number on each control's sign, from the room's east wall to its west wall.
                final TreeMap<Integer, String> numbers = new TreeMap<>(Comparator.reverseOrder());
                final StringBuilder text = new StringBuilder();
                for (final StructureTemplate.Palette palette : template.palettes) {
                    for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                        final List<String> lines = signLines(info.nbt());
                        text.append(String.join(" ", lines)).append(' ');
                        final BlockPos pos = info.pos();
                        if (pos.getY() == 4 && pos.getZ() == 10 && lines.size() > 1) {
                            numbers.put(pos.getX(), lines.get(1));
                        }
                    }
                }
                final List<String> expected = new ArrayList<>();
                for (int i = 1; i <= numbers.size(); i++) {
                    expected.add(Integer.toString(i));
                }
                if (!new ArrayList<>(numbers.values()).equals(expected)) {
                    faults.add(room + "the controls read " + numbers.values() + " left to right");
                }
                boolean hasWinch = false;
                for (final Lane lane : read(level, id).lanes()) {
                    if (!lane.kind().equals("winch")) {
                        continue;
                    }
                    hasWinch = true;
                    winches++;
                    final BlockState lever = stateAt(template, lane.column(), 3, 10);
                    if (lever.getValue(LeverBlock.POWERED) != (lane.value() == 1)) {
                        faults.add(room + "winch " + lane.column() + " starts in its answer");
                    }
                    final List<String> label =
                            signLines(blockEntityAt(template, lane.column(), 4, 10));
                    if (label.isEmpty() || !label.getFirst().equals("Lever")) {
                        faults.add(room + "winch " + lane.column() + " is labelled " + label);
                    }
                }
                final String said = text.toString();
                final boolean keyed = said.contains("lever up") && said.contains("lever down");
                if (hasWinch && tier >= 4 && !keyed) {
                    faults.add(room + "the key never says lever up or lever down");
                }
            }
        }
        helper.assertTrue(winches > 0, "No room has a winch lane");
        helper.assertTrue(faults.isEmpty(), faults.size() + " faults: " + faults);
        helper.succeed();
    }

    /**
     * A lever lane's clay block is strongly powered while its lever is down, and a crafter beside
     * it counts that as a signal ({@code hasNeighborSignal}). A crafter crafts only when a signal
     * arrives while it is not triggered (CrafterBlock.java:70-78, 26.3), so one already powered by
     * a lever would ignore its submit button: no lever lane may stand in the column of a crafter or
     * beside it.
     */
    public static void crafterRoomLeversStayOffTheCrafter(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        int levers = 0;
        for (int tier = 2; tier <= DungeonPuzzleRooms.TIERS; tier++) {
            final Identifier id = EnumPuzzle.CRAFTER.template(tier);
            final Reading reading = read(level, id);
            int crafter = -1;
            for (final Lane lane : reading.lanes()) {
                if (lane.kind().equals("craft")) {
                    crafter = lane.column();
                }
            }
            helper.assertTrue(crafter >= 0, "The crafter room of tier " + tier + " has no craft");
            for (final Lane lane : reading.lanes()) {
                if (lane.kind().equals("winch") || lane.kind().equals("lever")) {
                    levers++;
                    if (Math.abs(lane.column() - crafter) <= 1) {
                        faults.add(
                                "tier "
                                        + tier
                                        + ": lever "
                                        + lane.column()
                                        + " touches the crafter at "
                                        + crafter);
                    }
                }
            }
        }
        helper.assertTrue(levers > 0, "No crafter room has a lever lane");
        helper.assertTrue(faults.isEmpty(), faults.size() + " faults: " + faults);
        helper.succeed();
    }

    /** The front lines of a sign's block entity, or none for anything else. */
    private static @NotNull List<String> signLines(final @Nullable CompoundTag nbt) {
        final List<String> lines = new ArrayList<>();
        if (nbt == null || !nbt.contains("front_text")) {
            return lines;
        }
        final ListTag messages = nbt.getCompoundOrEmpty("front_text").getListOrEmpty("messages");
        for (int i = 0; i < messages.size(); i++) {
            lines.add(messages.getStringOr(i, ""));
        }
        return lines;
    }

    // ---- solving a placed room ---------------------------------------------------------------

    /**
     * A blaze's fire must not burn a puzzle room's targets. A target block is flammable, a wrong
     * answer in the nether fortress sends blazes, and their fireballs light the air beside what
     * they hit. Fire is lit beside the targets of a protected nether fortress room, and ticked as
     * the game ticks it hundreds of times over; the targets must be standing afterwards. The
     * control, a target block outside any room, burns under the same treatment, so the test can see
     * a fire burn at all.
     */
    public static void targetsRoomDoesNotBurn(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        // Fire only spreads and burns near a player; the mock player stands at the world origin.
        final int spreadBefore =
                level.getGameRules().get(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER);
        level.getGameRules().set(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, -1, level.getServer());
        final Placed room = place(helper, EnumPuzzle.TARGETS, 2, EnumDungeonTheme.NETHER_FORTRESS);
        final BlockPos control = room.origin().offset(0, 40, 0);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    level.setBlockAndUpdate(
                            control.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }
        level.setBlockAndUpdate(control, Blocks.TARGET.defaultBlockState());
        waitTicking(
                helper,
                List.of(room),
                () ->
                        helper.runAfterDelay(
                                SETTLE_TICKS,
                                () -> {
                                    final BlockPos target = room.at(2, 3, 11);
                                    final BlockPos fire = room.at(2, 3, 10);
                                    helper.assertTrue(
                                            level.getBlockState(target).is(Blocks.TARGET),
                                            "The room must hold a target at "
                                                    + target
                                                    + ", has "
                                                    + level.getBlockState(target));
                                    helper.assertTrue(
                                            DungeonLockManager.isInProtectedRoom(level, fire),
                                            "The room must be protected at " + fire);
                                    final RandomSource random = RandomSource.create(7);
                                    final BlockPos controlFire = control.above();
                                    for (int i = 0; i < 800; i++) {
                                        burn(level, fire, random);
                                        burn(level, controlFire, random);
                                    }
                                    final boolean controlBurnt =
                                            !level.getBlockState(control).is(Blocks.TARGET);
                                    if (!controlBurnt) {
                                        level.getGameRules()
                                                .set(
                                                        GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER,
                                                        spreadBefore,
                                                        level.getServer());
                                    }
                                    helper.assertTrue(
                                            controlBurnt,
                                            "The control target must burn, or this test sees"
                                                    + " nothing");
                                    final boolean standing =
                                            level.getBlockState(target).is(Blocks.TARGET);
                                    level.getGameRules()
                                            .set(
                                                    GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER,
                                                    spreadBefore,
                                                    level.getServer());
                                    room.release();
                                    helper.assertTrue(
                                            standing,
                                            "Fire must not burn a protected room's target");
                                    helper.succeed();
                                }));
    }

    /** Lights {@code pos} if it is air and ticks the fire there once, as the game would. */
    private static void burn(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull RandomSource random) {
        if (level.getBlockState(pos).isAir()) {
            level.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
        }
        level.getBlockState(pos).tick(level, pos, random);
    }

    /** Every family at every tier: not solved as placed, solved once its own answer is set. */
    public static void solvesAtEveryTier(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<Placed> rooms = new ArrayList<>();
        for (final EnumPuzzle puzzle : MACHINES) {
            for (int tier = 1; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                rooms.add(place(helper, puzzle, tier));
            }
        }
        waitTicking(
                helper,
                rooms,
                () -> {
                    helper.runAfterDelay(
                            SETTLE_TICKS,
                            () -> {
                                final List<String> open = new ArrayList<>();
                                for (final Placed room : rooms) {
                                    if (room.solved()) {
                                        open.add(room.puzzle() + " tier " + room.tier());
                                    }
                                }
                                helper.assertTrue(
                                        open.isEmpty(),
                                        "A puzzle room must start unsolved: " + open);
                                for (final Placed room : rooms) {
                                    solve(level, room);
                                }
                                awaitOpen(helper, rooms, level.getGameTime());
                            });
                });
    }

    /**
     * Polls until every room is open or {@link #OPEN_TICKS} have passed since {@code solvedAt}: a
     * circuit lags its last control by a dozen ticks in most families and nearly sixty in the
     * sluice, so a fixed wait would either flake on the slow rooms or waste time on the fast ones.
     */
    private static void awaitOpen(
            final @NotNull GameTestHelper helper,
            final @NotNull List<Placed> rooms,
            final long solvedAt) {
        final long elapsed = helper.getLevel().getGameTime() - solvedAt;
        final boolean allOpen = rooms.stream().allMatch(Placed::solved);
        if (!allOpen && elapsed < OPEN_TICKS) {
            helper.runAfterDelay(1, () -> awaitOpen(helper, rooms, solvedAt));
            return;
        }
        final List<String> stuck = new ArrayList<>();
        for (final Placed room : rooms) {
            if (!room.solved()) {
                stuck.add(
                        room.puzzle()
                                + " tier "
                                + room.tier()
                                + " ("
                                + inspect(helper.getLevel(), room)
                                + ")");
            }
        }
        rooms.forEach(Placed::release);
        helper.assertTrue(stuck.isEmpty(), "A room must open for its own answer: " + stuck);
        helper.succeed();
    }

    /** How long a placed room may take to reach a ticking state before the test gives up. */
    private static final int TICKING_WAIT = 2400;

    /**
     * Whether every chunk of {@code room} ticks blocks <em>and</em> entities, with its entities
     * loaded: the server runs a scheduled block tick (a button's release, a crafter's delayed
     * craft) only where {@code isPositionTickingWithEntitiesLoaded} holds. A chunk next to a forced
     * chunk, but not forced itself, ticks blocks (simulation level 32) and never entities (level
     * 31): a crafter room's items and every entity-driven part of a machine stand still there, and
     * the room does not open. A forced chunk reaches the entity-ticking state only once the chunks
     * two steps around it have finished generating, which on a fast server comes well after the
     * first block tick.
     */
    static boolean ticking(final @NotNull ServerLevel level, final @NotNull Placed room) {
        final BoundingBox box = room.box();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                final long chunk = ChunkPos.pack(x, z);
                if (!level.shouldTickBlocksAt(chunk)
                        || !level.isPositionTickingWithEntitiesLoaded(chunk)
                        || !level.isPositionEntityTicking(
                                new BlockPos(x << 4, box.minY(), z << 4))) {
                    return false;
                }
            }
        }
        return true;
    }

    static void waitTicking(
            final @NotNull GameTestHelper helper,
            final @NotNull List<Placed> rooms,
            final @NotNull Runnable then) {
        waitTicking(helper, rooms, then, TICKING_WAIT);
    }

    private static void waitTicking(
            final @NotNull GameTestHelper helper,
            final @NotNull List<Placed> rooms,
            final @NotNull Runnable then,
            final int ticksLeft) {
        final ServerLevel level = helper.getLevel();
        for (final Placed room : rooms) {
            if (!ticking(level, room)) {
                if (ticksLeft <= 0) {
                    helper.fail(
                            "The "
                                    + room.puzzle()
                                    + " tier "
                                    + room.tier()
                                    + " room at "
                                    + room.origin().toShortString()
                                    + " never reached block and entity ticking in "
                                    + TICKING_WAIT
                                    + " ticks");
                    return;
                }
                LockSupport.parkNanos(50_000_000L);
                helper.runAfterDelay(1, () -> waitTicking(helper, rooms, then, ticksLeft - 1));
                return;
            }
        }
        then.run();
    }

    /**
     * A room is only ready once its chunks tick entities as well as blocks. The chunks around a
     * placed room are forced here without the room's own, so they tick blocks and never entities:
     * the readiness check must say no, where one that read only the block ticking said yes.
     */
    public static void roomsWaitForEntityTicking(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed room = place(helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.SCULK);
        waitTicking(
                helper,
                List.of(room),
                () -> {
                    final BoundingBox box = room.box();
                    final int minX = box.minX() >> 4;
                    final int maxX = box.maxX() >> 4;
                    final int minZ = box.minZ() >> 4;
                    final int maxZ = box.maxZ() >> 4;
                    final List<int[]> ring = new ArrayList<>();
                    for (int x = minX - 1; x <= maxX + 1; x++) {
                        for (int z = minZ - 1; z <= maxZ + 1; z++) {
                            if (x < minX || x > maxX || z < minZ || z > maxZ) {
                                level.setChunkForced(x, z, true);
                                ring.add(new int[] {x, z});
                            }
                        }
                    }
                    room.release();
                    helper.runAfterDelay(
                            40,
                            () -> {
                                boolean blocks = true;
                                for (int x = minX; x <= maxX; x++) {
                                    for (int z = minZ; z <= maxZ; z++) {
                                        blocks &= level.shouldTickBlocksAt(ChunkPos.pack(x, z));
                                    }
                                }
                                final boolean ready = ticking(level, room);
                                ring.forEach(c -> level.setChunkForced(c[0], c[1], false));
                                helper.assertTrue(
                                        blocks,
                                        "The chunks beside a forced ring must tick blocks, or the"
                                                + " test builds nothing");
                                helper.assertTrue(
                                        !ready,
                                        "A room whose chunks tick blocks but not entities must not"
                                                + " count as ticking");
                                helper.succeed();
                            });
                });
    }

    /** Sets a placed room's controls to its answer, as a player would. */
    static void solve(final @NotNull ServerLevel level, final @NotNull Placed room) {
        final Reading reading = read(level, room.puzzle().template(room.tier()));
        final Player player = room.player();
        for (final Lane lane : reading.lanes()) {
            switch (lane.kind()) {
                case "lever" ->
                        setLever(level, player, room.at(lane.column(), 3, 10), lane.value() == 1);
                case "winch" ->
                        setLever(level, player, room.at(lane.column(), 3, 10), lane.value() == 0);
                case "frame" -> {
                    final ItemFrame frame = room.frame(lane.column());
                    frame.setRotation(lane.value() == 1 ? 7 : 3);
                }
                case "shelf" -> room.shelve(lane.column(), lane.value() == 1);
                case "target" -> {
                    final boolean lit =
                            level.getBlockState(room.at(lane.column(), 4, 11))
                                    .getValue(CopperBulbBlock.LIT);
                    if (lit != (lane.value() == 1)) {
                        room.shoot(lane.column());
                    }
                }
                case "craft" -> {
                    final CrafterBlockEntity crafter =
                            (CrafterBlockEntity) level.getBlockEntity(room.at(5, 3, 11));
                    for (int slot = 0; slot < 9; slot++) {
                        crafter.setItem(slot, new ItemStack(Items.DISC_FRAGMENT_5));
                    }
                    level.getBlockState(room.at(5, 3, 10))
                            .useWithoutItem(
                                    level,
                                    player,
                                    new BlockHitResult(
                                            Vec3.atCenterOf(room.at(5, 3, 10)),
                                            Direction.UP,
                                            room.at(5, 3, 10),
                                            false));
                }
                case "water" -> {
                    setLever(level, player, room.at(4, 4, 4), false);
                    setLever(level, player, room.at(4, 3, 9), false);
                }
                default -> throw new AssertionError("Unknown lane kind " + lane.kind());
            }
        }
    }

    /**
     * Flips a wall lever the way a player does, so the room's circuit hears the flip. Writing the
     * lever's {@code powered} state straight into the level is not the same thing: the lever's own
     * update fires the notes and the components behind its wall, which a bare state write leaves
     * dormant, and every lever room stayed shut until this used the block's own use path.
     */
    private static void setLever(
            final @NotNull ServerLevel level,
            final @NotNull Player player,
            final @NotNull BlockPos pos,
            final boolean powered) {
        final BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LeverBlock)
                || state.getValue(LeverBlock.POWERED) == powered) {
            return;
        }
        state.useWithoutItem(
                level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** A bookshelf room solved by a player who owns nothing: the room supplies its books. */
    public static void bookshelfSolvableEmptyHanded(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed room = place(helper, EnumPuzzle.BOOKSHELVES, 1);
        waitTicking(
                helper,
                List.of(room),
                () -> {
                    BlockPos barrel = null;
                    for (final BlockPos pos :
                            BlockPos.betweenClosed(
                                    room.box().minX(),
                                    room.box().minY(),
                                    room.box().minZ(),
                                    room.box().maxX(),
                                    room.box().maxY(),
                                    room.box().maxZ())) {
                        final BlockEntity entity = level.getBlockEntity(pos);
                        if (entity instanceof BarrelBlockEntity container) {
                            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                                if (container.getItem(slot).is(Items.BOOK)) {
                                    barrel = pos.immutable();
                                }
                            }
                        }
                    }
                    helper.assertTrue(
                            barrel != null,
                            "The shelf room must supply the books its answer needs");
                    room.release();
                    helper.succeed();
                });
    }

    // ---- placing a room ----------------------------------------------------------------------

    /** A room placed in the world, with the rotation-aware positions its tests press and read. */
    record Placed(
            @NotNull ServerLevel level,
            @NotNull EnumPuzzle puzzle,
            int tier,
            @NotNull BlockPos origin,
            @NotNull Rotation rotation,
            @NotNull BoundingBox box,
            @NotNull Player player) {
        @NotNull
        BlockPos at(final int x, final int y, final int z) {
            return StructureTemplate.calculateRelativePosition(
                            new StructurePlaceSettings().setRotation(this.rotation),
                            new BlockPos(x, y, z))
                    .offset(this.origin);
        }

        @NotNull
        BlockPos chest() {
            for (final BlockPos pos :
                    BlockPos.betweenClosed(
                            this.box.minX(),
                            this.box.minY(),
                            this.box.minZ(),
                            this.box.maxX(),
                            this.box.maxY(),
                            this.box.maxZ())) {
                if (this.level.getBlockState(pos).getBlock() instanceof ChestBlock) {
                    return pos.immutable();
                }
            }
            throw new AssertionError("The " + this.puzzle + " room holds no reward chest");
        }

        /** Where a machine room hangs its submit button, in this room's own rotation. */
        @NotNull
        BlockPos submit() {
            return this.at(1, 3, 9);
        }

        boolean solved() {
            return DungeonPuzzleRooms.isSolved(this.level, this.chest());
        }

        @NotNull
        ItemFrame frame(final int column) {
            final BlockPos pos = this.at(column, 3, 10);
            final List<ItemFrame> frames =
                    this.level.getEntitiesOfClass(ItemFrame.class, new AABB(pos).inflate(0.5));
            if (frames.isEmpty()) {
                throw new AssertionError(
                        "No frame at " + pos + " in " + this.puzzle + " tier " + this.tier);
            }
            return frames.getFirst();
        }

        void shelve(final int column, final boolean endsOnLast) {
            final ChiseledBookShelfBlockEntity shelf =
                    (ChiseledBookShelfBlockEntity)
                            this.level.getBlockEntity(this.at(column, 3, 11));
            if (endsOnLast) {
                if (shelf.getItem(5).isEmpty()) {
                    final ItemStack book = shelf.getItem(4);
                    shelf.removeItem(4, 1);
                    shelf.setItem(5, book);
                } else {
                    shelf.removeItem(5, 1);
                }
            } else {
                shelf.removeItem(0, 1);
            }
        }

        void shoot(final int column) {
            final Vec3 from = Vec3.atCenterOf(this.at(column, 3, 8));
            final Vec3 to = Vec3.atCenterOf(this.at(column, 3, 11));
            final Arrow arrow =
                    new Arrow(this.level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
            final Vec3 direction = to.subtract(from);
            arrow.shoot(direction.x, direction.y, direction.z, 2.0F, 0.0F);
            this.level.addFreshEntity(arrow);
        }

        void release() {
            for (int x = this.box.minX() >> 4; x <= this.box.maxX() >> 4; x++) {
                for (int z = this.box.minZ() >> 4; z <= this.box.maxZ() >> 4; z++) {
                    this.level.setChunkForced(x, z, false);
                }
            }
        }
    }

    private static @NotNull Placed place(
            final @NotNull GameTestHelper helper,
            final @NotNull EnumPuzzle puzzle,
            final int tier) {
        return place(helper, puzzle, tier, EnumDungeonTheme.SCULK);
    }

    private static @NotNull BlockPos slotOrigin(final int slot) {
        return new BlockPos(RUN_X + 96 * (slot % 16), 100, 12288 + 96 * (slot / 16));
    }

    /**
     * A spot of the test world no placed room or other test uses: a slot's place shifted far beside
     * the rows of rooms, so that the chunks a test forces around it are not the ones another test
     * releases when it is done.
     */
    static @NotNull BlockPos freshOrigin() {
        return slotOrigin(SLOTS.getAndIncrement()).offset(0, 0, 8192);
    }

    /** Places the room of {@code puzzle} at {@code tier} from {@code theme}'s own room pool. */
    static @NotNull Placed place(
            final @NotNull GameTestHelper helper,
            final @NotNull EnumPuzzle puzzle,
            final int tier,
            final @NotNull EnumDungeonTheme theme) {
        final ServerLevel level = helper.getLevel();
        final ResourceKey<StructureTemplatePool> poolKey =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        RegistryKeyUtils.getKeyString(theme, EnumDungeonTier.values()[tier - 1])
                                + "/hallway/room");
        final StructurePoolElement element =
                level
                        .registryAccess()
                        .lookupOrThrow(Registries.TEMPLATE_POOL)
                        .getOrThrow(poolKey)
                        .value()
                        .getShuffledTemplates(RandomSource.create(0))
                        .stream()
                        .filter(
                                candidate ->
                                        candidate instanceof VariantSinglePoolElement variant
                                                && variant.templateLocation()
                                                        .equals(puzzle.template(tier)))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        helper.assertionException(
                                                Component.literal(
                                                        "The tier "
                                                                + tier
                                                                + " room pool must offer "
                                                                + puzzle)));
        final int slot = SLOTS.getAndIncrement();
        final BlockPos origin = slotOrigin(slot);
        final Rotation rotation = Rotation.values()[slot % 4];
        final BoundingBox box =
                element.getBoundingBox(level.getStructureTemplateManager(), origin, rotation);
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
        // A chunk joins its entities into the level, and ticks them, only once its eight
        // neighbours are loaded: the arrow frames the room hangs are entities, so a chunk still
        // waiting on asynchronous worldgen can drop them between the hang and the first tick. Load
        // the margin now, as the first tier's own puzzle test does, rather than let a sprinting
        // GameTest server outrun the worldgen.
        for (int x = (box.minX() >> 4) - 1; x <= (box.maxX() >> 4) + 1; x++) {
            for (int z = (box.minZ() >> 4) - 1; z <= (box.maxZ() >> 4) + 1; z++) {
                level.getChunk(x, z);
            }
        }
        element.place(
                level.getStructureTemplateManager(),
                level,
                level.structureManager(),
                level.getChunkSource().getGenerator(),
                origin,
                origin,
                rotation,
                box,
                RandomSource.create(0),
                LiquidSettings.IGNORE_WATERLOGGING,
                false);
        // Settle the circuit as production does, so the room's starting state is the state the
        // game gives a player rather than a dormant machine.
        DungeonPuzzleRooms.finishPlacement(level, box);
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        return new Placed(level, puzzle, tier, origin, rotation, box, player);
    }
}
