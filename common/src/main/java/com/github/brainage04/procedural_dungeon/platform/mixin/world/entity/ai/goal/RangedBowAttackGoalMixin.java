package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.ai.goal;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RangedBowAttackGoal.class)
public abstract class RangedBowAttackGoalMixin {
    // mob is Monster in vanilla and Mob in NeoForge, so capture from init instead of @Shadow.
    @Unique private @Nullable Mob procedural_dungeon$mob;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void init$tail(
            @Coerce final @NotNull Mob mob,
            final double speedModifier,
            final int attackIntervalMin,
            final float attackRadius,
            final @NotNull CallbackInfo ci) {
        this.procedural_dungeon$mob = mob;
    }

    @ModifyExpressionValue(
            method = "tick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/ai/goal/RangedBowAttackGoal;attackIntervalMin:I"))
    private int tick$shootSooner(final int ticks) {
        return DungeonMobEffects.attackInterval(this.procedural_dungeon$mob, ticks);
    }
}
