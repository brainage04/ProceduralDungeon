package com.github.brainage04.procedural_dungeon.enchantment;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.NotNull;

public enum DungeonSoulbound {
    ;

    public static boolean isSoulbound(final @NotNull ItemStack stack) {
        for (final Holder<Enchantment> enchantment :
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).keySet()) {
            if (enchantment.is(DungeonEnchantments.SOULBOUND)) {
                return true;
            }
        }
        return false;
    }

    public static @NotNull Map<Integer, ItemStack> holdBack(final @NotNull Inventory inventory) {
        final Map<Integer, ItemStack> held = new HashMap<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            final ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && isSoulbound(stack)) {
                held.put(slot, stack);
                inventory.setItem(slot, ItemStack.EMPTY);
            }
        }
        return held;
    }

    public static void putBack(
            final @NotNull Inventory inventory, final @NotNull Map<Integer, ItemStack> held) {
        held.forEach(inventory::setItem);
    }

    public static void transfer(final @NotNull Inventory from, final @NotNull Inventory to) {
        for (int slot = 0; slot < from.getContainerSize(); slot++) {
            final ItemStack stack = from.getItem(slot);
            if (!stack.isEmpty() && isSoulbound(stack) && to.getItem(slot).isEmpty()) {
                to.setItem(slot, stack);
                from.setItem(slot, ItemStack.EMPTY);
            }
        }
    }
}
