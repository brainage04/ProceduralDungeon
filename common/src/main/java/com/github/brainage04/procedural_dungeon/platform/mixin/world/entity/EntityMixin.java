package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonChampions;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import com.github.brainage04.procedural_dungeon.lock.DungeonBossKeys;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every way an entity leaves the world ends here: a destroyed Boss Key item gets reissued, and a
 * guardian gone for good releases its room's reward chests. A player who starts to see a champion
 * is sent its glow colour.
 */
@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void setRemoved$onRemoved(
            final Entity.@NotNull RemovalReason reason, final @NotNull CallbackInfo ci) {
        final Entity entity = (Entity) (Object) this;
        if (entity instanceof Mob mob && mob.entityTags().contains(EnumDungeonGuardian.TAG)) {
            // Every way out, an unload too: a guardian's unanswered hits are not worth keeping.
            GuardianCombat.forget(mob);
        }
        if (!reason.shouldDestroy()
                || entity.isRemoved()
                || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        if (entity instanceof ItemEntity item) {
            DungeonBossKeys.onItemEntityRemoved(item, reason);
        } else if (entity instanceof Mob mob
                && mob.entityTags().contains(EnumDungeonGuardian.TAG)) {
            DungeonLockManager.onGuardianRemoved(level, mob);
        }
    }

    @Inject(method = "startSeenByPlayer", at = @At("HEAD"))
    private void startSeenByPlayer$onSeen(
            final @NotNull ServerPlayer player, final @NotNull CallbackInfo ci) {
        if ((Object) this instanceof Mob mob) {
            DungeonChampions.seenBy(mob, player);
        }
    }
}
