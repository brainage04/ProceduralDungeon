package com.github.brainage04.procedural_dungeon.platform.mixin.world.level;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawnerCaps;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.SpawnData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BaseSpawner.class)
public class BaseSpawnerMixin {
    @Shadow private int spawnDelay;
    @Shadow private int spawnCount;
    @Shadow private @Nullable SpawnData nextSpawnData;

    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void serverTick$areaCap(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull CallbackInfo ci) {
        if (this.spawnDelay > 0 || this.nextSpawnData == null) {
            return;
        }
        final int tier = DungeonSpawnerCaps.dungeonTier(this.nextSpawnData);
        if (tier <= 0) {
            return;
        }
        final int mobs = this.spawnCount * DungeonSpawnerCaps.mobsPerSpawn(this.nextSpawnData);
        if (DungeonSpawnerCaps.atAreaCap(level, pos, tier, mobs)) {
            this.spawnDelay = DungeonSpawnerCaps.RECHECK_TICKS;
            ci.cancel();
        }
    }

    // Vanilla skips Mob.finalizeSpawn when entity NBT holds keys beyond id.
    @WrapOperation(
            method = "serverTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;size()I"))
    private int serverTick$dungeonTagIsNoConfiguration(
            final @NotNull CompoundTag entityTag, final @NotNull Operation<Integer> original) {
        return DungeonSpawners.markerOnlyEntityTag(entityTag) ? 1 : original.call(entityTag);
    }
}
