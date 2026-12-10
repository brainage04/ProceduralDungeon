package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.monster;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import net.minecraft.world.entity.monster.Vex;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Vex.class)
public abstract class VexMixin {
    // Evoker calls setLimitedLife last after setOwner (Evoker.java:260-262).
    @Inject(method = "setLimitedLife", at = @At("TAIL"))
    private void setLimitedLife$markSummoned(final int lifeTicks, final @NotNull CallbackInfo ci) {
        DungeonMobEffects.markSummoned((Vex) (Object) this);
    }
}
