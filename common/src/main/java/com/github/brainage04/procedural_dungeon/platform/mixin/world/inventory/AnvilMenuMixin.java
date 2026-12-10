package com.github.brainage04.procedural_dungeon.platform.mixin.world.inventory;

import com.github.brainage04.procedural_dungeon.reward.RelicEssence;
import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets an anvil carry an enchantment above its vanilla maximum, such as a dungeon reward's
 * Sharpness VI, onto another item. The cap becomes the highest level already on either input, so
 * combining two over-max items never climbs further. Also applies a {@link RelicEssence} placed in
 * the right-hand slot. Both apply only where {@link DungeonSwitches#globalMechanics} allows them.
 */
@Mixin(AnvilMenu.class)
public class AnvilMenuMixin {
    @Shadow @Final private @NotNull DataSlot cost;

    @Shadow private int repairItemCountCost;

    // NeoForge moves the vanilla body of createResult into createResultInternal.
    @WrapOperation(
            method = {"createResult", "createResultInternal"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
    private int createResult$keepOverMaxLevels(
            final @NotNull Enchantment enchantment, final @NotNull Operation<Integer> original) {
        final AnvilMenu menu = (AnvilMenu) (Object) this;
        if (!this.procedural_dungeon$enabled()) {
            return original.call(enchantment);
        }
        return Math.max(
                original.call(enchantment),
                Math.max(
                        procedural_dungeon$levelOn(
                                menu.getSlot(AnvilMenu.INPUT_SLOT).getItem(), enchantment),
                        procedural_dungeon$levelOn(
                                menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem(), enchantment)));
    }

    @Unique
    private static int procedural_dungeon$levelOn(
            final @NotNull ItemStack stack, final @NotNull Enchantment enchantment) {
        int level = 0;
        for (final Object2IntMap.Entry<Holder<Enchantment>> entry :
                EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            if (entry.getKey().value() == enchantment) {
                level = entry.getIntValue();
            }
        }
        return level;
    }

    // Vanilla returns early, with no result, for anything that is not a book or a matching repair
    // item.
    @Inject(
            method = {"createResult", "createResultInternal"},
            at = @At("RETURN"))
    private void createResult$applyEssence(final @NotNull CallbackInfo ci) {
        final AnvilMenu menu = (AnvilMenu) (Object) this;
        if (!this.procedural_dungeon$enabled()) {
            return;
        }
        RelicEssence.applyTo(
                        menu.getSlot(AnvilMenu.INPUT_SLOT).getItem(),
                        menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem())
                .ifPresent(
                        result -> {
                            menu.getSlot(AnvilMenu.RESULT_SLOT).set(result);
                            this.cost.set(RelicEssence.APPLY_COST);
                            this.repairItemCountCost = 0;
                        });
    }

    @Unique
    private boolean procedural_dungeon$enabled() {
        return DungeonSwitches.globalMechanics(
                ((ItemCombinerMenuAccessMixin) this).procedural_dungeon$player().level());
    }
}
