package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class BakedThemeStructurePreloader {
    private BakedThemeStructurePreloader() {
    }

    public static void initialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(BakedThemeStructurePreloader::preload);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                preload(server);
            }
        });
    }

    private static void preload(MinecraftServer server) {
        StructureTemplateManager manager = server.getStructureManager();
        long start = System.nanoTime();
        int requested = 0;
        int loaded = 0;

        for (String structure : BakedThemeStructures.BASE_STRUCTURES) {
            requested++;
            if (load(manager, BakedThemeStructures.sourceId(structure))) {
                loaded++;
            }
            for (DungeonTheme theme : DungeonTheme.values()) {
                requested++;
                if (load(manager, BakedThemeStructures.bakedId(theme, structure))) {
                    loaded++;
                }
            }
        }

        ProceduralDungeon.LOGGER.info(
                "Preloaded {}/{} dungeon structure templates in {} ms.",
                loaded,
                requested,
                String.format("%.2f", (System.nanoTime() - start) / 1_000_000.0)
        );
    }

    private static boolean load(StructureTemplateManager manager, Identifier id) {
        if (manager.get(id).isPresent()) {
            return true;
        }

        ProceduralDungeon.LOGGER.warn("Missing dungeon structure template during preload: {}", id);
        return false;
    }
}
