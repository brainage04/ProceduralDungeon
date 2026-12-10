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

/**
 * The spawner block a dungeon room places: its mob cap, its delays, and the mob to spawn.
 *
 * <p>The mob's entity tag carries the dungeon tier beside its id because {@link DungeonSpawnerCaps}
 * reads the tier back from the block entity's saved spawn data. A spawner writes only its {@code
 * SpawnData} and {@code SpawnPotentials} when a chunk saves, so a tier kept anywhere else would be
 * lost on reload. The tier is bookkeeping, not entity configuration: {@link #markerOnlyEntityTag}
 * tells the vanilla spawner so, and keeps it finalizing the mob, which is what gives the mob its
 * vanilla weapon, armour and enchantments.
 */
public enum DungeonSpawners {
    ;

    /**
     * The share of the built tier's spawn delays each tier past it takes off, down to none: a
     * spawner with no delay spawns on every tick its mob cap allows (BaseSpawner.java:202-205).
     */
    public static final double DELAY_CUT_PER_DEEP_TIER = 0.05;

    /** Vanilla effective-difficulty bounds of {@code DifficultyInstance.getSpecialMultiplier}. */
    private static final float SPECIAL_MULTIPLIER_MIN_DIFFICULTY = 2.0F;

    private static final float SPECIAL_MULTIPLIER_MAX_DIFFICULTY = 4.0F;
    private static final float SPECIAL_MULTIPLIER_DIFFICULTY_SPAN =
            SPECIAL_MULTIPLIER_MAX_DIFFICULTY - SPECIAL_MULTIPLIER_MIN_DIFFICULTY;

    /**
     * Whether {@code entityTag} is a mob id plus only Procedural Dungeon's own marker keys, and on
     * a tag that carries the dungeon tier, passengers that are the same. Vanilla counts any other
     * key as spawn configuration and then skips {@code Mob.finalizeSpawn}, so this is exactly the
     * case where the dungeon's own tag must not hide the mob's vanilla gear. A rider is finalized
     * by {@link #finalizePassengers}; a spawner that is not the dungeon's keeps vanilla's rule.
     */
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

    /**
     * Finalizes the riders of a dungeon spawner's mob as vanilla finalized the mob, and gives them
     * the tier's mob effects. Vanilla's spawner loads a rider from the spawn data's {@code
     * Passengers} (EntityType.loadEntityRecursive, EntityType.java:395-401) but finalizes only the
     * mob at the root (BaseSpawner.java:166-170), so without this a skeleton horseman's rider
     * spawns without its bow.
     */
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

    /** The theme a spawner's spawn data names, or null for a spawner without one. */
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

    /**
     * The block entity data of a dungeon spawner for {@code entity} at {@code tier}, with {@code
     * roomSpawners} spawners sharing the room's mob cap.
     */
    public static @NotNull CompoundTag spawnerTag(
            final @NotNull Identifier entity, final int tier, final int roomSpawners) {
        return spawnerTag(entity, tier, roomSpawners, null);
    }

    /**
     * The block entity data of a spawner of {@code entity}, for a spawner that names no theme (a
     * test's, or a caller's own). The dungeon's own spawners use {@link
     * #spawnerTag(EnumDungeonTheme, int, int, RandomSource)}.
     */
    public static @NotNull CompoundTag spawnerTag(
            final @NotNull Identifier entity,
            final int tier,
            final int roomSpawners,
            final @Nullable EnumDungeonTheme theme) {
        final EnumDungeonTier spec =
                EnumDungeonTier.values()[Math.clamp(tier, 1, EnumDungeonTier.values().length) - 1];
        // A room's spawners share the room's mob cap, so a room with many spawners never fills
        // past it. Every count stops at the budget tier (DungeonTier.MOB_BUDGET_TIER): past it the
        // floor keeps that crowd and its mobs' strength rises instead.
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

    /**
     * The share of the deepest built tier's spawn delays a spawner of {@code tier} waits: {@link
     * #DELAY_CUT_PER_DEEP_TIER} less for each tier past it, down to none at tier 25. Its reach
     * keeps growing too ({@link EnumDungeonTier#spawnerValue}); its counts and its spawn range stop
     * at {@link EnumDungeonTier#MOB_BUDGET_TIER}, since vanilla scans the spawn range's box for
     * every mob it places (BaseSpawner.java:143-149).
     */
    public static double delayScale(final int tier) {
        final int deep = Math.max(0, tier - EnumDungeonTier.values().length);
        return Math.max(0.0, 1.0 - DELAY_CUT_PER_DEEP_TIER * deep);
    }

    /**
     * The block entity data of a dungeon spawner for {@code theme} at {@code tier}: the mob it
     * spawns next, and the weighted pool of every mob it may roll from at that tier.
     *
     * <p>Vanilla already rolls {@code SpawnPotentials} as a weighted list when it is not empty
     * ({@code BaseSpawner}), so a deeper floor needs no new spawn machinery: its pool is the
     * theme's own mobs plus the ones {@link DungeonMobTiers} adds at that tier. Every entry keeps
     * the tier in its entity tag, so {@link DungeonSpawnerCaps} still reads the tier back from the
     * block.
     */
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

    /** One mob of {@code pool}, drawn with the pool's weights. */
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

    /** {@code pool} as vanilla's weighted spawn potentials, each entry carrying the tier. */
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

    /**
     * The spawn data of {@code mob}: its entity tag with its rider as a passenger, the equipment
     * table vanilla's spawner dresses it from ({@code SpawnData.equipment}, applied after
     * finalizing at BaseSpawner.java:172), and for a mob that may spawn at any light, empty custom
     * spawn rules, whose light limits default to 0-15 (SpawnData.java:54-66).
     */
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

    /**
     * The difficulty vanilla finalizes a dungeon spawner's mob with: the world's own difficulty,
     * floored so each tier carries the mob's vanilla gear a quarter further, up to the deepest
     * built tier, which already rolls vanilla's hardest gear (DifficultyInstance.java:35-41: the
     * special multiplier is 1 from effective difficulty 4). A deeper tier keeps that floor. Vanilla
     * reads armour and enchantment chances from this instance's special multiplier, so a dungeon
     * scales gear with vanilla's own numbers instead of a second equipment table.
     */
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

    /**
     * A world difficulty raised to a dungeon tier's floor. The floor is a vanilla effective
     * difficulty, whose special multiplier is 0 at tier 1 and 1 (hard) at tier 5.
     */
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
