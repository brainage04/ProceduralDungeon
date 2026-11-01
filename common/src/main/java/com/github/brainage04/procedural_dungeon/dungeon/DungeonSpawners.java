package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;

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
public final class DungeonSpawners {
    private DungeonSpawners() {}

    /**
     * Whether {@code entityTag} is a mob id plus only Procedural Dungeon's own marker keys. Vanilla
     * counts any other key as spawn configuration and then skips {@code Mob.finalizeSpawn}, so this
     * is exactly the case where the dungeon's own tag must not hide the mob's vanilla gear.
     */
    public static boolean markerOnlyEntityTag(CompoundTag entityTag) {
        if (entityTag.getString("id").isEmpty()) {
            return false;
        }
        for (String key : entityTag.keySet()) {
            if (!key.equals("id") && !key.equals(FusedDungeonProcessor.SPAWNER_TIER_TAG)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The block entity data of a dungeon spawner for {@code entity} at {@code tier}, with {@code
     * roomSpawners} spawners sharing the room's mob cap.
     */
    public static CompoundTag spawnerTag(Identifier entity, int tier, int roomSpawners) {
        int tierIndex = Math.clamp(tier, 1, DungeonTier.values().length);
        DungeonTier spec = DungeonTier.values()[tierIndex - 1];
        // A room's spawners share the room's mob cap, so a room with many spawners never fills
        // past it.
        int budget =
                Math.clamp(
                        spec.spawnerRoomMobCap / Math.max(1, roomSpawners),
                        1,
                        spec.spawnerMaxNearbyEntities);

        CompoundTag nbt = new CompoundTag();
        nbt.put("components", new CompoundTag());
        nbt.putInt("MaxNearbyEntities", budget);
        nbt.putInt("RequiredPlayerRange", spec.spawnerRequiredPlayerRange);
        nbt.putInt("SpawnCount", spec.spawnerSpawnCount);
        nbt.put("SpawnData", spawnData(entity, tierIndex));
        nbt.putInt("MaxSpawnDelay", spec.spawnerMaxSpawnDelay);
        nbt.putString("id", "minecraft:mob_spawner");
        nbt.putInt("SpawnRange", spec.spawnerSpawnRange);
        nbt.putInt("Delay", 0);
        nbt.putInt("MinSpawnDelay", spec.spawnerMinSpawnDelay);
        nbt.put("SpawnPotentials", new ListTag());
        return nbt;
    }

    private static CompoundTag spawnData(Identifier entity, int tier) {
        CompoundTag spawnData = new CompoundTag();
        CompoundTag entityTag = new CompoundTag();
        entityTag.putString("id", entity.toString());
        entityTag.putInt(FusedDungeonProcessor.SPAWNER_TIER_TAG, tier);
        spawnData.put("entity", entityTag);
        return spawnData;
    }

    /**
     * The difficulty vanilla finalizes a dungeon spawner's mob with: the world's own difficulty,
     * floored so each tier carries the mob's vanilla gear a quarter further. Vanilla reads armour
     * and enchantment chances from this instance's special multiplier, so a dungeon scales gear
     * with vanilla's own numbers instead of a second equipment table.
     */
    public static DifficultyInstance difficultyFor(DifficultyInstance base, int tier) {
        if (tier < 1 || tier > DungeonTier.values().length) {
            return base;
        }
        float multiplier = (tier - 1) / (float) (DungeonTier.values().length - 1);
        float floor = 2.0F + 2.0F * multiplier;
        return base.getEffectiveDifficulty() >= floor ? base : new TierDifficulty(base, floor);
    }

    /**
     * A world difficulty raised to a dungeon tier's floor. The floor is a vanilla effective
     * difficulty, whose special multiplier is 0 at tier 1 and 1 (hard) at tier 5.
     */
    private static final class TierDifficulty extends DifficultyInstance {
        private final float effectiveDifficulty;

        private TierDifficulty(DifficultyInstance base, float effectiveDifficulty) {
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
        public boolean isHarderThan(float requiredDifficulty) {
            return this.effectiveDifficulty > requiredDifficulty;
        }

        @Override
        public float getSpecialMultiplier() {
            if (this.effectiveDifficulty < 2.0F) {
                return 0.0F;
            }
            return this.effectiveDifficulty > 4.0F
                    ? 1.0F
                    : (this.effectiveDifficulty - 2.0F) / 2.0F;
        }
    }
}
