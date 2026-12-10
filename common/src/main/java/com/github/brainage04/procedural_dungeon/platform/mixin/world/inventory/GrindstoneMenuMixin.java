package com.github.brainage04.procedural_dungeon.platform.mixin.world.inventory;

import com.github.brainage04.procedural_dungeon.reward.DungeonSalvage;
import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds {@link DungeonSalvage} to the grindstone, where {@link DungeonSwitches#grindstoneSalvage}
 * allows it when the menu opens.
 */
@Mixin(GrindstoneMenu.class)
public class GrindstoneMenuMixin {
    @Shadow @Final private @NotNull Container repairSlots;

    @Unique private boolean procedural_dungeon$salvage;

    @Inject(
            method =
                    "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("TAIL"))
    private void init$wrapSlots(
            final int containerId,
            final @NotNull Inventory inventory,
            final @NotNull ContainerLevelAccess access,
            final @NotNull CallbackInfo ci) {
        this.procedural_dungeon$salvage =
                access.evaluate((level, pos) -> DungeonSwitches.grindstoneSalvage(level), true);
        if (this.procedural_dungeon$salvage) {
            DungeonSalvage.wrapGrindstoneSlots(
                    ((AbstractContainerMenu) (Object) this).slots, this.repairSlots, access);
        }
    }

    @Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
    private void computeResult$salvage(
            final @NotNull ItemStack input,
            final @NotNull ItemStack additional,
            final @NotNull CallbackInfoReturnable<ItemStack> cir) {
        if (this.procedural_dungeon$salvage) {
            DungeonSalvage.grind(input, additional)
                    .ifPresent(grind -> cir.setReturnValue(grind.result()));
        }
    }
}
