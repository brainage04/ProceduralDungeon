package com.github.brainage04.procedural_dungeon.platform.mixin.server.level;

import com.github.brainage04.procedural_dungeon.enchantment.DungeonSoulbound;
import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
    /**
     * A respawn after death (not an End exit, which keeps everything) takes back the soulbound
     * items the dead player kept.
     */
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void restoreFrom$restoreSoulbound(
            final @NotNull ServerPlayer oldPlayer,
            final boolean restoreAll,
            final @NotNull CallbackInfo ci) {
        if (!restoreAll && DungeonSwitches.globalMechanics(oldPlayer.level())) {
            DungeonSoulbound.transfer(
                    oldPlayer.getInventory(), ((ServerPlayer) (Object) this).getInventory());
        }
    }
}
