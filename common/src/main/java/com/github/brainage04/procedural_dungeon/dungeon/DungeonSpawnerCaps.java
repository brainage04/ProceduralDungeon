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

/**
 * The mob cap of a dungeon area, checked by a dungeon spawner before it spawns.
 *
 * <p>A spawner's {@code MaxNearbyEntities} only counts the mobs of its own type around itself, so
 * several spawners in one room, a run of trap pieces in one hallway, or a spawner room beside the
 * boss room can stack their mobs into a crowd a player cannot clear. Every dungeon spawner
 * therefore also stops while the area around it already holds its tier's {@code spawner.areaMobCap}
 * hostile mobs.
 *
 * <p>A spawner is a dungeon spawner when its spawn data carries the dungeon tier that {@link
 * FusedDungeonProcessor} wrote into it; ordinary spawners are left to vanilla. The tag survives a
 * save and reload because it sits in the spawner's own spawn data, so no per-level bookkeeping is
 * needed.
 */
public enum DungeonSpawnerCaps {
    ;

    /**
     * Blocks around a spawner inside which the area cap counts mobs. A dungeon room is at most 17
     * blocks across, so this covers the spawner's room, the hallway or trap piece joining it, and
     * the stretch where two rooms meet.
     */
    public static final int AREA_RADIUS = 24;

    /** Ticks a spawner waits before it checks the area again while the cap is reached. */
    public static final int RECHECK_TICKS = SharedConstants.TICKS_PER_SECOND;

    /**
     * The dungeon tier of a spawner's spawn data, or 0 for a spawner Procedural Dungeon did not
     * configure.
     */
    public static int dungeonTier(final @Nullable SpawnData spawnData) {
        if (spawnData == null) {
            return 0;
        }
        return spawnData.getEntityToSpawn().getIntOr(FusedDungeonProcessor.SPAWNER_TIER_TAG, 0);
    }

    /**
     * Whether spawning {@code spawnCount} mobs now would take the area past its cap. The batch is
     * refused before it starts, so the cap holds even when a spawner spawns several mobs at once.
     */
    public static boolean atAreaCap(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final int tier,
            final int spawnCount) {
        if (tier < 1) {
            return false;
        }
        final int cap = EnumDungeonTier.countValue(tier, t -> t.spawnerAreaMobCap);
        return cap > 0 && monstersWithin(level, pos, AREA_RADIUS) + Math.max(1, spawnCount) > cap;
    }

    /**
     * Hostile mobs that count towards a cap: monsters, not named or summoned companions, and not
     * dungeon guardians.
     */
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
