package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum DungeonSpawnerCaps {
    ;

    public static final int AREA_RADIUS = 24;

    public static final int RECHECK_TICKS = SharedConstants.TICKS_PER_SECOND;

    public static int dungeonTier(final @Nullable SpawnData spawnData) {
        if (spawnData == null) {
            return 0;
        }
        return spawnData.getEntityToSpawn().getIntOr(FusedDungeonProcessor.SPAWNER_TIER_TAG, 0);
    }

    public static int mobsPerSpawn(final @NotNull SpawnData spawnData) {
        return 1 + spawnData.getEntityToSpawn().getListOrEmpty("Passengers").size();
    }

    public static boolean atAreaCap(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final int tier,
            final int mobs) {
        if (tier < 1) {
            return false;
        }
        final int cap = EnumDungeonTier.countValue(tier, t -> t.spawnerAreaMobCap);
        return cap > 0 && monstersWithin(level, pos, AREA_RADIUS) + Math.max(1, mobs) > cap;
    }

    public static int monstersWithin(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos, final int radius) {
        final AABB area =
                new AABB(
                        pos.getX() - radius,
                        pos.getY() - radius,
                        pos.getZ() - radius,
                        pos.getX() + radius + 1,
                        pos.getY() + radius + 1,
                        pos.getZ() + radius + 1);
        return level.getEntities(
                        EntityTypeTest.forClass(Mob.class),
                        area,
                        DungeonSpawnerCaps::countsTowardsCap)
                .size();
    }

    private static boolean countsTowardsCap(final @NotNull Mob mob) {
        return mob.getType().getCategory() == MobCategory.MONSTER && !mob.isPersistenceRequired();
    }
}
