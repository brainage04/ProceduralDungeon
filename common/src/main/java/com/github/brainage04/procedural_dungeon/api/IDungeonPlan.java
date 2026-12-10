package com.github.brainage04.procedural_dungeon.api;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

/**
 * A compiled dungeon layout, not yet placed anywhere. Immutable and position-independent: one plan
 * can be built any number of times at different origins, and each build is the same dungeon moved.
 * Only {@link ProceduralDungeonApi#plan} makes plans.
 */
public interface IDungeonPlan {
    @NotNull
    DungeonRequest request();

    int totalPieces();

    /**
     * The rooms a player walks into: loot rooms, smiths and the enchanter, miniboss and puzzle
     * rooms, the boss room and the boss key vault; not the start, corridors, hallway ends, traps,
     * stairs or spawner corridors. Equals {@link DungeonRequest#rooms()} for a targeted request.
     */
    int rooms();

    /**
     * The blocks the dungeon occupies relative to its origin: {@code bounds().moved(origin)} is the
     * built dungeon's bounds.
     */
    @NotNull
    BoundingBox bounds();
}
