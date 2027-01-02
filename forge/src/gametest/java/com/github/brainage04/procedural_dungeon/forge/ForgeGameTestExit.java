package com.github.brainage04.procedural_dungeon.forge;

import com.github.brainage04.procedural_dungeon.GameTestExit;
import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

@Mod.EventBusSubscriber(modid = ProceduralDungeon.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public enum ForgeGameTestExit {
    ;

    @SubscribeEvent
    public static void serverStopping(final @NotNull ServerStoppingEvent event) {
        GameTestExit.haltIfTestsDone(event.getServer());
    }
}
