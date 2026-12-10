package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.PuzzleLadderGameTests.Placed;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobTiers;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockSaveData;
import com.github.brainage04.procedural_dungeon.lock.PuzzleWrongAnswers;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms.EnumPuzzle;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedPlacementContext;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * The price of a wrong answer. Every machine room carries a submit button; pressing it while the
 * room's mechanism still refuses its chest sends a wave of the dungeon theme's spawner mobs, two at
 * the first tier up to ten at the fifth, at most one wave a minute per room. The wave drops no loot
 * and awards no experience, and the button is gone once the room is solved.
 */
public enum PuzzleWrongAnswerGameTests {
    ;

    /** The index of the nether room in the wave-size test: after the five sculk tiers. */
    private static final int NETHER_ROOM = DungeonPuzzleRooms.TIERS;

    /** A press of a right answer is answered within a few ticks. */
    private static final int SUBMITTED = 5;

    /** A press is judged this long after it; the wave is there a few ticks after that. */
    private static final int JUDGED = PuzzleWrongAnswers.JUDGE_TICKS + 5;

    /** The families whose rooms carry a submit button. */
    private static final @NotNull List<EnumPuzzle> MACHINES =
            List.of(
                    EnumPuzzle.FRAMES,
                    EnumPuzzle.BOOKSHELVES,
                    EnumPuzzle.TARGETS,
                    EnumPuzzle.CHORD,
                    EnumPuzzle.SLUICE,
                    EnumPuzzle.CRAFTER);

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        final List<DungeonGameTestSuite.TestCase> tests = new ArrayList<>();
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_wave_grows_with_the_tier",
                        PuzzleWrongAnswerGameTests::waveGrowsWithTheTier));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_cools_down_per_room",
                        PuzzleWrongAnswerGameTests::coolsDownPerRoom));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_cooldown_is_saved",
                        PuzzleWrongAnswerGameTests::cooldownIsSaved));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_wave_drops_nothing",
                        PuzzleWrongAnswerGameTests::waveDropsNothing));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_correct_answer_is_not_punished",
                        PuzzleWrongAnswerGameTests::correctAnswerIsNotPunished));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_right_answer_opens_only_on_submit",
                        PuzzleWrongAnswerGameTests::rightAnswerOpensOnlyOnSubmit));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_room_without_a_button_opens_on_its_mechanism",
                        PuzzleWrongAnswerGameTests::roomWithoutAButtonOpensOnItsMechanism));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_repeat_press_keeps_the_judging_time",
                        PuzzleWrongAnswerGameTests::repeatPressKeepsTheJudgingTime));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_live_count_reaches_sixteen_blocks",
                        PuzzleWrongAnswerGameTests::liveCountReachesSixteenBlocks));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_no_rule_turns_a_block_into_a_fluid",
                        PuzzleWrongAnswerGameTests::noRuleTurnsABlockIntoAFluid));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_live_wave_is_capped",
                        PuzzleWrongAnswerGameTests::liveWaveIsCapped));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_button_leaves_a_solved_room",
                        PuzzleWrongAnswerGameTests::buttonLeavesASolvedRoom));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_button_ignores_arrows",
                        PuzzleWrongAnswerGameTests::buttonIgnoresArrows));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_button_never_rots",
                        PuzzleWrongAnswerGameTests::buttonNeverRots));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_templates_carry_one_button",
                        PuzzleWrongAnswerGameTests::templatesCarryOneButton));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_every_theme_has_wave_mobs",
                        PuzzleWrongAnswerGameTests::everyThemeHasWaveMobs));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_tolls_the_room_awake",
                        PuzzleWrongAnswerGameTests::wrongAnswerTollsTheRoomAwake));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_wake_hardens_with_the_tier",
                        PuzzleWrongAnswerGameTests::wakeHardensWithTheTier));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_chest_refuses_right_and_wrong_alike_before_submit",
                        PuzzleWrongAnswerGameTests::chestRefusesRightAndWrongAlikeBeforeSubmit));
        tests.add(
                new DungeonGameTestSuite.TestCase(
                        "puzzle_wrong_answer_weakens_and_slows_the_room",
                        PuzzleWrongAnswerGameTests::wrongAnswerWeakensAndSlowsTheRoom));
        return tests;
    }

    // ---- the wave -----------------------------------------------------------------------------

    /**
     * Each tier sends its own number of mobs: two per tier. The mobs are the room tier's own pool,
     * they stand inside the room, and pressing the button never opens the chest. The room records
     * the tier of its template and the theme of its variant, so a room placed by production sends
     * the right wave without a test telling it which.
     */
    public static void waveGrowsWithTheTier(final @NotNull GameTestHelper helper) {
        // The sculk rooms are tiers 1 to 5, in order; the room after them is a nether one.
        final ServerLevel level = helper.getLevel();
        final List<Placed> rooms = new ArrayList<>();
        for (int tier = 1; tier <= DungeonPuzzleRooms.TIERS; tier++) {
            rooms.add(
                    PuzzleLadderGameTests.place(
                            helper, EnumPuzzle.FRAMES, tier, EnumDungeonTheme.SCULK));
        }
        rooms.add(
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.NETHER_WASTES));
        PuzzleLadderGameTests.waitTicking(
                helper,
                rooms,
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    for (int i = 0; i < rooms.size(); i++) {
                                        final Placed room = rooms.get(i);
                                        final DungeonLockSaveData.PuzzleRoom record =
                                                record(helper, level, room);
                                        final String theme =
                                                i == NETHER_ROOM ? "nether_wastes" : "sculk";
                                        helper.assertTrue(
                                                record.tier() == room.tier()
                                                        && record.theme().equals(theme)
                                                        && record.submit().isPresent()
                                                        && record.submit().get()
                                                                == room.submit().asLong(),
                                                "A placed room must record its tier, theme and"
                                                        + " button: "
                                                        + record
                                                        + " for tier "
                                                        + room.tier()
                                                        + " "
                                                        + theme);
                                        helper.assertTrue(
                                                level.getBlockState(room.submit())
                                                        .is(DungeonPuzzleRooms.SUBMIT_BUTTON),
                                                "An unsolved room must carry its submit button: "
                                                        + describe(level, room));
                                        helper.assertTrue(
                                                waves(level, room).isEmpty(),
                                                "A fresh room must hold no wave mobs");
                                        press(helper, level, room);
                                    }
                                    helper.runAfterDelay(
                                            JUDGED,
                                            () -> {
                                                for (final Placed room : rooms) {
                                                    checkWave(helper, level, room);
                                                }
                                                helper.runAfterDelay(
                                                        PuzzleLadderGameTests.SETTLE_TICKS,
                                                        () -> {
                                                            for (final Placed room : rooms) {
                                                                helper.assertTrue(
                                                                        !room.solved(),
                                                                        "Pressing submit must"
                                                                                + " never solve a"
                                                                                + " room");
                                                                room.release();
                                                            }
                                                            helper.succeed();
                                                        });
                                            });
                                }));
    }

    private static void checkWave(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed room) {
        final DungeonLockSaveData.PuzzleRoom record = record(helper, level, room);
        final EnumDungeonTheme theme = EnumDungeonTheme.find(record.theme()).orElseThrow();
        final List<String> allowed = new ArrayList<>();
        for (final EnumDungeonTheme.WeightedEntitySpec spec :
                DungeonMobTiers.pool(theme, room.tier())) {
            allowed.add(spec.entity());
        }
        final List<Mob> wave = waves(level, room);
        helper.assertTrue(
                wave.size() == 2 * room.tier(),
                "Tier "
                        + room.tier()
                        + " "
                        + record.theme()
                        + " must send "
                        + 2 * room.tier()
                        + " mobs, sent "
                        + wave.size()
                        + " (difficulty "
                        + level.getDifficulty()
                        + ")");
        for (final Mob mob : wave) {
            final String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
            helper.assertTrue(
                    allowed.contains(id),
                    "A " + record.theme() + " wave may only hold " + allowed + ", held " + id);
            helper.assertTrue(
                    room.box().isInside(mob.blockPosition()),
                    "A wave mob must stand inside its room: " + mob.blockPosition());
        }
    }

    // ---- the cooldown -------------------------------------------------------------------------

    /** The wave mobs a test has counted already, so a wave is measured by its new mobs alone. */
    private static final class Seen {
        private final @NotNull Set<UUID> counted = new HashSet<>();

        /** How many wave mobs of {@code room} appeared since the last look. */
        int fresh(final @NotNull ServerLevel level, final @NotNull Placed room) {
            int fresh = 0;
            for (final Mob mob : waves(level, room)) {
                if (this.counted.add(mob.getUUID())) {
                    fresh++;
                }
            }
            return fresh;
        }
    }

    /**
     * A room sends one wave a minute and no more: a second press inside the minute does nothing,
     * and does not restart the minute either, a button still held down when the minute ends is the
     * press already refused, a fresh press once the minute is over sends the wave again, and
     * another room's cooldown is its own. Mobs wander out of the doorway in a minute, so a wave is
     * counted by the mobs that appear, not by the mobs that stay.
     */
    public static void coolsDownPerRoom(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        helper.assertTrue(
                PuzzleWrongAnswers.COOLDOWN_TICKS == 20 * 60,
                "The cooldown must be one minute, was " + PuzzleWrongAnswers.COOLDOWN_TICKS);
        final Placed a =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 2, EnumDungeonTheme.COBBLESTONE);
        final Placed b =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.COBBLESTONE);
        final Seen seen = new Seen();
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(a, b),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    press(helper, level, a);
                                    helper.runAfterDelay(
                                            JUDGED,
                                            () -> afterFirstWave(helper, level, a, b, seen));
                                }));
    }

    private static void afterFirstWave(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed a,
            final @NotNull Placed b,
            final @NotNull Seen seen) {
        final long first = DungeonLockManager.wrongAnswerWaveTime(level, a.chest());
        final int sentA = seen.fresh(level, a);
        final int sentB = seen.fresh(level, b);
        helper.assertTrue(
                sentA == 4 && sentB == 0 && first > 0 && level.getGameTime() - first <= 5,
                "Room A must wave once, and only room A: " + sentA + "/" + sentB + " at " + first);
        // The other room has its own cooldown, so it answers while A is cooling down.
        press(helper, level, b);
        helper.runAfterDelay(
                JUDGED + 25,
                () -> {
                    final int answered = seen.fresh(level, b);
                    helper.assertTrue(
                            answered == 2,
                            "Room B must answer inside room A's minute, sent " + answered);
                    // The button has let go by now: this is a fresh press, inside the minute.
                    helper.assertTrue(
                            !level.getBlockState(a.submit()).getValue(ButtonBlock.POWERED),
                            "The button must let go before the second press");
                    press(helper, level, a);
                    helper.runAfterDelay(
                            5,
                            () -> {
                                final int again = seen.fresh(level, a);
                                helper.assertTrue(
                                        again == 0,
                                        "A second press inside the minute must send nothing, sent "
                                                + again);
                                helper.assertTrue(
                                        DungeonLockManager.wrongAnswerWaveTime(level, a.chest())
                                                == first,
                                        "A refused press must not restart the minute");
                                final long delay =
                                        first
                                                + PuzzleWrongAnswers.COOLDOWN_TICKS
                                                - 10
                                                - level.getGameTime();
                                helper.runAfterDelay(
                                        (int) delay,
                                        () -> {
                                            // Ten ticks short of the minute: still refused.
                                            press(helper, level, a);
                                            helper.runAfterDelay(
                                                    5,
                                                    () ->
                                                            afterShortPress(
                                                                    helper, level, a, b, seen,
                                                                    first));
                                        });
                            });
                });
    }

    private static void afterShortPress(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed a,
            final @NotNull Placed b,
            final @NotNull Seen seen,
            final long first) {
        final int early = seen.fresh(level, a);
        helper.assertTrue(
                early == 0,
                "A press ten ticks before the minute is over must send nothing, sent " + early);
        // The button holds its press for twenty ticks, so it is still down when the minute ends
        // and lets go ten ticks after. Holding it down is one press, already refused.
        final long letGo = first + PuzzleWrongAnswers.COOLDOWN_TICKS + 13 - level.getGameTime();
        helper.runAfterDelay(
                (int) letGo,
                () -> {
                    final int held = seen.fresh(level, a);
                    helper.assertTrue(
                            !level.getBlockState(a.submit()).getValue(ButtonBlock.POWERED)
                                    && held == 0,
                            "A button held down across the end of the minute is one refused press,"
                                    + " sent "
                                    + held);
                    // Left alone, the held button must not send anything either: a press is
                    // judged a few seconds after it, so a button that counted as pressed again
                    // when the minute ended would show only now.
                    helper.runAfterDelay(
                            JUDGED,
                            () -> {
                                final int idle = seen.fresh(level, a);
                                helper.assertTrue(
                                        idle == 0,
                                        "A button held down across the end of the minute must send"
                                                + " nothing once it has been judged, sent "
                                                + idle);
                                press(helper, level, a);
                                helper.runAfterDelay(
                                        JUDGED,
                                        () -> afterSecondPress(helper, level, a, b, seen, first));
                            });
                });
    }

    private static void afterSecondPress(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed a,
            final @NotNull Placed b,
            final @NotNull Seen seen,
            final long first) {
        final long second = DungeonLockManager.wrongAnswerWaveTime(level, a.chest());
        final int sentA = seen.fresh(level, a);
        final int sentB = seen.fresh(level, b);
        helper.assertTrue(
                sentA == 4 && second >= first + PuzzleWrongAnswers.COOLDOWN_TICKS,
                "A press after the minute must send the wave again: sent "
                        + sentA
                        + ", last wave "
                        + second
                        + " after "
                        + first);
        helper.assertTrue(sentB == 0, "Room A's wave must not touch room B");
        a.release();
        b.release();
        helper.succeed();
    }

    /**
     * The cooldown lives in the level's save data, not in the room's chunk, a player or the
     * server's memory, so leaving and rejoining, a chunk unloading and a restart all keep it. The
     * test saves the level's data the way the game does and loads it again, and loads older data
     * that has no cooldown or room tier.
     */
    public static void cooldownIsSaved(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed room =
                PuzzleLadderGameTests.place(helper, EnumPuzzle.FRAMES, 3, EnumDungeonTheme.SCULK);
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(room),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    press(helper, level, room);
                                    helper.runAfterDelay(
                                            JUDGED,
                                            () -> {
                                                savedAndLoaded(helper, level, room);
                                                room.release();
                                                helper.succeed();
                                            });
                                }));
    }

    private static void savedAndLoaded(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed room) {
        final long chest = room.chest().asLong();
        final DungeonLockSaveData data = level.getDataStorage().get(DungeonLockSaveData.TYPE);
        final long last = data.waveTime(chest);
        helper.assertTrue(last > 0, "The wave must be recorded in the level's lock data");
        // A submitted answer is part of the same save: a restart must not shut the chest again.
        data.markSubmitted(chest);
        final Tag saved = DungeonLockSaveData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        final DungeonLockSaveData restored =
                DungeonLockSaveData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(
                restored.waveTime(chest) == last,
                "A cooldown must survive a save and a load: " + restored.waveTime(chest));
        helper.assertTrue(
                restored.isSubmitted(chest), "A submitted answer must survive a save and a load");
        final DungeonLockSaveData.PuzzleRoom before = record(helper, level, room);
        final DungeonLockSaveData.PuzzleRoom after =
                restored.puzzleRooms().stream()
                        .filter(candidate -> candidate.chest() == chest)
                        .findFirst()
                        .orElseThrow();
        helper.assertTrue(
                before.equals(after) && after.tier() == 3 && after.theme().equals("sculk"),
                "A saved room must keep its tier, theme and button: " + after);
    }

    // ---- a right answer ---------------------------------------------------------------------

    /**
     * A party that sets the last control and presses submit in the same tick is not punished: a
     * room's circuit lags its last control (twelve ticks in most families, more than fifty in the
     * sluice), and the press is judged only after {@link PuzzleWrongAnswers#JUDGE_TICKS}, when the
     * room has opened. Every machine family is solved and pressed in one tick; none may send a
     * wave, and every one must open well inside the judging time, or the constant is too short.
     */
    public static void correctAnswerIsNotPunished(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<Placed> rooms = new ArrayList<>();
        for (final EnumPuzzle puzzle : MACHINES) {
            rooms.add(PuzzleLadderGameTests.place(helper, puzzle, 3, EnumDungeonTheme.COBBLESTONE));
        }
        PuzzleLadderGameTests.waitTicking(
                helper,
                rooms,
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    for (final Placed room : rooms) {
                                        helper.assertTrue(
                                                !room.solved(),
                                                "A room must start unsolved: " + room.puzzle());
                                        PuzzleLadderGameTests.solve(level, room);
                                        press(helper, level, room);
                                    }
                                    final long pressedAt = level.getGameTime();
                                    final long[] openedAfter = new long[rooms.size()];
                                    Arrays.fill(openedAfter, -1L);
                                    awaitJudging(helper, level, rooms, pressedAt, openedAfter);
                                }));
    }

    private static void awaitJudging(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull List<Placed> rooms,
            final long pressedAt,
            final long @NotNull [] openedAfter) {
        final long elapsed = level.getGameTime() - pressedAt;
        for (int i = 0; i < rooms.size(); i++) {
            if (openedAfter[i] < 0 && rooms.get(i).solved()) {
                openedAfter[i] = elapsed;
            }
        }
        if (elapsed < JUDGED + 20) {
            helper.runAfterDelay(
                    1, () -> awaitJudging(helper, level, rooms, pressedAt, openedAfter));
            return;
        }
        final List<String> faults = new ArrayList<>();
        for (int i = 0; i < rooms.size(); i++) {
            final Placed room = rooms.get(i);
            final String label = room.puzzle() + " opened after " + openedAfter[i] + " ticks";
            if (openedAfter[i] < 0) {
                faults.add(room.puzzle() + " never opened");
            } else if (openedAfter[i] > PuzzleWrongAnswers.JUDGE_TICKS - 20) {
                faults.add(label + ", too close to the judging time");
            }
            if (!waves(level, room).isEmpty()
                    || DungeonLockManager.wrongAnswerWaveTime(level, room.chest()) != 0L) {
                faults.add(room.puzzle() + " punished a right answer (" + label + ")");
            }
            if (!level.getBlockState(room.submit()).isAir()) {
                faults.add(room.puzzle() + " kept its button");
            }
            if (DungeonLockManager.useBlock(room.player(), level, room.chest())
                            != InteractionResult.PASS
                    || DungeonLockManager.isPuzzleLocked(level, room.chest())) {
                faults.add(room.puzzle() + " did not open for a submitted right answer");
            }
            room.release();
        }
        helper.assertTrue(faults.isEmpty(), "A right answer must cost nothing: " + faults);
        helper.succeed();
    }

    // ---- the button opens the room -------------------------------------------------------------

    /**
     * A room whose controls are right opens only when a player presses submit. Every machine family
     * is solved and left alone: the mechanism is set, yet the chest stays shut, the button stays,
     * and nothing happens however long it waits. Then the button is pressed: the chest opens.
     */
    public static void rightAnswerOpensOnlyOnSubmit(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<Placed> rooms = new ArrayList<>();
        for (final EnumPuzzle puzzle : MACHINES) {
            rooms.add(PuzzleLadderGameTests.place(helper, puzzle, 2, EnumDungeonTheme.COBBLESTONE));
        }
        PuzzleLadderGameTests.waitTicking(
                helper,
                rooms,
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    for (final Placed room : rooms) {
                                        PuzzleLadderGameTests.solve(level, room);
                                    }
                                    awaitAllSolved(
                                            helper,
                                            level,
                                            rooms,
                                            level.getGameTime(),
                                            () -> afterSetting(helper, level, rooms));
                                }));
    }

    private static void awaitAllSolved(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull List<Placed> rooms,
            final long since,
            final @NotNull Runnable then) {
        if (rooms.stream().allMatch(Placed::solved)) {
            then.run();
            return;
        }
        if (level.getGameTime() - since > PuzzleLadderGameTests.OPEN_TICKS) {
            helper.fail("The rooms never opened for their answers: " + rooms);
            return;
        }
        helper.runAfterDelay(1, () -> awaitAllSolved(helper, level, rooms, since, then));
    }

    private static void afterSetting(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull List<Placed> rooms) {
        // Wait out the judging time: a mechanism that is set must not open anything on its own.
        helper.runAfterDelay(
                JUDGED,
                () -> {
                    final List<String> faults = new ArrayList<>();
                    for (final Placed room : rooms) {
                        if (DungeonLockManager.useBlock(room.player(), level, room.chest())
                                        != InteractionResult.FAIL
                                || !DungeonLockManager.isPuzzleLocked(level, room.chest())) {
                            faults.add(room.puzzle() + " opened without a submission");
                        }
                        if (!level.getBlockState(room.submit())
                                .is(DungeonPuzzleRooms.SUBMIT_BUTTON)) {
                            faults.add(room.puzzle() + " lost its button before it was pressed");
                        }
                        if (!waves(level, room).isEmpty()) {
                            faults.add(room.puzzle() + " sent a wave to a right answer");
                        }
                    }
                    helper.assertTrue(
                            faults.isEmpty(),
                            "A right answer nobody submitted must change nothing: " + faults);
                    for (final Placed room : rooms) {
                        press(helper, level, room);
                    }
                    helper.runAfterDelay(
                            SUBMITTED,
                            () -> {
                                final List<String> opened = new ArrayList<>();
                                for (final Placed room : rooms) {
                                    if (DungeonLockManager.useBlock(
                                                            room.player(), level, room.chest())
                                                    != InteractionResult.PASS
                                            || DungeonLockManager.isPuzzleLocked(
                                                    level, room.chest())) {
                                        opened.add(room.puzzle() + " stayed shut");
                                    }
                                    room.release();
                                }
                                helper.assertTrue(
                                        opened.isEmpty(),
                                        "Submitting the right answer must open the chest: "
                                                + opened);
                                helper.succeed();
                            });
                });
    }

    /**
     * A room whose button is gone (built without one, or broken off) cannot be submitted, so it
     * must not hold its chest shut for ever: its mechanism alone opens it. A second room that keeps
     * its button, solved at the same time, stays shut, so the test tells the fallback from a rule
     * that opens everything.
     */
    public static void roomWithoutAButtonOpensOnItsMechanism(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed bare =
                PuzzleLadderGameTests.place(helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.SCULK);
        final Placed withButton =
                PuzzleLadderGameTests.place(helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.SCULK);
        final List<Placed> rooms = List.of(bare, withButton);
        PuzzleLadderGameTests.waitTicking(
                helper,
                rooms,
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    helper.assertTrue(
                                            level.getBlockState(bare.submit())
                                                    .is(DungeonPuzzleRooms.SUBMIT_BUTTON),
                                            "The room must start with its button");
                                    level.setBlockAndUpdate(
                                            bare.submit(), Blocks.AIR.defaultBlockState());
                                    for (final Placed room : rooms) {
                                        PuzzleLadderGameTests.solve(level, room);
                                    }
                                    awaitAllSolved(
                                            helper,
                                            level,
                                            rooms,
                                            level.getGameTime(),
                                            () -> afterBareSolve(helper, level, bare, withButton));
                                }));
    }

    private static void afterBareSolve(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed bare,
            final @NotNull Placed withButton) {
        final InteractionResult opened =
                DungeonLockManager.useBlock(bare.player(), level, bare.chest());
        helper.assertTrue(
                opened == InteractionResult.PASS
                        && !DungeonLockManager.isPuzzleLocked(level, bare.chest()),
                "A solved room with no button must open on its mechanism: " + opened);
        helper.assertTrue(
                DungeonLockManager.useBlock(withButton.player(), level, withButton.chest())
                                == InteractionResult.FAIL
                        && DungeonLockManager.isPuzzleLocked(level, withButton.chest()),
                "A solved room that keeps its button must still wait for it to be pressed");
        bare.release();
        withButton.release();
        helper.succeed();
    }

    // ---- the survivors ------------------------------------------------------------------------

    /**
     * A second press while the first waits to be judged does not move the judging time: the wave of
     * a wrong answer arrives {@link PuzzleWrongAnswers#JUDGE_TICKS} after the first press, so
     * pressing again cannot buy time. The room's cooldown record carries the judging tick.
     */
    public static void repeatPressKeepsTheJudgingTime(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed room =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.COBBLESTONE);
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(room),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    final long first = level.getGameTime();
                                    press(helper, level, room);
                                    // The button has let go by the fortieth tick: a fresh press.
                                    helper.runAfterDelay(
                                            40,
                                            () -> {
                                                press(helper, level, room);
                                                helper.runAfterDelay(
                                                        PuzzleWrongAnswers.JUDGE_TICKS - 40 + 5,
                                                        () ->
                                                                afterRepeatPress(
                                                                        helper, level, room,
                                                                        first));
                                            });
                                }));
    }

    private static void afterRepeatPress(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed room,
            final long first) {
        final long judged = DungeonLockManager.wrongAnswerWaveTime(level, room.chest());
        helper.assertTrue(
                judged >= first + PuzzleWrongAnswers.JUDGE_TICKS
                        && judged <= first + PuzzleWrongAnswers.JUDGE_TICKS + 5
                        && waves(level, room).size() == 2,
                "A second press must not move the judging time: first press at "
                        + first
                        + ", wave at "
                        + judged
                        + ", "
                        + waves(level, room).size()
                        + " mobs");
        room.release();
        helper.succeed();
    }

    /**
     * The room's own wave mobs are counted within sixteen blocks of its box, since its doorway
     * opens on the dungeon: a mob fifteen blocks out counts, one twenty-four blocks out does not.
     */
    public static void liveCountReachesSixteenBlocks(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = PuzzleLadderGameTests.freshOrigin();
        final BoundingBox box =
                new BoundingBox(
                        origin.getX(),
                        origin.getY(),
                        origin.getZ(),
                        origin.getX() + 10,
                        origin.getY() + 8,
                        origin.getZ() + 16);
        for (int x = (box.minX() >> 4) - 3; x <= (box.maxX() >> 4) + 3; x++) {
            for (int z = (box.minZ() >> 4) - 3; z <= (box.maxZ() >> 4) + 3; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
        final List<Mob> mobs = new ArrayList<>();
        for (final int distance : new int[] {15, 24}) {
            final Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.TRIGGERED);
            zombie.snapTo(
                    box.maxX() + 0.5 + distance, box.minY() + 1, box.minZ() + 4.5, 0.0F, 0.0F);
            zombie.setNoAi(true);
            zombie.setPersistenceRequired();
            zombie.addTag(PuzzleWrongAnswers.TAG);
            level.addFreshEntity(zombie);
            mobs.add(zombie);
        }
        // Entities join a freshly loaded chunk a few ticks after it loads: count only once both
        // are in the level, or the count would read zero for a reason that is not the radius.
        awaitMobs(
                helper,
                level,
                mobs,
                100,
                () -> {
                    final int counted = PuzzleWrongAnswers.liveWaveMobs(level, box);
                    mobs.forEach(Mob::discard);
                    for (int x = (box.minX() >> 4) - 3; x <= (box.maxX() >> 4) + 3; x++) {
                        for (int z = (box.minZ() >> 4) - 3; z <= (box.maxZ() >> 4) + 3; z++) {
                            level.setChunkForced(x, z, false);
                        }
                    }
                    helper.assertTrue(
                            counted == 1,
                            "A wave mob fifteen blocks out must count and one twenty-four blocks"
                                    + " out must not, counted "
                                    + counted);
                    helper.succeed();
                });
    }

    private static void awaitMobs(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull List<Mob> mobs,
            final int ticksLeft,
            final @NotNull Runnable then) {
        if (mobs.stream().allMatch(mob -> level.getEntity(mob.getUUID()) != null)) {
            then.run();
            return;
        }
        if (ticksLeft <= 0) {
            helper.fail("The wave mobs never joined the level");
            return;
        }
        helper.runAfterDelay(1, () -> awaitMobs(helper, level, mobs, ticksLeft - 1, then));
    }

    /**
     * A theme's rewrite rules never turn a dry block into a fluid, in a puzzle room's template or
     * anywhere else: liquids come only from the templates' traps and features. The rule here turns
     * every cobblestone cell into lava, and the processor leaves the theme's rock instead.
     */
    public static void noRuleTurnsABlockIntoAFluid(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Identifier cobblestone = Identifier.parse("minecraft:cobblestone");
        final FusedDungeonProcessor lava =
                new FusedDungeonProcessor(
                        List.of(),
                        List.of(
                                List.of(
                                        new FusedDungeonProcessor.FusedRule(
                                                cobblestone,
                                                1.0F,
                                                Identifier.parse("minecraft:lava")))),
                        0.0F,
                        2.0F,
                        Optional.of(
                                new FusedDungeonProcessor.ShapeReplacements(
                                        Identifier.parse("minecraft:netherrack"),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty())),
                        Map.of(),
                        "",
                        false);
        final BlockPos pos = new BlockPos(1, 3, 9);
        final StructurePlaceSettings settings = new StructurePlaceSettings();
        final StructureTemplate.StructureBlockInfo wall =
                new StructureTemplate.StructureBlockInfo(
                        pos, Blocks.COBBLESTONE.defaultBlockState(), null);
        final BlockState outside = lava.processBlock(level, pos, pos, pos, wall, settings).state();
        final BlockState inside =
                StagedPlacementContext.placingWholeTemplate(
                        () -> lava.processBlock(level, pos, pos, pos, wall, settings).state());
        helper.assertTrue(
                outside.is(Blocks.NETHERRACK),
                "Outside a puzzle room the lava rule must leave the theme's rock, got " + outside);
        helper.assertTrue(
                inside.is(Blocks.NETHERRACK),
                "Inside a puzzle room's template the rule must leave the theme's rock, got "
                        + inside);
        helper.succeed();
    }

    // ---- the cap ------------------------------------------------------------------------------

    /**
     * A room never holds more than two waves' worth of its own wave mobs: the first wave of two, a
     * second press (the minute forgotten) that doubles it to four, a third press that adds nothing,
     * and, after one dies, a fourth that tops the room up by exactly the one missing.
     */
    public static void liveWaveIsCapped(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed room =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.COBBLESTONE);
        helper.assertTrue(
                PuzzleWrongAnswers.maxLive(1) == 4 && PuzzleWrongAnswers.maxLive(5) == 20,
                "The cap must be two waves: 4 at the first tier and 20 at the fifth");
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(room),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    final int[] expected = {2, 4, 4, 4};
                                    pressAndCount(helper, level, room, expected, 0);
                                }));
    }

    private static void pressAndCount(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed room,
            final int @NotNull [] expected,
            final int step) {
        if (step == expected.length) {
            // One dies; the next press sends exactly the one that is missing.
            final Mob victim = waves(level, room).getFirst();
            victim.discard();
            press(helper, level, room);
            DungeonLockManager.clearWrongAnswerWave(level, room.chest());
            helper.runAfterDelay(
                    JUDGED,
                    () -> {
                        helper.assertTrue(
                                waves(level, room).size() == 4,
                                "After one wave mob died, a press must top the room up to four,"
                                        + " held "
                                        + waves(level, room).size());
                        room.release();
                        helper.succeed();
                    });
            return;
        }
        press(helper, level, room);
        helper.runAfterDelay(
                JUDGED,
                () -> {
                    final int held = waves(level, room).size();
                    helper.assertTrue(
                            held == expected[step],
                            "Press "
                                    + (step + 1)
                                    + " must leave "
                                    + expected[step]
                                    + " wave mobs in the room, left "
                                    + held);
                    // Forget the minute so the next press is judged on the cap alone.
                    DungeonLockManager.clearWrongAnswerWave(level, room.chest());
                    pressAndCount(helper, level, room, expected, step + 1);
                });
    }

    // ---- loot and experience ------------------------------------------------------------------

    /**
     * A wave mob that dies to a player leaves nothing behind, not even the equipment it is certain
     * to drop, and no experience. The control is an ordinary zombie given the same gear and killed
     * the same way: it does drop and does award, so the check can see a drop at all.
     */
    public static void waveDropsNothing(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        // Not the sculk theme: a sculk catalyst near a death swallows the experience, and the
        // sculk theme's walls are one catalyst in ten.
        final Placed room =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.COBBLESTONE);
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(room),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    press(helper, level, room);
                                    helper.runAfterDelay(
                                            JUDGED, () -> killWave(helper, level, room));
                                }));
    }

    private static void killWave(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed room) {
        final List<Mob> wave = waves(level, room);
        helper.assertTrue(wave.size() == 2, "The wave must be there to kill: " + wave.size());
        for (final Mob mob : wave) {
            carryDiamond(mob);
            mob.hurtServer(level, level.damageSources().playerAttack(room.player()), 1000.0F);
        }
        helper.runAfterDelay(
                4,
                () -> {
                    final AABB area = area(room.box()).inflate(1.0);
                    helper.assertTrue(
                            level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(),
                            "A wave mob must drop no loot");
                    helper.assertTrue(
                            level.getEntitiesOfClass(ExperienceOrb.class, area).isEmpty(),
                            "A wave mob must award no experience");
                    final Zombie control =
                            EntityTypes.ZOMBIE.create(level, EntitySpawnReason.TRIGGERED);
                    final BlockPos spot = room.submit().relative(Direction.DOWN);
                    control.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.0F, 0.0F);
                    carryDiamond(control);
                    level.addFreshEntity(control);
                    control.hurtServer(
                            level, level.damageSources().playerAttack(room.player()), 1000.0F);
                    helper.runAfterDelay(
                            4,
                            () -> {
                                final long diamonds =
                                        level.getEntitiesOfClass(ItemEntity.class, area).stream()
                                                .filter(item -> item.getItem().is(Items.DIAMOND))
                                                .count();
                                helper.assertTrue(
                                        diamonds == 1
                                                && !level.getEntitiesOfClass(
                                                                ExperienceOrb.class, area)
                                                        .isEmpty(),
                                        "An ordinary zombie must drop its gear and award"
                                                + " experience, or this test sees nothing: "
                                                + diamonds
                                                + " diamonds");
                                room.release();
                                helper.succeed();
                            });
                });
    }

    private static void carryDiamond(final @NotNull Mob mob) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND));
        mob.setDropChance(EquipmentSlot.MAINHAND, 1.0F);
    }

    // ---- the button ---------------------------------------------------------------------------

    /**
     * A room whose mechanism is set keeps its button: the button is how the answer is handed in.
     * Pressing it submits the answer, and then the button goes, with the room's cooldown, and the
     * chest opens. A room nobody has pressed keeps its chest shut, however right its controls are.
     */
    public static void buttonLeavesASolvedRoom(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed a =
                PuzzleLadderGameTests.place(helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.SCULK);
        final Placed b =
                PuzzleLadderGameTests.place(helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.SCULK);
        final List<Placed> rooms = List.of(a, b);
        PuzzleLadderGameTests.waitTicking(
                helper,
                rooms,
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    for (final Placed room : rooms) {
                                        helper.assertTrue(
                                                level.getBlockState(room.submit())
                                                        .is(DungeonPuzzleRooms.SUBMIT_BUTTON),
                                                "An unsolved room must carry its submit button: "
                                                        + describe(level, room));
                                    }
                                    press(helper, level, a);
                                    helper.runAfterDelay(
                                            JUDGED,
                                            () -> {
                                                helper.assertTrue(
                                                        DungeonLockManager.wrongAnswerWaveTime(
                                                                        level, a.chest())
                                                                > 0,
                                                        "Room A must have a cooldown to forget");
                                                PuzzleLadderGameTests.solve(level, a);
                                                PuzzleLadderGameTests.solve(level, b);
                                                helper.runAfterDelay(
                                                        PuzzleLadderGameTests.SETTLE_TICKS,
                                                        () -> afterSolving(helper, level, a, b));
                                            });
                                }));
    }

    private static void afterSolving(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed a,
            final @NotNull Placed b) {
        helper.assertTrue(a.solved() && b.solved(), "Both rooms must be solved by now");
        helper.assertTrue(
                level.getBlockState(a.submit()).is(DungeonPuzzleRooms.SUBMIT_BUTTON)
                        && level.getBlockState(b.submit()).is(DungeonPuzzleRooms.SUBMIT_BUTTON),
                "A room whose mechanism is set must keep its submit button until it is pressed");
        helper.assertTrue(
                DungeonLockManager.useBlock(a.player(), level, a.chest()) == InteractionResult.FAIL
                        && DungeonLockManager.useBlock(b.player(), level, b.chest())
                                == InteractionResult.FAIL
                        && DungeonLockManager.isPuzzleLocked(level, a.chest())
                        && DungeonLockManager.isPuzzleLocked(level, b.chest()),
                "A right answer nobody has submitted must keep the chest shut");
        press(helper, level, a);
        helper.runAfterDelay(
                SUBMITTED,
                () -> {
                    helper.assertTrue(
                            level.getBlockState(a.submit()).isAir(),
                            "A submitted room must lose its submit button");
                    helper.assertTrue(
                            DungeonLockManager.wrongAnswerWaveTime(level, a.chest()) == 0L,
                            "A submitted room must forget its cooldown");
                    final InteractionResult opened =
                            DungeonLockManager.useBlock(a.player(), level, a.chest());
                    helper.assertTrue(
                            opened == InteractionResult.PASS
                                    && !DungeonLockManager.isPuzzleLocked(level, a.chest()),
                            "A submitted room's chest must open: " + opened);
                    helper.assertTrue(
                            level.getBlockState(b.submit()).is(DungeonPuzzleRooms.SUBMIT_BUTTON)
                                    && DungeonLockManager.isPuzzleLocked(level, b.chest()),
                            "Room A's submission must not open room B");
                    a.release();
                    b.release();
                    helper.succeed();
                });
    }

    /**
     * An arrow presses a wooden button and does not press the submit button: a stray arrow in the
     * targets room must not wake the room. The wooden control proves the arrow can press at all.
     */
    public static void buttonIgnoresArrows(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed room =
                PuzzleLadderGameTests.place(helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.SCULK);
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(room),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    shootAt(level, room);
                                    helper.runAfterDelay(
                                            10,
                                            () -> {
                                                helper.assertTrue(
                                                        !level.getBlockState(room.submit())
                                                                        .getValue(
                                                                                ButtonBlock.POWERED)
                                                                && waves(level, room).isEmpty(),
                                                        "An arrow must not press the submit"
                                                                + " button");
                                                final BlockState submit =
                                                        level.getBlockState(room.submit());
                                                level.setBlockAndUpdate(
                                                        room.submit(),
                                                        Blocks.OAK_BUTTON
                                                                .defaultBlockState()
                                                                .setValue(
                                                                        ButtonBlock.FACING,
                                                                        submit.getValue(
                                                                                ButtonBlock.FACING))
                                                                .setValue(
                                                                        ButtonBlock.FACE,
                                                                        AttachFace.WALL));
                                                shootAt(level, room);
                                                helper.runAfterDelay(
                                                        10,
                                                        () -> {
                                                            helper.assertTrue(
                                                                    level.getBlockState(
                                                                                    room.submit())
                                                                            .getValue(
                                                                                    ButtonBlock
                                                                                            .POWERED),
                                                                    "The control: an arrow must"
                                                                            + " press a wooden"
                                                                            + " button here");
                                                            room.release();
                                                            helper.succeed();
                                                        });
                                            });
                                }));
    }

    private static void shootAt(final @NotNull ServerLevel level, final @NotNull Placed room) {
        final Vec3 from = Vec3.atCenterOf(room.at(4, 3, 9));
        final Vec3 to = Vec3.atCenterOf(room.submit());
        final Arrow arrow =
                new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        final Vec3 direction = to.subtract(from);
        arrow.shoot(direction.x, direction.y, direction.z, 2.0F, 0.0F);
        level.addFreshEntity(arrow);
    }

    /**
     * The placement's rot pass drops two cells in a hundred, and a room's mechanism is exempt so it
     * works complete. The submit button is part of it: without the exemption one machine room in
     * fifty came out with no button. The processor here rots every cell that is not exempt, so the
     * answer is the same on every run: the submit button survives, a plain wooden button does not,
     * and the room's own stone button survives as it always did.
     */
    public static void buttonNeverRots(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final FusedDungeonProcessor everythingRots =
                new FusedDungeonProcessor(
                        List.of(), List.of(), 0.0F, -1.0F, Optional.empty(), Map.of(), "", false);
        final BlockPos pos = new BlockPos(1, 3, 9);
        final StructurePlaceSettings settings = new StructurePlaceSettings();
        final List<String> faults = new ArrayList<>();
        for (final Block block :
                List.of(DungeonPuzzleRooms.SUBMIT_BUTTON, Blocks.STONE_BUTTON, Blocks.OAK_BUTTON)) {
            final StructureTemplate.StructureBlockInfo info =
                    new StructureTemplate.StructureBlockInfo(pos, block.defaultBlockState(), null);
            final boolean kept =
                    everythingRots.processBlock(level, pos, pos, pos, info, settings) != null;
            final boolean expected = block != Blocks.OAK_BUTTON;
            if (kept != expected) {
                faults.add(block + (kept ? " survived" : " rotted"));
            }
        }
        helper.assertTrue(faults.isEmpty(), "The rot pass must spare the buttons: " + faults);
        helper.succeed();
    }

    // ---- the shipped templates ----------------------------------------------------------------

    /**
     * Every machine room at every tier carries exactly one submit button on the cell the game looks
     * for, with its sign, both on reinforced deepslate that no theme rewrites, and no wooden
     * button; the parkour and stealth rooms have none, since they have no mechanism to submit to.
     */
    public static void templatesCarryOneButton(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        for (final EnumPuzzle puzzle : EnumPuzzle.values()) {
            final boolean machine = puzzle != EnumPuzzle.PARKOUR && puzzle != EnumPuzzle.STEALTH;
            for (int tier = 1; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                final StructureTemplate template =
                        level.getStructureTemplateManager().getOrCreate(puzzle.template(tier));
                int buttons = 0;
                boolean placedRight = false;
                boolean signed = false;
                for (final StructureTemplate.Palette palette : template.palettes) {
                    for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                        final BlockState state = info.state();
                        if (state.is(BlockTags.WOODEN_BUTTONS)) {
                            faults.add(puzzle + " tier " + tier + " has a wooden button");
                        }
                        if ((info.pos().equals(new BlockPos(0, 3, 9))
                                        || info.pos().equals(new BlockPos(0, 4, 9)))
                                && machine
                                && !state.is(Blocks.REINFORCED_DEEPSLATE)) {
                            faults.add(
                                    puzzle
                                            + " tier "
                                            + tier
                                            + " hangs its button or sign on "
                                            + state
                                            + ", which a theme can rewrite");
                        }
                        if (state.is(DungeonPuzzleRooms.SUBMIT_BUTTON)) {
                            buttons++;
                            placedRight =
                                    info.pos().equals(new BlockPos(1, 3, 9))
                                            && state.getValue(ButtonBlock.FACE) == AttachFace.WALL
                                            && state.getValue(ButtonBlock.FACING) == Direction.EAST
                                            && !state.getValue(ButtonBlock.POWERED);
                        }
                        if (info.nbt() != null
                                && info.pos().equals(new BlockPos(1, 4, 9))
                                && info.nbt().toString().contains("wrong answer")) {
                            signed = true;
                        }
                    }
                }
                if (machine && !(buttons == 1 && placedRight && signed)) {
                    faults.add(
                            puzzle
                                    + " tier "
                                    + tier
                                    + " needs one submit button at 1,3,9 with its sign: "
                                    + buttons
                                    + " buttons, placed right "
                                    + placedRight
                                    + ", signed "
                                    + signed);
                }
                if (!machine && buttons != 0) {
                    faults.add(puzzle + " tier " + tier + " must have no submit button");
                }
            }
        }
        helper.assertTrue(faults.isEmpty(), "Submit buttons: " + faults);
        helper.succeed();
    }

    /**
     * Every theme has a wave to send: spawner mobs that are all mobs, and a variant id of every
     * tier whose theme segment names the theme again, which is how a placed room learns its theme.
     */
    public static void everyThemeHasWaveMobs(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            if (theme.profile.spawnerMobs().isEmpty()) {
                faults.add(theme + " has no spawner mobs");
            }
            for (final EnumDungeonTheme.WeightedEntitySpec spec : theme.profile.spawnerMobs()) {
                final EntityType<?> type =
                        BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(spec.entity()));
                if (!(type.create(level, EntitySpawnReason.TRIGGERED) instanceof Mob)) {
                    faults.add(theme + " lists " + spec.entity() + ", which is not a mob");
                }
            }
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final Identifier variant =
                        ProceduralDungeon.of(RegistryKeyUtils.getKeyString(theme, tier));
                final String named = EnumDungeonTheme.variantTheme(variant);
                if (!named.equals(theme.getSerializedName())
                        || EnumDungeonTheme.find(named).orElse(null) != theme) {
                    faults.add(variant + " names the theme " + named);
                }
            }
        }
        helper.assertTrue(faults.isEmpty(), "Wave themes: " + faults);
        helper.succeed();
    }

    // ---- the wake's strength -------------------------------------------------------------------

    /**
     * A deep room wakes harder than a shallow one. The first tier still sends two plain mobs; the
     * fourth sends eight, two per tier, rolled from the tier's own spawner pool (the theme's
     * veteran and heavyweight join it), each wearing the tier's armour and speed like the floor's
     * spawner mobs, and none with Strength yet; the fifth sends ten, each with Strength I: a wave
     * mob's Strength is the tier over 5, like every dungeon mob's (Thomas, 16 Nov 2026).
     */
    public static void wakeHardensWithTheTier(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Placed shallow =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.COBBLESTONE);
        final Placed deep =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 4, EnumDungeonTheme.COBBLESTONE);
        final Placed strong =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 5, EnumDungeonTheme.COBBLESTONE);
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(shallow, deep, strong),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> {
                                    press(helper, level, shallow);
                                    press(helper, level, deep);
                                    press(helper, level, strong);
                                    helper.runAfterDelay(
                                            JUDGED,
                                            () -> {
                                                checkWake(helper, level, shallow, 2, -1);
                                                checkWake(helper, level, deep, 8, -1);
                                                checkWake(helper, level, strong, 10, 0);
                                                shallow.release();
                                                deep.release();
                                                strong.release();
                                                helper.succeed();
                                            });
                                }));
    }

    /**
     * Checks a woken room's wave: {@code size} mobs from its tier's pool, each with the tier's
     * armour when it is undead and Strength at {@code strength} (-1 for none).
     */
    private static void checkWake(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed room,
            final int size,
            final int strength) {
        final List<String> pool = new ArrayList<>();
        for (final EnumDungeonTheme.WeightedEntitySpec spec :
                DungeonMobTiers.pool(EnumDungeonTheme.COBBLESTONE, room.tier())) {
            pool.add(spec.entity());
        }
        final double tierArmour = DungeonMobEffects.armourFor(room.tier());
        final List<Mob> wave = waves(level, room);
        final List<String> faults = new ArrayList<>();
        if (wave.size() != size) {
            faults.add("sent " + wave.size() + " mobs, not " + size);
        }
        for (final Mob mob : wave) {
            final String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
            if (!pool.contains(id)) {
                faults.add(id + " is not in the pool " + pool);
            }
            final MobEffectInstance effect = mob.getEffect(MobEffects.STRENGTH);
            final int amplifier = effect == null ? -1 : effect.getAmplifier();
            if (amplifier != strength) {
                faults.add(id + " has Strength amplifier " + amplifier);
            }
            if (mob.getType() == EntityTypes.ZOMBIE || mob.getType() == EntityTypes.SKELETON) {
                final AttributeInstance armour = mob.getAttribute(Attributes.ARMOR);
                final AttributeModifier worn =
                        armour.getModifier(ProceduralDungeon.of("dungeon_armour"));
                final double value = worn == null ? 0.0 : worn.amount();
                if (value != tierArmour) {
                    faults.add(id + " wears " + value + " tier armour, not " + tierArmour);
                }
            }
        }
        helper.assertTrue(faults.isEmpty(), "Tier " + room.tier() + " wake: " + faults);
    }

    // ---- the chest before a submission --------------------------------------------------------

    /**
     * A shut puzzle chest refuses a right answer and a wrong one with the same words until the
     * answer is submitted, so clicking the chest never tells a party whether its controls are right
     * without the risk of the wake.
     */
    public static void chestRefusesRightAndWrongAlikeBeforeSubmit(
            final @NotNull GameTestHelper helper) {
        final Placed right =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 2, EnumDungeonTheme.COBBLESTONE);
        final Placed wrong =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 2, EnumDungeonTheme.COBBLESTONE);
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(right, wrong),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> solveAndClick(helper, right, wrong)));
    }

    private static void solveAndClick(
            final @NotNull GameTestHelper helper,
            final @NotNull Placed right,
            final @NotNull Placed wrong) {
        PuzzleLadderGameTests.solve(helper.getLevel(), right);
        helper.runAfterDelay(
                PuzzleLadderGameTests.SETTLE_TICKS,
                () -> {
                    helper.assertTrue(right.solved(), "The right answer did not set its room");
                    helper.assertTrue(!wrong.solved(), "The untouched room is set");
                    final List<String> toRight = refusal(helper, right);
                    final List<String> toWrong = refusal(helper, wrong);
                    final String said = "right answer: " + toRight + ", wrong answer: " + toWrong;
                    helper.assertTrue(!toRight.isEmpty() && toRight.equals(toWrong), said);
                    right.release();
                    wrong.release();
                    helper.succeed();
                });
    }

    /** What a player who clicks the room's chest is told; the chest must stay shut. */
    private static @NotNull List<String> refusal(
            final @NotNull GameTestHelper helper, final @NotNull Placed room) {
        final ServerPlayer player = DungeonGameTestSuite.joinMockPlayer(helper, room.at(4, 2, 5));
        final EmbeddedChannel channel = DungeonGameTestSuite.channelOf(player);
        DungeonGameTestSuite.clear(channel);
        final InteractionResult result =
                DungeonLockManager.useBlock(player, helper.getLevel(), room.chest());
        final List<String> said = DungeonGameTestSuite.chatTexts(channel);
        DungeonGameTestSuite.leaveMockPlayers(helper, player);
        helper.assertTrue(result == InteractionResult.FAIL, "The chest opened unsubmitted");
        return said;
    }

    // ---- the alarm -----------------------------------------------------------------------------

    /**
     * A wrong answer sounds the room's alarm when the room wakes: a player in the room hears the
     * bell toll and the warden's last warning once each, with the wave. A player out of earshot
     * hears nothing, and a player whose own room took a right answer at the same moment hears
     * nothing either.
     */
    public static void wrongAnswerTollsTheRoomAwake(final @NotNull GameTestHelper helper) {
        final Placed wrong =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 4, EnumDungeonTheme.COBBLESTONE);
        final Placed right =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 4, EnumDungeonTheme.COBBLESTONE);
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(wrong, right),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> pressWrongAndRight(helper, wrong, right)));
    }

    private static void pressWrongAndRight(
            final @NotNull GameTestHelper helper,
            final @NotNull Placed wrong,
            final @NotNull Placed right) {
        final ServerLevel level = helper.getLevel();
        final ServerPlayer insider = DungeonGameTestSuite.joinMockPlayer(helper, wrong.at(4, 2, 5));
        final BlockPos high = wrong.at(4, 2, 5).above(40);
        final ServerPlayer outsider = DungeonGameTestSuite.joinMockPlayer(helper, high);
        final ServerPlayer solver = DungeonGameTestSuite.joinMockPlayer(helper, right.at(4, 2, 5));
        final List<EmbeddedChannel> channels = new ArrayList<>();
        for (final ServerPlayer player : List.of(insider, outsider, solver)) {
            final EmbeddedChannel channel = DungeonGameTestSuite.channelOf(player);
            DungeonGameTestSuite.clear(channel);
            channels.add(channel);
        }
        PuzzleLadderGameTests.solve(level, right);
        press(helper, level, wrong);
        press(helper, level, right);
        helper.runAfterDelay(
                JUDGED,
                () -> {
                    final List<SoundEvent> inside = alarm(channels.get(0));
                    final List<SoundEvent> outside = alarm(channels.get(1));
                    final List<SoundEvent> beside = alarm(channels.get(2));
                    final List<SoundEvent> expected =
                            List.of(SoundEvents.BELL_BLOCK, SoundEvents.WARDEN_NEARBY_CLOSEST);
                    helper.assertTrue(inside.equals(expected), "The room tolled " + inside);
                    helper.assertTrue(!waves(level, wrong).isEmpty(), "The room sent no wave");
                    helper.assertTrue(outside.isEmpty(), "Out of earshot, heard " + outside);
                    helper.assertTrue(right.solved(), "The right answer did not open its room");
                    helper.assertTrue(beside.isEmpty(), "The right answer tolled " + beside);
                    DungeonGameTestSuite.leaveMockPlayers(helper, insider, outsider, solver);
                    wrong.release();
                    right.release();
                    helper.succeed();
                });
    }

    /** The alarm's sounds among everything {@code channel} has been sent. */
    private static @NotNull List<SoundEvent> alarm(final @NotNull EmbeddedChannel channel) {
        final List<SoundEvent> alarm = new ArrayList<>();
        for (final ClientboundSoundPacket sound : DungeonGameTestSuite.sounds(channel)) {
            final SoundEvent event = sound.getSound().value();
            if (event == SoundEvents.BELL_BLOCK || event == SoundEvents.WARDEN_NEARBY_CLOSEST) {
                alarm.add(event);
            }
        }
        return alarm;
    }

    // ---- the debuff ----------------------------------------------------------------------------

    /**
     * A wrong answer weakens and slows the players in its room when the room wakes (owner, 15 Nov
     * 2026, A-1101): Weakness I and Slowness I for 10 seconds at the first tier, Weakness II and
     * Slowness II for 30 seconds at the fifth. A player outside the room and one in a room that
     * took a right answer at the same moment keep their speed and strength.
     */
    public static void wrongAnswerWeakensAndSlowsTheRoom(final @NotNull GameTestHelper helper) {
        final Placed shallow =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.COBBLESTONE);
        final Placed deep =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 5, EnumDungeonTheme.COBBLESTONE);
        final Placed right =
                PuzzleLadderGameTests.place(
                        helper, EnumPuzzle.FRAMES, 1, EnumDungeonTheme.COBBLESTONE);
        PuzzleLadderGameTests.waitTicking(
                helper,
                List.of(shallow, deep, right),
                () ->
                        helper.runAfterDelay(
                                PuzzleLadderGameTests.SETTLE_TICKS,
                                () -> pressAndDebuff(helper, shallow, deep, right)));
    }

    private static void pressAndDebuff(
            final @NotNull GameTestHelper helper,
            final @NotNull Placed shallow,
            final @NotNull Placed deep,
            final @NotNull Placed right) {
        final ServerLevel level = helper.getLevel();
        final ServerPlayer inShallow =
                DungeonGameTestSuite.joinMockPlayer(helper, shallow.at(4, 2, 5));
        final ServerPlayer inDeep = DungeonGameTestSuite.joinMockPlayer(helper, deep.at(4, 2, 5));
        final BlockPos above = shallow.at(4, 2, 5).above(40);
        final ServerPlayer outside = DungeonGameTestSuite.joinMockPlayer(helper, above);
        final ServerPlayer solver = DungeonGameTestSuite.joinMockPlayer(helper, right.at(4, 2, 5));
        PuzzleLadderGameTests.solve(level, right);
        press(helper, level, shallow);
        press(helper, level, deep);
        press(helper, level, right);
        helper.runAfterDelay(
                JUDGED,
                () -> {
                    final List<String> faults = new ArrayList<>();
                    debuffed(faults, "tier 1 room", inShallow, 0, 10);
                    debuffed(faults, "tier 5 room", inDeep, 1, 30);
                    for (final ServerPlayer spared : List.of(outside, solver)) {
                        if (spared.hasEffect(MobEffects.WEAKNESS)
                                || spared.hasEffect(MobEffects.SLOWNESS)) {
                            faults.add(spared.getScoreboardName() + " was debuffed");
                        }
                    }
                    helper.assertTrue(!waves(level, shallow).isEmpty(), "The room sent no wave");
                    helper.assertTrue(right.solved(), "The right answer did not open its room");
                    helper.assertTrue(faults.isEmpty(), "Wrong-answer debuff: " + faults);
                    DungeonGameTestSuite.leaveMockPlayers(
                            helper, inShallow, inDeep, outside, solver);
                    shallow.release();
                    deep.release();
                    right.release();
                    helper.succeed();
                });
    }

    /**
     * Checks that {@code player} has Weakness and Slowness at {@code amplifier}, each with at most
     * {@code seconds} left and no more than the few ticks since the room woke spent.
     */
    private static void debuffed(
            final @NotNull List<String> faults,
            final @NotNull String where,
            final @NotNull ServerPlayer player,
            final int amplifier,
            final int seconds) {
        for (final Holder<MobEffect> effect : List.of(MobEffects.WEAKNESS, MobEffects.SLOWNESS)) {
            final MobEffectInstance instance = player.getEffect(effect);
            if (instance == null) {
                faults.add(where + ": no " + effect.getRegisteredName());
                continue;
            }
            final int left = instance.getDuration();
            if (instance.getAmplifier() != amplifier
                    || left > seconds * 20
                    || left < seconds * 20 - 20) {
                faults.add(
                        where
                                + ": "
                                + effect.getRegisteredName()
                                + " amplifier "
                                + instance.getAmplifier()
                                + " for "
                                + left
                                + " ticks, not amplifier "
                                + amplifier
                                + " for "
                                + seconds * 20);
            }
        }
    }

    // ---- reading a room -----------------------------------------------------------------------

    private static DungeonLockSaveData.@NotNull PuzzleRoom record(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed room) {
        final DungeonLockSaveData data = level.getDataStorage().get(DungeonLockSaveData.TYPE);
        final long chest = room.chest().asLong();
        return data.puzzleRooms().stream()
                .filter(candidate -> candidate.chest() == chest)
                .findFirst()
                .orElseThrow(
                        () ->
                                helper.assertionException(
                                        Component.literal(
                                                "The "
                                                        + room.puzzle()
                                                        + " room records no puzzle chest")));
    }

    private static @NotNull String describe(
            final @NotNull ServerLevel level, final @NotNull Placed room) {
        return room.puzzle()
                + " tier "
                + room.tier()
                + " "
                + room.rotation()
                + " at "
                + room.submit()
                + " is "
                + level.getBlockState(room.submit())
                + ", solved "
                + room.solved()
                + ", wall "
                + level.getBlockState(room.at(0, 3, 9));
    }

    /**
     * The room's wave mobs. The room's doorway opens on the dungeon, so a mob may wander out of the
     * box in a minute; rooms are placed ninety-six blocks apart, so thirty-two blocks around the
     * box still hold only this room's mobs.
     */
    private static @NotNull List<Mob> waves(
            final @NotNull ServerLevel level, final @NotNull Placed room) {
        return level.getEntitiesOfClass(
                Mob.class,
                area(room.box()).inflate(32.0),
                mob -> mob.entityTags().contains(PuzzleWrongAnswers.TAG));
    }

    /** Presses the room's submit button the way a player does. */
    private static void press(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull Placed room) {
        final BlockPos pos = room.submit();
        final InteractionResult result =
                level.getBlockState(pos)
                        .useWithoutItem(
                                level,
                                room.player(),
                                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(
                result.consumesAction(),
                "The submit button refused the press: " + describe(level, room));
    }

    private static @NotNull AABB area(final @NotNull BoundingBox box) {
        return new AABB(
                box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
    }
}
