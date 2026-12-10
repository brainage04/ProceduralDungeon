package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

public enum DungeonSwarmRooms {
    ;

    public static final @NotNull String PHANTOM_ROOST = "phantom_roost";
    public static final int PHANTOM_ROOST_MIN_TIER = 4;

    public static @NotNull Identifier phantomRoost(final int tier) {
        return ProceduralDungeon.of(
                "dungeon/hallway/room/%s/tier_%d".formatted(PHANTOM_ROOST, tier));
    }
}
