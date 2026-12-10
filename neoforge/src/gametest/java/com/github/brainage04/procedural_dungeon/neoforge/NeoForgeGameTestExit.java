package com.github.brainage04.procedural_dungeon.neoforge;

import com.github.brainage04.procedural_dungeon.GameTestExit;
import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.NotNull;

@EventBusSubscriber(modid = ProceduralDungeon.MOD_ID)
public enum NeoForgeGameTestExit {
    ;

    @SubscribeEvent
    public static void serverStopping(final @NotNull ServerStoppingEvent event) {
        GameTestExit.haltIfTestsDone(event.getServer());
    }
}
