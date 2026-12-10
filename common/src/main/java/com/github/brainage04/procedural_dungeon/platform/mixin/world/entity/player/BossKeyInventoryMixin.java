package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.player;

import com.github.brainage04.procedural_dungeon.lock.DungeonBossKeys;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** {@code /clear} deletes items from a player's inventory; a Boss Key it deletes is destroyed. */
@Mixin(Inventory.class)
public class BossKeyInventoryMixin {
    @Shadow @Final public @NotNull Player player;

    @Unique private @NotNull Set<UUID> procedural_dungeon$keysBeforeClear = Set.of();

    @Inject(method = "clearOrCountMatchingItems", at = @At("HEAD"))
    private void clearOrCountMatchingItems$noteKeys(
            final @NotNull Predicate<ItemStack> predicate,
            final boolean countingOnly,
            final int maxCount,
            final @NotNull Container craftSlots,
            final @NotNull CallbackInfoReturnable<Integer> cir) {
        // /clear without a count only counts.
        this.procedural_dungeon$keysBeforeClear =
                !countingOnly && this.player.level() instanceof ServerLevel
                        ? DungeonBossKeys.boundIds((Inventory) (Object) this)
                        : Set.of();
    }

    @Inject(method = "clearOrCountMatchingItems", at = @At("RETURN"))
    private void clearOrCountMatchingItems$reissueClearedKeys(
            final @NotNull Predicate<ItemStack> predicate,
            final boolean countingOnly,
            final int maxCount,
            final @NotNull Container craftSlots,
            final @NotNull CallbackInfoReturnable<Integer> cir) {
        if (!this.procedural_dungeon$keysBeforeClear.isEmpty()
                && this.player.level() instanceof ServerLevel level) {
            DungeonBossKeys.deletedFrom(
                    level.getServer(),
                    this.procedural_dungeon$keysBeforeClear,
                    (Inventory) (Object) this);
        }
        this.procedural_dungeon$keysBeforeClear = Set.of();
    }
}
