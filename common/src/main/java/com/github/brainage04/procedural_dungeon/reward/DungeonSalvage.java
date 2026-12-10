package com.github.brainage04.procedural_dungeon.reward;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.LevelEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Grindstone salvage on top of the vanilla recipes:
 *
 * <ul>
 *   <li>an enchanted item and a plain book make an enchanted book of the item's enchantments; the
 *       item keeps its curses and loses the rest, and the book costs one experience level per
 *       enchantment level (at most 30);
 *   <li>an item carrying dungeon bonuses, alone, makes a {@link RelicEssence}; the item keeps
 *       everything else.
 * </ul>
 *
 * The inputs are never destroyed: taking the result strips the item in place.
 */
public enum DungeonSalvage {
    ;

    private static final int MAX_BOOK_COST = 30;

    public static @NotNull Optional<Grind> grind(
            final @NotNull ItemStack first, final @NotNull ItemStack second) {
        if (first.isEmpty() != second.isEmpty()) {
            final int slot = first.isEmpty() ? 1 : 0;
            final ItemStack item = slot == 0 ? first : second;
            if (item.getCount() == 1 && RelicEssence.hasBonuses(item)) {
                return Optional.of(new Grind(RelicEssence.extract(item), 0, slot, -1));
            }
            return Optional.empty();
        }
        final int bookSlot = first.is(Items.BOOK) ? 0 : second.is(Items.BOOK) ? 1 : -1;
        if (bookSlot < 0) {
            return Optional.empty();
        }
        final int itemSlot = 1 - bookSlot;
        final ItemStack item = itemSlot == 0 ? first : second;
        if (item.getCount() != 1 || item.is(Items.BOOK) || item.is(Items.ENCHANTED_BOOK)) {
            return Optional.empty();
        }
        final ItemEnchantments.Mutable extracted =
                new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        int levels = 0;
        for (final Object2IntMap.Entry<Holder<Enchantment>> entry :
                item.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()) {
            final Holder<Enchantment> enchantment = entry.getKey();
            if (!enchantment.is(EnchantmentTags.CURSE)) {
                extracted.set(enchantment, entry.getIntValue());
                levels += entry.getIntValue();
            }
        }
        if (levels == 0) {
            return Optional.empty();
        }
        final ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, extracted.toImmutable());
        return Optional.of(new Grind(book, Math.min(MAX_BOOK_COST, levels), itemSlot, bookSlot));
    }

    /**
     * Replaces the grindstone's input and result slots with ones that also accept salvage inputs
     * and settle salvage results, deferring to the vanilla slots otherwise.
     */
    public static void wrapGrindstoneSlots(
            final @NotNull NonNullList<Slot> slots,
            final @NotNull Container inputs,
            final @NotNull ContainerLevelAccess access) {
        for (int index = 0; index < 2; index++) {
            slots.set(index, new InputSlot(slots.get(index)));
        }
        slots.set(2, new ResultSlot(slots.get(2), inputs, access));
    }

    /**
     * A salvage result costing {@code cost} levels. {@code itemSlot} is the item being stripped;
     * {@code bookSlot} is the consumed book, or -1 when the result is an essence.
     */
    public record Grind(@NotNull ItemStack result, int cost, int itemSlot, int bookSlot) {
        public boolean affordable(final @NotNull Player player) {
            return player.hasInfiniteMaterials() || player.experienceLevel >= this.cost;
        }

        public void settle(final @NotNull Container inputs, final @NotNull Player player) {
            final ItemStack item = inputs.getItem(this.itemSlot);
            if (this.bookSlot < 0) {
                inputs.setItem(this.itemSlot, RelicEssence.strip(item));
            } else {
                final ItemStack stripped = item.copy();
                final ItemEnchantments remaining =
                        EnchantmentHelper.updateEnchantments(
                                stripped,
                                enchantments ->
                                        enchantments.removeIf(
                                                enchantment ->
                                                        !enchantment.is(EnchantmentTags.CURSE)));
                int repairCost = 0;
                for (int i = 0; i < remaining.size(); i++) {
                    repairCost = AnvilMenu.calculateIncreasedRepairCost(repairCost);
                }
                stripped.set(DataComponents.REPAIR_COST, repairCost);
                inputs.setItem(this.itemSlot, stripped);
                inputs.removeItem(this.bookSlot, 1);
                if (!player.hasInfiniteMaterials()) {
                    player.giveExperienceLevels(-this.cost);
                }
            }
        }
    }

    private static final class InputSlot extends Slot {
        private final @NotNull Slot vanilla;

        InputSlot(final @NotNull Slot vanilla) {
            super(vanilla.container, vanilla.getContainerSlot(), vanilla.x, vanilla.y);
            this.vanilla = vanilla;
            this.index = vanilla.index;
        }

        @Override
        public boolean mayPlace(final @NotNull ItemStack stack) {
            return this.vanilla.mayPlace(stack)
                    || stack.is(Items.BOOK)
                    || RelicEssence.hasBonuses(stack);
        }
    }

    private static final class ResultSlot extends Slot {
        private final @NotNull Slot vanilla;
        private final @NotNull Container inputs;
        private final @NotNull ContainerLevelAccess access;

        ResultSlot(
                final @NotNull Slot vanilla,
                final @NotNull Container inputs,
                final @NotNull ContainerLevelAccess access) {
            super(vanilla.container, vanilla.getContainerSlot(), vanilla.x, vanilla.y);
            this.vanilla = vanilla;
            this.inputs = inputs;
            this.access = access;
            this.index = vanilla.index;
        }

        private @NotNull Optional<Grind> current() {
            return grind(this.inputs.getItem(0), this.inputs.getItem(1));
        }

        @Override
        public boolean mayPlace(final @NotNull ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(final @NotNull Player player) {
            return this.current()
                    .map(grind -> grind.affordable(player))
                    .orElseGet(() -> this.vanilla.mayPickup(player));
        }

        @Override
        public void onTake(final @NotNull Player player, final @NotNull ItemStack carried) {
            final Optional<Grind> grind = this.current();
            if (grind.isEmpty()) {
                this.vanilla.onTake(player, carried);
                return;
            }
            grind.get().settle(this.inputs, player);
            this.access.execute(
                    (level, pos) -> level.levelEvent(LevelEvent.SOUND_GRINDSTONE_USED, pos, 0));
        }
    }
}
