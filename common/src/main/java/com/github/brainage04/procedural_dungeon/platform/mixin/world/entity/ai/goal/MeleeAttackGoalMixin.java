package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.ai.goal;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A deep mob chases faster and swings sooner. Its attack speed attribute cannot do it: only a
 * player reads {@code ATTACK_SPEED}, and a goal mob swings every 20 ticks from this goal's own
 * {@code adjustedTickDelay(20)} (MeleeAttackGoal.java:136, :151).
 */
@Mixin(MeleeAttackGoal.class)
public abstract class MeleeAttackGoalMixin {
    @Shadow @Final protected @NotNull PathfinderMob mob;

    @ModifyExpressionValue(
            method = {"start", "tick"},
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/ai/goal/MeleeAttackGoal;speedModifier:D"))
    private double start$chase(final double speedModifier) {
        return DungeonMobEffects.chaseModifier(this.mob, speedModifier);
    }

    @ModifyExpressionValue(
            method = "resetAttackCooldown",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/ai/goal/MeleeAttackGoal;adjustedTickDelay(I)I"))
    private int resetAttackCooldown$swingSooner(final int ticks) {
        return DungeonMobEffects.attackInterval(this.mob, ticks);
    }

    @ModifyReturnValue(method = "getAttackInterval", at = @At("RETURN"))
    private int getAttackInterval$swingSooner(final int ticks) {
        return DungeonMobEffects.attackInterval(this.mob, ticks);
    }
}
