package com.github.brainage04.procedural_dungeon.api;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

public interface IDungeonPlan {
    @NotNull
    DungeonRequest request();

    int totalPieces();

    int rooms();

    @NotNull
    BoundingBox bounds();
}
