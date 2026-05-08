package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import java.util.List;
import net.minecraft.resources.Identifier;

public final class BakedThemeStructures {
    public static final List<String> BASE_STRUCTURES = List.of(
            "dungeon/start",
            "dungeon/hallway/small",
            "dungeon/hallway/medium",
            "dungeon/hallway/large",
            "dungeon/hallway/end/small",
            "dungeon/hallway/end/medium",
            "dungeon/hallway/end/large",
            "dungeon/hallway/loot/small",
            "dungeon/hallway/loot/medium",
            "dungeon/hallway/loot/large",
            "dungeon/hallway/room/armorsmith",
            "dungeon/hallway/room/enchanter",
            "dungeon/hallway/room/spawner_corridor",
            "dungeon/hallway/room/staircase_diagonal_down",
            "dungeon/hallway/room/staircase_diagonal_up",
            "dungeon/hallway/room/staircase_spiral_down",
            "dungeon/hallway/room/staircase_spiral_up",
            "dungeon/hallway/room/toolsmith",
            "dungeon/hallway/room/weaponsmith",
            "dungeon/hallway/trap/dripstone",
            "dungeon/hallway/trap/lava",
            "dungeon/hallway/trap/negative_potions",
            "dungeon/hallway/trap/spawners"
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
