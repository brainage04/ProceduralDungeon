package com.github.brainage04.procedural_dungeon.lock;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobTiers;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The price of a wrong answer: every machine room carries one submit button, and pressing it while
 * the room's mechanism still refuses wakes the room. An alarm tolls ({@link #alarm}), the players
 * in the room are weakened and slowed ({@link #debuff}) and a wave of the dungeon theme's spawner
 * mobs comes into the room: two per tier, from the tier's own pool, with Strength from tier 5
 * ({@link #spawn}). The wave drops no loot and awards no experience, so it costs time and health
 * rather than rewarding a party for guessing.
 *
 * <p>A press is judged {@link #JUDGE_TICKS} after it, not at once. A room's circuit lags its last
 * control (twelve ticks in most families, up to fifty-six in the sluice), so a party that sets the
 * last control and presses submit in the same moment would otherwise be punished for a right
 * answer. If the room opens within that time, the press costs nothing.
 *
 * <p>The button is also what opens the room. The mechanism powering the chest is not enough: a
 * player must press the button with the mechanism set ({@link
 * DungeonLockManager#acceptSubmission}), and only then does the chest open and the button go. The
 * chest tells a player who clicks it with the right answer set but not submitted to press the
 * button, and the room's fanfare plays with the submission. A room may send at most one wave per
 * {@link #COOLDOWN_TICKS}, and the cooldown is kept in the level's {@link DungeonLockSaveData}, so
 * it survives a player leaving and rejoining, a chunk unloading, and a server restart.
 *
 * <p>A room never holds more than {@link #maxLive} of its own wave mobs: a press when the room is
 * full sends nothing, and a press when it is half full sends the difference.
 *
 * <p>The rising edge is read from the block's own {@code powered} state, one room per tick; the
 * rooms are the ones production recorded at placement, so nothing here scans the world. Pending
 * press states are cleared by the loaders' server stop hook ({@link #clear}).
 */
public final class PuzzleWrongAnswers {
    /** The scoreboard tag every wave mob carries, so its death can be kept lootless. */
    public static final @NotNull String TAG = ProceduralDungeon.of("wrong_answer_wave").toString();

    /** Ticks a room must wait between two wrong-answer waves: one minute. */
    public static final int COOLDOWN_TICKS = SharedConstants.TICKS_PER_MINUTE;

    /**
     * Ticks a press waits before it is judged: five seconds, about twice the slowest room's circuit
     * lag (the sluice's fifty-six ticks from its last control to an open chest, measured by the
     * {@code puzzle_wrong_answer_correct_answer_is_not_punished} test, which keeps this honest).
     */
    public static final int JUDGE_TICKS = 100;

    /**
     * How many waves' worth of wave mobs may stand in a room at once: two. A party that runs from a
     * wave and presses again after the minute meets the first wave's survivors and a second wave,
     * but no further press adds a mob until some die, so a room never fills with an unwinnable
     * crowd or a tick-time cost of its own. The cap is {@link #maxLive} of the room's tier.
     */
    private static final int LIVE_WAVES = 2;

    private static final long DEBUFF_BASE_SECONDS = 5L;
    private static final long DEBUFF_SECONDS_PER_TIER = 5L;
    private static final int DEBUFF_LEVEL_TIER_STEP = 4;
    private static final double BLOCK_CENTER_OFFSET = 0.5;
    private static final float FULL_YAW_DEGREES = 360.0F;
    private static final double LIVE_WAVE_SEARCH_PADDING = 16.0;

    /**
     * The button's pressed state as the last tick saw it, by {@code dimension:chest}. A release and
     * a second press is two edges; holding the state is none.
     */
    private static final @NotNull Map<String, Boolean> PRESSED = new HashMap<>();

    /** The game time a pressed room is judged at, by {@code dimension:chest}. */
    private static final @NotNull Map<String, Long> PENDING = new HashMap<>();

    /** The volume vanilla rings a bell at (BellBlock.java:136). */
    private static final float BELL_VOLUME = 2.0F;

    /** An octave under a rung bell: a toll, not a chime. */
    private static final float BELL_PITCH = 0.5F;

    /** The volume vanilla plays a shrieker's warning at (SculkShriekerBlockEntity.java:158). */
    private static final float WARNING_VOLUME = 5.0F;

    private PuzzleWrongAnswers() {}

    /**
     * The number of mobs a wrong answer sends at {@code tier}: two per tier, so two at tier 1 and
     * ten at tier 5, up to {@link EnumDungeonTier#MOB_BUDGET_TIER}'s sixty. Past it the wave keeps
     * that size and its mobs carry the floor's own strength ({@link
     * DungeonMobEffects#scaledDamage}).
     *
     * <p>A wave is not a spawner crowd: it is sent at most once a minute, into a room the party is
     * already in, and {@link #maxLive} holds it to two waves' worth. That is why it may stand above
     * the area cap a spawner checks ({@link EnumDungeonTier#countValue} of {@code
     * spawnerAreaMobCap}, 69 at the budget tier): the cap keeps spawners from stacking a crowd over
     * time, and a wave is the room's own answer to a wrong guess.
     */
    public static int waveSize(final int tier) {
        return 2 * Math.clamp(tier, 0, EnumDungeonTier.MOB_BUDGET_TIER);
    }

    /**
     * The Strength level every wave mob of {@code tier} wakes with: every dungeon mob's, {@link
     * DungeonMobEffects#strengthLevel} (none below tier 5, I at 5, II at 10, III at 15).
     */
    public static int strength(final int tier) {
        return DungeonMobEffects.strengthLevel(tier);
    }

    /** The most wave mobs a room of {@code tier} may hold at once: two waves' worth. */
    public static int maxLive(final int tier) {
        return LIVE_WAVES * waveSize(tier);
    }

    /**
     * Ticks of Weakness and Slowness a wrong answer gives the players in a room of {@code tier}: 10
     * seconds at tier 1 and 5 more per tier (30 at tier 5), with no top: from tier 11 the debuff
     * outlasts the room's one-minute cooldown.
     */
    public static int debuffTicks(final int tier) {
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        (long) SharedConstants.TICKS_PER_SECOND
                                * (DEBUFF_BASE_SECONDS + DEBUFF_SECONDS_PER_TIER * tier));
    }

    /**
     * The level of the Weakness and Slowness a wrong answer gives at {@code tier}: I at tiers 1 to
     * 4, II at 5 to 8, III at 9 to 12, one more every four tiers, with no top.
     */
    public static int debuffLevel(final int tier) {
        return 1 + (tier - 1) / DEBUFF_LEVEL_TIER_STEP;
    }

    /** Reads every recorded puzzle room once: removes solved buttons and answers presses. */
    public static void tick(final @NotNull MinecraftServer server) {
        for (final ServerLevel level : server.getAllLevels()) {
            final DungeonLockSaveData data = DungeonLockManager.existingData(level);
            if (data == null) {
                continue;
            }
            final List<DungeonLockSaveData.PuzzleRoom> rooms = data.puzzleRooms();
            if (rooms.isEmpty()) {
                continue;
            }
            final String dimension = level.dimension().identifier().toString();
            final Set<String> live = new HashSet<>();
            for (final DungeonLockSaveData.PuzzleRoom room : rooms) {
                if (room.submit().isEmpty()) {
                    continue;
                }
                final BlockPos submit = BlockPos.of(room.submit().orElseThrow());
                final BlockPos chest = BlockPos.of(room.chest());
                final String key = dimension + ":" + room.chest();
                live.add(key);
                if (!level.isLoaded(submit)) {
                    // Reading a room in an unloaded chunk would load it from this tick; wait until
                    // a player comes near enough for the chunk to be loaded normally.
                    PRESSED.remove(key);
                    PENDING.remove(key);
                    continue;
                }
                final BlockState state = level.getBlockState(submit);
                if (!state.is(DungeonPuzzleRooms.SUBMIT_BUTTON) || data.isSubmitted(room.chest())) {
                    PRESSED.remove(key);
                    PENDING.remove(key);
                    continue;
                }
                final long now = level.getGameTime();
                final Optional<Boolean> mechanism =
                        DungeonPuzzleRooms.mechanismSolved(level, chest);
                if (mechanism.isEmpty()) {
                    // The mechanism reaches into a chunk that is not loaded. Reading it would load
                    // that chunk from this tick, and reading it as unsolved would fail a right
                    // answer: wait, as for an unloaded button.
                    PRESSED.remove(key);
                    PENDING.remove(key);
                    continue;
                }
                final boolean solved = mechanism.get();
                final Long due = PENDING.get(key);
                if (due != null && (solved || now >= due)) {
                    PENDING.remove(key);
                    if (solved) {
                        // The room opened while the press was waiting: the answer was right.
                        accept(level, key, chest);
                        continue;
                    }
                    // Judged: the room has had its time to settle and still refuses its chest.
                    alarm(level, room.box(), submit);
                    debuff(level, room);
                    spawn(level, room, submit, state);
                    DungeonLockManager.recordWrongAnswerWave(level, chest, now);
                }
                final boolean pressed = state.getValue(ButtonBlock.POWERED);
                final boolean wasPressed = PRESSED.getOrDefault(key, false);
                PRESSED.put(key, pressed);
                if (!pressed || wasPressed || PENDING.containsKey(key)) {
                    continue;
                }
                if (solved) {
                    // A right answer, pressed: the chest opens, whatever the cooldown says.
                    accept(level, key, chest);
                    continue;
                }
                final long last = data.waveTime(room.chest());
                if (last != 0L && now - last < COOLDOWN_TICKS) {
                    continue;
                }
                PENDING.put(key, now + JUDGE_TICKS);
            }
            PRESSED.keySet()
                    .removeIf(key -> key.startsWith(dimension + ":") && !live.contains(key));
            PENDING.keySet()
                    .removeIf(key -> key.startsWith(dimension + ":") && !live.contains(key));
        }
    }

    /** A right answer was submitted: the room's chest may open, and its button goes. */
    private static void accept(
            final @NotNull ServerLevel level,
            final @NotNull String key,
            final @NotNull BlockPos chest) {
        PRESSED.remove(key);
        PENDING.remove(key);
        DungeonLockManager.acceptSubmission(level, chest);
    }

    /**
     * The room waking, played to everyone who can hear it ({@link PuzzleSolveFanfare#listeners}): a
     * bell tolled low under the warden's last warning, the sound a sculk shrieker plays at warning
     * level 3, one short of the warden's angry reply (SculkShriekerBlockEntity.java:51). Both use
     * the hostile channel the shrieker plays its warning on (SculkShriekerBlockEntity.java:158).
     */
    private static void alarm(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final @NotNull BlockPos submit) {
        final long seed = level.getRandom().nextLong();
        for (final ServerPlayer player : PuzzleSolveFanfare.listeners(level, box)) {
            sound(player, submit, SoundEvents.BELL_BLOCK, BELL_VOLUME, BELL_PITCH, seed);
            sound(player, submit, SoundEvents.WARDEN_NEARBY_CLOSEST, WARNING_VOLUME, 1.0F, seed);
        }
    }

    /**
     * Weakens and slows every player standing in the woken room, spectators aside: Weakness and
     * Slowness at {@link #debuffLevel} for {@link #debuffTicks} of the room's tier (owner, 15 Nov
     * 2026, A-1101).
     */
    private static void debuff(
            final @NotNull ServerLevel level, final DungeonLockSaveData.@NotNull PuzzleRoom room) {
        if (room.tier() < 1) {
            return;
        }
        final int ticks = debuffTicks(room.tier());
        final int amplifier = debuffLevel(room.tier()) - 1;
        for (final ServerPlayer player : level.players()) {
            if (player.isSpectator() || !room.box().isInside(player.blockPosition())) {
                continue;
            }
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, amplifier));
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, amplifier));
        }
    }

    private static void sound(
            final @NotNull ServerPlayer player,
            final @NotNull BlockPos pos,
            final @NotNull SoundEvent sound,
            final float volume,
            final float pitch,
            final long seed) {
        player.connection.send(
                new ClientboundSoundPacket(
                        BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                        SoundSource.HOSTILE,
                        pos.getX() + BLOCK_CENTER_OFFSET,
                        pos.getY() + BLOCK_CENTER_OFFSET,
                        pos.getZ() + BLOCK_CENTER_OFFSET,
                        volume,
                        pitch,
                        seed));
    }

    /**
     * Sends the room's wave: {@link #waveSize} mobs of the room's tier pool ({@link
     * DungeonMobTiers#pool}), on the room's floor, or fewer when the room already holds some of its
     * own wave mobs and {@link #maxLive} would be passed. Each wave mob carries the tier's mark, as
     * a spawner mob of that tier does ({@link DungeonMobEffects#apply}, no elites), and {@link
     * #strength} on top.
     */
    private static void spawn(
            final @NotNull ServerLevel level,
            final DungeonLockSaveData.@NotNull PuzzleRoom room,
            final @NotNull BlockPos submit,
            final @NotNull BlockState button) {
        final EnumDungeonTheme theme = EnumDungeonTheme.find(room.theme()).orElse(null);
        if (theme == null || room.tier() < 1) {
            return;
        }
        final int count =
                Math.min(
                        waveSize(room.tier()),
                        maxLive(room.tier()) - liveWaveMobs(level, room.box()));
        final List<EnumDungeonTheme.WeightedEntitySpec> mobs =
                DungeonMobTiers.pool(theme, room.tier());
        final List<BlockPos> spots =
                spots(level, room.box(), submit.relative(button.getValue(ButtonBlock.FACING)));
        final RandomSource random = level.getRandom();
        for (int i = 0; i < count; i++) {
            final Mob mob = create(level, pick(mobs, random));
            if (mob == null) {
                continue;
            }
            final BlockPos spot = spots.get(random.nextInt(spots.size()));
            mob.snapTo(
                    spot.getX() + BLOCK_CENTER_OFFSET,
                    spot.getY(),
                    spot.getZ() + BLOCK_CENTER_OFFSET,
                    random.nextFloat() * FULL_YAW_DEGREES,
                    0.0F);
            mob.finalizeSpawn(
                    level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.TRIGGERED, null);
            // A jockey's mount or rider would be a mob outside the wave, with loot of its own.
            final Entity mount = mob.getVehicle();
            if (mount != null) {
                mob.stopRiding();
                mount.discard();
            }
            for (final Entity rider : List.copyOf(mob.getPassengers())) {
                rider.discard();
            }
            DungeonMobEffects.apply(mob, room.tier(), null, spot);
            final int strength = strength(room.tier());
            if (strength > 0) {
                mob.addEffect(
                        new MobEffectInstance(
                                MobEffects.STRENGTH,
                                MobEffectInstance.INFINITE_DURATION,
                                strength - 1));
            }
            mob.addTag(TAG);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
        }
    }

    /**
     * The wave mobs alive in or near the room: those of the room's box and sixteen blocks around
     * it, since the doorway opens on the dungeon and a mob may wander out.
     */
    public static int liveWaveMobs(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final AABB area =
                new AABB(
                                box.minX(),
                                box.minY(),
                                box.minZ(),
                                box.maxX() + 1,
                                box.maxY() + 1,
                                box.maxZ() + 1)
                        .inflate(LIVE_WAVE_SEARCH_PADDING);
        return level.getEntitiesOfClass(Mob.class, area, mob -> mob.entityTags().contains(TAG))
                .size();
    }

    private static @Nullable Mob create(
            final @NotNull ServerLevel level, final @NotNull String id) {
        final EntityType<?> type =
                BuiltInRegistries.ENTITY_TYPE
                        .getOptional(Identifier.parse(id))
                        .orElseThrow(() -> new IllegalStateException("Unknown wave mob: " + id));
        final Entity entity = type.create(level, EntitySpawnReason.TRIGGERED);
        if (entity instanceof Mob mob) {
            return mob;
        }
        if (entity != null) {
            entity.discard();
        }
        return null;
    }

    private static @NotNull String pick(
            final @NotNull List<EnumDungeonTheme.WeightedEntitySpec> mobs,
            final @NotNull RandomSource random) {
        int total = 0;
        for (final EnumDungeonTheme.WeightedEntitySpec mob : mobs) {
            total += mob.weight();
        }
        int roll = random.nextInt(total);
        for (final EnumDungeonTheme.WeightedEntitySpec mob : mobs) {
            roll -= mob.weight();
            if (roll < 0) {
                return mob.entity();
            }
        }
        return mobs.getLast().entity();
    }

    /**
     * The standing spots of the room: the cells reachable through air from {@code start} (the cell
     * in front of the submit button, which a player has to reach), inside {@code box}, with air
     * above and a sturdy floor below. Walking the room's own air keeps the wave out of the sealed
     * machine behind its wall and works for a room placed in any rotation.
     */
    private static @NotNull List<BlockPos> spots(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final @NotNull BlockPos start) {
        final List<BlockPos> spots = new ArrayList<>();
        final Set<BlockPos> seen = new HashSet<>();
        final ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(start);
        seen.add(start);
        while (!open.isEmpty()) {
            final BlockPos pos = open.poll();
            if (level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.below())
                            .isFaceSturdy(level, pos.below(), Direction.UP)) {
                spots.add(pos);
            }
            for (final Direction direction : Direction.values()) {
                final BlockPos next = pos.relative(direction);
                if (box.isInside(next) && seen.add(next) && level.getBlockState(next).isAir()) {
                    open.add(next);
                }
            }
        }
        if (spots.isEmpty()) {
            spots.add(start);
        }
        return spots;
    }

    /** Drops every pressed-state record; a stopping server answers no more presses. */
    public static void clear() {
        PRESSED.clear();
        PENDING.clear();
    }
}
