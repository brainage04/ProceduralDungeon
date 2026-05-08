package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import java.util.List;
import net.minecraft.resources.Identifier;

public final class BakedThemeStructures {
    public static final List<String> BASE_STRUCTURES = List.of(
            "dungeon/hallway/room/staircase_diagonal_down",
            "dungeon/hallway/room/staircase_diagonal_up",
            "dungeon/hallway/room/staircase_spiral_down",
            "dungeon/hallway/room/staircase_spiral_up"
    );

    private BakedThemeStructures() {
    }

    public static Identifier sourceId(String structure) {
        return ProceduralDungeon.of(structure);
    }

    public static Identifier bakedId(DungeonTheme theme, String structure) {
        return ProceduralDungeon.of("dungeon/baked/%s/%s".formatted(
                theme.getSerializedName(),
                structure.substring("dungeon/".length())
        ));
    }
}
