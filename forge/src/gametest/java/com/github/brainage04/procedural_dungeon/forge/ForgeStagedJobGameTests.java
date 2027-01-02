package com.github.brainage04.procedural_dungeon.forge;

import com.github.brainage04.procedural_dungeon.DungeonGameTestSuite;
import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.StagedJobGameTests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
import org.jetbrains.annotations.NotNull;

@Mod.EventBusSubscriber(modid = ProceduralDungeon.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public enum ForgeStagedJobGameTests {
    ;

    @SubscribeEvent
    public static void registerTestFunctions(final @NotNull RegisterEvent event) {
        for (final DungeonGameTestSuite.TestCase test : StagedJobGameTests.tests()) {
            event.register(
                    BuiltInRegistries.TEST_FUNCTION.key(),
                    Identifier.fromNamespaceAndPath(ProceduralDungeon.MOD_ID, test.path()),
                    test::function);
        }
    }
}
