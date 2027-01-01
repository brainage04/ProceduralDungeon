package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.monster;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import net.minecraft.world.entity.monster.Blaze;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "net.minecraft.world.entity.monster.Blaze$BlazeAttackGoal")
public abstract class BlazeAttackGoalMixin {
    @Shadow @Final private @NotNull Blaze blaze;

    @ModifyConstant(
            method = "tick",
            constant = {@Constant(intValue = 60), @Constant(intValue = 100)})
    private int tick$volleySooner(final int ticks) {
        return DungeonMobEffects.attackInterval(this.blaze, ticks);
    }
}
