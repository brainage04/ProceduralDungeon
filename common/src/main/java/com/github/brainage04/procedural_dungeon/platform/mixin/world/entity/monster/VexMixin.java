package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.monster;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import net.minecraft.world.entity.monster.Vex;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks a vex with its summoner's floor tier once the evoker's spell has given it an owner and a
 * life: the spell calls {@code setLimitedLife} last, after {@code setOwner} ({@code
 * Evoker.java:260-262}).
 */
@Mixin(Vex.class)
public abstract class VexMixin {
    @Inject(method = "setLimitedLife", at = @At("TAIL"))
    private void setLimitedLife$markSummoned(final int lifeTicks, final @NotNull CallbackInfo ci) {
        DungeonMobEffects.markSummoned((Vex) (Object) this);
    }
}
