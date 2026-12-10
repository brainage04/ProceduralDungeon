package com.github.brainage04.procedural_dungeon.fabric.platform.mixin.world.level;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawnerCaps;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.SpawnData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The difficulty vanilla finalizes a dungeon spawner's mob with, floored by the dungeon tier so
 * armour and enchantment chances follow the floor the party is on, and the tier's mob effects; the
 * mob's riders get both too. Fabric only: NeoForge replaces this {@code Mob.finalizeSpawn} call
 * with {@code EventHooks.finalizeMobSpawnSpawner}, which its own mixin wraps.
 */
@Mixin(BaseSpawner.class)
public class BaseSpawnerFinalizeMixin {
    @Shadow private @Nullable SpawnData nextSpawnData;

    @WrapOperation(
            method = "serverTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Mob;finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;"))
    private @Nullable SpawnGroupData serverTick$tierDifficulty(
            final @NotNull Mob mob,
            final @NotNull ServerLevelAccessor level,
            final @NotNull DifficultyInstance difficulty,
            final @NotNull EntitySpawnReason reason,
            final @Nullable SpawnGroupData groupData,
            final @NotNull Operation<SpawnGroupData> original,
            @Local(argsOnly = true) final @NotNull BlockPos spawner) {
        final int tier = DungeonSpawnerCaps.dungeonTier(this.nextSpawnData);
        final EnumDungeonTheme theme = DungeonSpawners.spawnerTheme(this.nextSpawnData);
        final DifficultyInstance tierDifficulty = DungeonSpawners.difficultyFor(difficulty, tier);
        final SpawnGroupData result = original.call(mob, level, tierDifficulty, reason, groupData);
        DungeonMobEffects.apply(mob, tier, theme, spawner);
        DungeonSpawners.finalizePassengers(
                mob, level, tierDifficulty, reason, tier, theme, spawner);
        return result;
    }
}
