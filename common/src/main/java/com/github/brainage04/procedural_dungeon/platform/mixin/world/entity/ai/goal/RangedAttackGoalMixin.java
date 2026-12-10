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

/**
 * A deep witch (or trident drowned) waits less between throws: the wait it sets after each throw
 * shrinks. Only that one is the float {@code Mth.floor} in {@code tick}; the first wait, before any
 * throw, is the double one (RangedAttackGoal.java:96-98).
 */
@Mixin(RangedAttackGoal.class)
public abstract class RangedAttackGoalMixin {
    @Shadow @Final private @NotNull Mob mob;

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;floor(F)I"))
    private int tick$throwSooner(final int ticks) {
        return DungeonMobEffects.attackInterval(this.mob, ticks);
    }
}
