package com.github.brainage04.procedural_dungeon.mixin;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawnerCaps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.SpawnData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Holds a dungeon spawner at its area's mob cap: while the monsters around it already fill the cap,
 * it waits instead of spawning, and it checks again every second. Vanilla only counts the mobs of
 * its own type near itself, so without this several spawners in one place stack into a crowd (the
 * owner met 34 next to the Dungeon Warden).
 */
@Mixin(BaseSpawner.class)
public class BaseSpawnerMixin {
    @Shadow private int spawnDelay;
    @Shadow private int spawnCount;
    @Shadow private SpawnData nextSpawnData;

    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void proceduralDungeon$areaCap(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        // Leave the vanilla countdown alone: the cap is only worth a check when a spawn is due.
        if (this.spawnDelay > 0 || this.nextSpawnData == null) {
            return;
        }
        int tier = DungeonSpawnerCaps.dungeonTier(this.nextSpawnData);
        if (tier <= 0) {
            return;
        }
        if (DungeonSpawnerCaps.atAreaCap(level, pos, tier, this.spawnCount)) {
            this.spawnDelay = DungeonSpawnerCaps.RECHECK_TICKS;
            ci.cancel();
        }
    }
}
