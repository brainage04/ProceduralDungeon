package com.github.brainage04.procedural_dungeon.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * A riptide spin for a mob: vanilla starts one only for a player ({@code
 * Player.startAutoSpinAttack}).
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("autoSpinAttackTicks")
    void proceduralDungeon$setAutoSpinAttackTicks(int ticks);

    @Invoker("setLivingEntityFlag")
    void proceduralDungeon$setLivingEntityFlag(int flag, boolean value);
}
