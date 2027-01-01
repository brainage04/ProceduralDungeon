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

public final class PuzzleWrongAnswers {
    public static final @NotNull String TAG = ProceduralDungeon.of("wrong_answer_wave").toString();

    public static final int COOLDOWN_TICKS = SharedConstants.TICKS_PER_MINUTE;

    public static final int JUDGE_TICKS = 100;

    private static final int LIVE_WAVES = 2;

    private static final long DEBUFF_BASE_SECONDS = 5L;
    private static final long DEBUFF_SECONDS_PER_TIER = 5L;
    private static final int DEBUFF_LEVEL_TIER_STEP = 4;
    private static final double BLOCK_CENTER_OFFSET = 0.5;
    private static final float FULL_YAW_DEGREES = 360.0F;
    private static final double LIVE_WAVE_SEARCH_PADDING = 16.0;

    private static final @NotNull Map<String, Boolean> PRESSED = new HashMap<>();

    private static final @NotNull Map<String, Long> PENDING = new HashMap<>();

    private static final float BELL_VOLUME = 2.0F;

    private static final float BELL_PITCH = 0.5F;

    private static final float WARNING_VOLUME = 5.0F;

    private PuzzleWrongAnswers() {}

    public static int waveSize(final int tier) {
        return 2 * Math.clamp(tier, 0, EnumDungeonTier.MOB_BUDGET_TIER);
    }

    public static int strength(final int tier) {
        return DungeonMobEffects.strengthLevel(tier);
    }

    public static int maxLive(final int tier) {
        return LIVE_WAVES * waveSize(tier);
    }

    public static int debuffTicks(final int tier) {
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        (long) SharedConstants.TICKS_PER_SECOND
                                * (DEBUFF_BASE_SECONDS + DEBUFF_SECONDS_PER_TIER * tier));
    }

    public static int debuffLevel(final int tier) {
        return 1 + (tier - 1) / DEBUFF_LEVEL_TIER_STEP;
    }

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
                    PRESSED.remove(key);
                    PENDING.remove(key);
                    continue;
                }
                final boolean solved = mechanism.get();
                final Long due = PENDING.get(key);
                if (due != null && (solved || now >= due)) {
                    PENDING.remove(key);
                    if (solved) {
                        accept(level, key, chest);
                        continue;
                    }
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

    private static void accept(
            final @NotNull ServerLevel level,
            final @NotNull String key,
            final @NotNull BlockPos chest) {
        PRESSED.remove(key);
        PENDING.remove(key);
        DungeonLockManager.acceptSubmission(level, chest);
    }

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

    public static void clear() {
        PRESSED.clear();
        PENDING.clear();
    }
}
