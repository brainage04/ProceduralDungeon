package com.github.brainage04.procedural_dungeon.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * A riptide spin for a mob, which vanilla starts only for a player ({@code
 * Player.startAutoSpinAttack}), and the damage a hit last asked for, which the champion tests read
 * to see what a champion's attack asked for before armour and Resistance.
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessMixin {
    @Accessor("autoSpinAttackTicks")
    void proceduralDungeon$setAutoSpinAttackTicks(int ticks);

    @Invoker("setLivingEntityFlag")
    void proceduralDungeon$setLivingEntityFlag(int flag, boolean value);

    @Accessor("lastHurt")
    float proceduralDungeon$lastHurt();

    @Accessor("lastHurt")
    void proceduralDungeon$setLastHurt(float damage);
}
