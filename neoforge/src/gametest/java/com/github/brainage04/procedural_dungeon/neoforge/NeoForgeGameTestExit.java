package com.github.brainage04.procedural_dungeon.neoforge;

import com.github.brainage04.procedural_dungeon.GameTestExit;
import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * Ends a finished GameTest run before the server saves its world ({@link GameTestExit}). NeoForge
 * posts {@code ServerStoppingEvent} when the server loop ends, before {@code stopServer}.
 */
@EventBusSubscriber(modid = ProceduralDungeon.MOD_ID)
public final class NeoForgeGameTestExit {
    private NeoForgeGameTestExit() {}

    @SubscribeEvent
    public static void serverStopping(final ServerStoppingEvent event) {
        GameTestExit.haltIfTestsDone(event.getServer());
    }
}
