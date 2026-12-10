package com.github.brainage04.procedural_dungeon.platform.mixin.server;

import com.github.brainage04.procedural_dungeon.reward.DeepBossTables;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A boss table past the built tiers that no data pack defines is made from the deepest built tier's
 * when it is looked up ({@link DeepBossTables}): there is no stored table for an endless run of
 * tiers.
 */
@Mixin(ReloadableServerRegistries.Holder.class)
public abstract class ReloadableServerRegistriesHolderMixin {
    @Inject(method = "getLootTable", at = @At("RETURN"), cancellable = true)
    private void getLootTable$deepBossTable(
            final @NotNull ResourceKey<LootTable> id,
            final @NotNull CallbackInfoReturnable<LootTable> cir) {
        if (cir.getReturnValue() != LootTable.EMPTY) {
            return;
        }
        final LootTable deep =
                DeepBossTables.table((ReloadableServerRegistries.Holder) (Object) this, id);
        if (deep != null) {
            cir.setReturnValue(deep);
        }
    }
}
