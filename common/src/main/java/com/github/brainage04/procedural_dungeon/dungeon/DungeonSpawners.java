package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.SpawnData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum DungeonSpawners {
    ;

    public static final double DELAY_CUT_PER_DEEP_TIER = 0.05;

    private static final float SPECIAL_MULTIPLIER_MIN_DIFFICULTY = 2.0F;

    private static final float SPECIAL_MULTIPLIER_MAX_DIFFICULTY = 4.0F;
    private static final float SPECIAL_MULTIPLIER_DIFFICULTY_SPAN =
            SPECIAL_MULTIPLIER_MAX_DIFFICULTY - SPECIAL_MULTIPLIER_MIN_DIFFICULTY;

    public static boolean markerOnlyEntityTag(final @NotNull CompoundTag entityTag) {
        if (entityTag.getString("id").isEmpty()) {
            return false;
        }
        for (final String key : entityTag.keySet()) {
            if (key.equals("Passengers")) {
                if (!entityTag.contains(FusedDungeonProcessor.SPAWNER_TIER_TAG)) {
                    return false;
                }
                final ListTag passengers = entityTag.getListOrEmpty("Passengers");
                for (int index = 0; index < passengers.size(); index++) {
                    if (!markerOnlyEntityTag(passengers.getCompoundOrEmpty(index))) {
                        return false;
                    }
                }
            } else if (!key.equals("id")
                    && !key.equals(FusedDungeonProcessor.SPAWNER_TIER_TAG)
                    && !key.equals(FusedDungeonProcessor.SPAWNER_THEME_TAG)) {
                return false;
            }
        }
        return true;
    }

    public static void finalizePassengers(
            final @NotNull Mob mob,
            final @NotNull ServerLevelAccessor level,
            final @NotNull DifficultyInstance difficulty,
            final @NotNull EntitySpawnReason reason,
            final int tier,
            final @Nullable EnumDungeonTheme theme,
            final @NotNull BlockPos spawner) {
        for (final Entity passenger : mob.getPassengers()) {
            if (passenger instanceof Mob rider) {
                rider.finalizeSpawn(level, difficulty, reason, null);
                DungeonMobEffects.apply(rider, tier, theme, spawner);
            }
        }
    }

    public static @Nullable EnumDungeonTheme spawnerTheme(final @Nullable SpawnData spawnData) {
        if (spawnData == null) {
            return null;
        }
        final String theme =
                spawnData
                        .getEntityToSpawn()
                        .getStringOr(FusedDungeonProcessor.SPAWNER_THEME_TAG, "");
        return theme.isEmpty() ? null : EnumDungeonTheme.find(theme).orElse(null);
    }

    public static @NotNull CompoundTag spawnerTag(
            final @NotNull Identifier entity, final int tier, final int roomSpawners) {
        return spawnerTag(entity, tier, roomSpawners, null);
    }

    public static @NotNull CompoundTag spawnerTag(
            final @NotNull Identifier entity,
            final int tier,
            final int roomSpawners,
            final @Nullable EnumDungeonTheme theme) {
        final EnumDungeonTier spec =
                EnumDungeonTier.values()[Math.clamp(tier, 1, EnumDungeonTier.values().length) - 1];
        final int budget =
                Math.clamp(
                        EnumDungeonTier.countValue(tier, t -> t.spawnerRoomMobCap)
                                / Math.max(1, roomSpawners),
                        1,
                        EnumDungeonTier.countValue(tier, t -> t.spawnerMaxNearbyEntities));

        final CompoundTag nbt = new CompoundTag();
        nbt.put("components", new CompoundTag());
        nbt.putInt("MaxNearbyEntities", budget);
        nbt.putInt(
                "RequiredPlayerRange",
                EnumDungeonTier.spawnerValue(tier, t -> t.spawnerRequiredPlayerRange));
        nbt.putInt("SpawnCount", EnumDungeonTier.countValue(tier, t -> t.spawnerSpawnCount));
        nbt.put("SpawnData", spawnData(entity, tier, theme));
        final double delayScale = delayScale(tier);
        nbt.putInt("MaxSpawnDelay", (int) Math.round(spec.spawnerMaxSpawnDelay * delayScale));
        nbt.putString("id", "minecraft:mob_spawner");
        nbt.putInt("SpawnRange", EnumDungeonTier.countValue(tier, t -> t.spawnerSpawnRange));
        nbt.putInt("Delay", 0);
        nbt.putInt("MinSpawnDelay", (int) Math.round(spec.spawnerMinSpawnDelay * delayScale));
        nbt.put("SpawnPotentials", new ListTag());
        return nbt;
    }

    public static double delayScale(final int tier) {
        final int deep = Math.max(0, tier - EnumDungeonTier.values().length);
        return Math.max(0.0, 1.0 - DELAY_CUT_PER_DEEP_TIER * deep);
    }

    public static @NotNull CompoundTag spawnerTag(
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final int roomSpawners,
            final @NotNull RandomSource random) {
        final List<EnumDungeonTheme.WeightedEntitySpec> pool = DungeonMobTiers.pool(theme, tier);
        if (pool.isEmpty()) {
            throw new IllegalStateException(
                    "Theme has no spawner mobs: " + theme.getSerializedName());
        }
        final EnumDungeonTheme.WeightedEntitySpec first = pick(pool, random);
        final CompoundTag nbt =
                spawnerTag(Identifier.parse(first.entity()), tier, roomSpawners, theme);
        nbt.put("SpawnData", spawnData(first, tier, theme));
        nbt.put("SpawnPotentials", potentials(pool, tier, theme));
        return nbt;
    }

    private static @NotNull EnumDungeonTheme.WeightedEntitySpec pick(
            final @NotNull List<EnumDungeonTheme.WeightedEntitySpec> pool,
            final @NotNull RandomSource random) {
        int total = 0;
        for (final EnumDungeonTheme.WeightedEntitySpec mob : pool) {
            total += Math.max(0, mob.weight());
        }
        int roll = total <= 0 ? 0 : random.nextInt(total);
        for (final EnumDungeonTheme.WeightedEntitySpec mob : pool) {
            roll -= Math.max(0, mob.weight());
            if (roll < 0) {
                return mob;
            }
        }
        return pool.getLast();
    }

    private static @NotNull ListTag potentials(
            final @NotNull List<EnumDungeonTheme.WeightedEntitySpec> pool,
            final int tier,
            final @NotNull EnumDungeonTheme theme) {
        final ListTag potentials = new ListTag();
        for (final EnumDungeonTheme.WeightedEntitySpec mob : pool) {
            if (mob.weight() <= 0) {
                continue;
            }
            final CompoundTag entry = new CompoundTag();
            entry.putInt("weight", mob.weight());
            entry.put("data", spawnData(mob, tier, theme));
            potentials.add(entry);
        }
        return potentials;
    }

    private static @NotNull CompoundTag spawnData(
            final @NotNull EnumDungeonTheme.WeightedEntitySpec mob,
            final int tier,
            final @NotNull EnumDungeonTheme theme) {
        final CompoundTag spawnData = spawnData(Identifier.parse(mob.entity()), tier, theme);
        if (mob.rider() != null) {
            final CompoundTag rider = new CompoundTag();
            rider.putString("id", mob.rider());
            final ListTag passengers = new ListTag();
            passengers.add(rider);
            spawnData.getCompoundOrEmpty("entity").put("Passengers", passengers);
        }
        if (mob.equipment() != null) {
            final CompoundTag equipment = new CompoundTag();
            equipment.putString("loot_table", mob.equipment());
            spawnData.put("equipment", equipment);
        }
        if (mob.anyLight()) {
            spawnData.put("custom_spawn_rules", new CompoundTag());
        }
        return spawnData;
    }

    private static @NotNull CompoundTag spawnData(
            final @NotNull Identifier entity,
            final int tier,
            final @Nullable EnumDungeonTheme theme) {
        final CompoundTag spawnData = new CompoundTag();
        final CompoundTag entityTag = new CompoundTag();
        entityTag.putString("id", entity.toString());
        entityTag.putInt(FusedDungeonProcessor.SPAWNER_TIER_TAG, tier);
        if (theme != null) {
            entityTag.putString(FusedDungeonProcessor.SPAWNER_THEME_TAG, theme.getSerializedName());
        }
        spawnData.put("entity", entityTag);
        return spawnData;
    }

    public static @NotNull DifficultyInstance difficultyFor(
            final @NotNull DifficultyInstance base, final int tier) {
        if (tier < 1) {
            return base;
        }
        final int tiers = EnumDungeonTier.values().length;
        final float multiplier = (Math.min(tier, tiers) - 1) / (float) (tiers - 1);
        final float floor =
                SPECIAL_MULTIPLIER_MIN_DIFFICULTY + SPECIAL_MULTIPLIER_DIFFICULTY_SPAN * multiplier;
        return base.getEffectiveDifficulty() >= floor ? base : new TierDifficulty(base, floor);
    }

    private static final class TierDifficulty extends DifficultyInstance {
        private final float effectiveDifficulty;

        private TierDifficulty(
                final @NotNull DifficultyInstance base, final float effectiveDifficulty) {
            super(base.getDifficulty(), 0L, 0L, 0.0F);
            this.effectiveDifficulty = effectiveDifficulty;
        }

        @Override
        public float getEffectiveDifficulty() {
            return this.effectiveDifficulty;
        }

        @Override
        public boolean isHard() {
            return this.effectiveDifficulty >= Difficulty.HARD.ordinal();
        }

        @Override
        public boolean isHarderThan(final float requiredDifficulty) {
            return this.effectiveDifficulty > requiredDifficulty;
        }

        @Override
        public float getSpecialMultiplier() {
            if (this.effectiveDifficulty < SPECIAL_MULTIPLIER_MIN_DIFFICULTY) {
                return 0.0F;
            }
            return this.effectiveDifficulty > SPECIAL_MULTIPLIER_MAX_DIFFICULTY
                    ? 1.0F
                    : (this.effectiveDifficulty - SPECIAL_MULTIPLIER_MIN_DIFFICULTY)
                            / SPECIAL_MULTIPLIER_DIFFICULTY_SPAN;
        }
    }
}
