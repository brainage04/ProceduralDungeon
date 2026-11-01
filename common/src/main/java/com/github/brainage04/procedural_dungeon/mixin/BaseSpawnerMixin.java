package com.github.brainage04.procedural_dungeon.mixin;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawnerCaps;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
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
 *
 * <p>Also keeps the vanilla spawn path arming its mobs: the tier Procedural Dungeon writes into the
 * spawn data is bookkeeping, and the difficulty vanilla finalizes a dungeon mob with follows the
 * tier.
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

    /**
     * Vanilla finalizes a spawner's mob only while its entity tag holds nothing but an id, and a
     * dungeon spawner carries its tier beside the id. The tier is bookkeeping, not configuration,
     * so it must not hide the mob from {@code Mob.finalizeSpawn}: without this every dungeon mob
     * spawns weaponless, with no armour and no enchantments.
     */
    @WrapOperation(
            method = "serverTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;size()I"))
    private int proceduralDungeon$dungeonTagIsNoConfiguration(
            CompoundTag entityTag, Operation<Integer> original) {
        return DungeonSpawners.markerOnlyEntityTag(entityTag) ? 1 : original.call(entityTag);
    }

    /**
     * The difficulty vanilla finalizes a dungeon spawner's mob with, floored by the dungeon tier so
     * armour and enchantment chances follow the floor the party is on.
     */
    @WrapOperation(
            method = "serverTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Mob;finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;"))
    private SpawnGroupData proceduralDungeon$tierDifficulty(
            Mob mob,
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            EntitySpawnReason reason,
            SpawnGroupData groupData,
            Operation<SpawnGroupData> original,
            @Local(argsOnly = true) BlockPos spawner) {
        int tier = DungeonSpawnerCaps.dungeonTier(this.nextSpawnData);
        SpawnGroupData result =
                original.call(
                        mob,
                        level,
                        DungeonSpawners.difficultyFor(difficulty, tier),
                        reason,
                        groupData);
        DungeonMobEffects.apply(
                mob, tier, DungeonSpawners.spawnerTheme(this.nextSpawnData), spawner);
        return result;
    }
}
