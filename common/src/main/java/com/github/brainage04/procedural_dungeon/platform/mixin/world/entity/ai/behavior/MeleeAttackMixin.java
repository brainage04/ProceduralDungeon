package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.ai.behavior;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.MeleeAttack;
import net.minecraft.world.entity.ai.behavior.declarative.MemoryAccessor;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A deep brain mob (a piglin brute, a zoglin) swings sooner: the cooldown it sets after a swing
 * shrinks. The swing is the innermost lambda of {@code MeleeAttack.create}, compiled as {@code
 * lambda$create$3} in 26.3 (javap on minecraft-common.jar).
 */
@Mixin(MeleeAttack.class)
public abstract class MeleeAttackMixin {
    @WrapOperation(
            method = "lambda$create$3",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/ai/behavior/declarative/MemoryAccessor;setWithExpiry(Ljava/lang/Object;J)V"))
    private static void create$swingSooner(
            final @NotNull MemoryAccessor<?, ?> cooldown,
            final @NotNull Object value,
            final long ticks,
            final @NotNull Operation<Void> original,
            @Local(argsOnly = true) final @NotNull Mob body) {
        original.call(cooldown, value, (long) DungeonMobEffects.attackInterval(body, (int) ticks));
    }
}
