package com.github.brainage04.procedural_dungeon.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ItemCombinerMenu;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The anvil's player, whose level decides whether the global mechanics apply. */
@Mixin(ItemCombinerMenu.class)
public interface ItemCombinerMenuAccessMixin {
    @Accessor("player")
    @NotNull
    Player proceduralDungeon$player();
}
