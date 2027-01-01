package com.github.brainage04.procedural_dungeon.neoforge.platform.mixin.world.level;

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
import net.neoforged.neoforge.common.extensions.IOwnedSpawner;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// NeoForge patches BaseSpawner.serverTick to EventHooks.finalizeMobSpawnSpawner.
@Mixin(BaseSpawner.class)
public class BaseSpawnerFinalizeMixin {
    @Shadow private @Nullable SpawnData nextSpawnData;

    @WrapOperation(
            method = "serverTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/neoforged/neoforge/event/EventHooks;finalizeMobSpawnSpawner(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/SpawnGroupData;Lnet/neoforged/neoforge/common/extensions/IOwnedSpawner;Z)Lnet/neoforged/neoforge/event/entity/living/FinalizeSpawnEvent;"))
    private @NotNull FinalizeSpawnEvent serverTick$tierDifficulty(
            final @NotNull Mob mob,
            final @NotNull ServerLevelAccessor level,
            final @NotNull DifficultyInstance difficulty,
            final @NotNull EntitySpawnReason reason,
            final @Nullable SpawnGroupData groupData,
            final @Nullable IOwnedSpawner owner,
            final boolean finalize,
            final @NotNull Operation<FinalizeSpawnEvent> original,
            @Local(argsOnly = true) final @NotNull BlockPos spawner) {
        final int tier = DungeonSpawnerCaps.dungeonTier(this.nextSpawnData);
        final EnumDungeonTheme theme = DungeonSpawners.spawnerTheme(this.nextSpawnData);
        final DifficultyInstance tierDifficulty = DungeonSpawners.difficultyFor(difficulty, tier);
        final FinalizeSpawnEvent event =
                original.call(mob, level, tierDifficulty, reason, groupData, owner, finalize);
        if (finalize && !event.isCanceled()) {
            DungeonMobEffects.apply(mob, tier, theme, spawner);
            DungeonSpawners.finalizePassengers(
                    mob, level, tierDifficulty, reason, tier, theme, spawner);
        }
        return event;
    }
}
