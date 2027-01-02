package com.github.brainage04.procedural_dungeon.forge;

import com.github.brainage04.procedural_dungeon.DeadEndGameTests;
import com.github.brainage04.procedural_dungeon.DrownedDepthsGameTests;
import com.github.brainage04.procedural_dungeon.DungeonGameTestSuite;
import com.github.brainage04.procedural_dungeon.EntranceGameTests;
import com.github.brainage04.procedural_dungeon.FloorLiquidGameTests;
import com.github.brainage04.procedural_dungeon.LockGameTests;
import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.ThemeStairsGameTests;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
import org.jetbrains.annotations.NotNull;

@Mod.EventBusSubscriber(modid = ProceduralDungeon.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public enum ForgeDungeonGameTests {
    ;

    @SubscribeEvent
    public static void registerTestFunctions(final @NotNull RegisterEvent event) {
        Stream.of(
                        DungeonGameTestSuite.tests(),
                        LockGameTests.tests(),
                        DeadEndGameTests.tests(),
                        FloorLiquidGameTests.tests(),
                        ThemeStairsGameTests.tests(),
                        EntranceGameTests.tests(),
                        DrownedDepthsGameTests.tests())
                .flatMap(List::stream)
                .forEach(
                        test ->
                                event.register(
                                        BuiltInRegistries.TEST_FUNCTION.key(),
                                        Identifier.fromNamespaceAndPath(
                                                ProceduralDungeon.MOD_ID, test.path()),
                                        test::function));
    }
}
