package com.github.brainage04.procedural_dungeon.datagen.structure;

import java.util.Map;
import org.jetbrains.annotations.NotNull;

/** The vertical shaft that joins a surface entrance to the start room buried below it. */
enum DungeonShaft {
    ;

    /**
     * The start room variant used below entrances: a ceiling jigsaw named {@link #JIGSAW_NAME} and
     * a scaffolding column from its floor up through the ceiling hole.
     */
    static final @NotNull String START_TEMPLATE = "dungeon/start_shaft";

    static final @NotNull String JIGSAW_NAME = "procedural_dungeon:shaft";
    static final @NotNull String SCAFFOLDING =
            "minecraft:scaffolding[bottom=false,distance=0,waterlogged=false]";
    static final @NotNull Map<String, String> SCAFFOLDING_PROPERTIES =
            StructureBuilder.properties(
                    "bottom", "false",
                    "distance", "0",
                    "waterlogged", "false");
}
