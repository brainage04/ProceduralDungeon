package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.ai.goal;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RangedAttackGoal.class)
public abstract class RangedAttackGoalMixin {
    @Shadow @Final private @NotNull Mob mob;

    // Float Mth.floor is the post-throw wait (RangedAttackGoal.java:96-98).
    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;floor(F)I"))
    private int tick$throwSooner(final int ticks) {
        return DungeonMobEffects.attackInterval(this.mob, ticks);
    }
}
