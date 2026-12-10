package com.github.brainage04.procedural_dungeon.mixin;

import net.minecraft.world.entity.monster.Vex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A summoned vex's remaining life, which a deeper floor lengthens. */
@Mixin(Vex.class)
public interface VexAccessMixin {
    @Accessor("limitedLifeTicks")
    int proceduralDungeon$limitedLifeTicks();

    @Accessor("limitedLifeTicks")
    void proceduralDungeon$setLimitedLifeTicks(int ticks);
}
