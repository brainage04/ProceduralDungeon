package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.player;

import com.github.brainage04.procedural_dungeon.enchantment.DungeonSoulbound;
import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import java.util.Map;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Holds soulbound items back from the death drop; they stay in the dead player's inventory until
 * respawn. Only where {@link DungeonSwitches#globalMechanics} allows it in the level the player
 * died in.
 */
@Mixin(Inventory.class)
public class InventoryMixin {
    @Shadow @Final public @NotNull Player player;

    @Unique private @NotNull Map<Integer, ItemStack> procedural_dungeon$soulbound = Map.of();

    @Inject(method = "dropAll", at = @At("HEAD"))
    private void dropAll$holdBackSoulbound(final @NotNull CallbackInfo ci) {
        if (this.player.isDeadOrDying() && DungeonSwitches.globalMechanics(this.player.level())) {
            this.procedural_dungeon$soulbound =
                    DungeonSoulbound.holdBack((Inventory) (Object) this);
        }
    }

    @Inject(method = "dropAll", at = @At("TAIL"))
    private void dropAll$putBackSoulbound(final @NotNull CallbackInfo ci) {
        DungeonSoulbound.putBack((Inventory) (Object) this, this.procedural_dungeon$soulbound);
        this.procedural_dungeon$soulbound = Map.of();
    }
}
