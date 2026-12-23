package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import org.jetbrains.annotations.NotNull;

public final class GeneratorSanityGameTest {
    @GameTest(maxTicks = 400)
    public void usableBlocksKeepAReachableOpenFace(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.usableBlocksKeepAReachableOpenFace(helper);
    }

    @GameTest(maxTicks = 400)
    public void everyRoomIsCrossableFromEachEntranceToEachExit(
            final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.everyRoomIsCrossable(helper);
    }

    @GameTest(maxTicks = 1200)
    public void spawnerRoomsStayWithinTheirCap(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.spawnerRoomsStayWithinTheirCap(helper);
    }

    @GameTest(maxTicks = 1200)
    public void spawnerPiecesNearTheBossStayWithinTheAreaCap(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.spawnersNearTheBossStayWithinTheAreaCap(helper);
    }

    @GameTest(maxTicks = 3000)
    public void litSpawnerRoomSpawnsFromEverySpawnerAndStaysWithinItsCap(
            final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.litSpawnerRoomSpawnsFromEverySpawnerAndStaysWithinItsCap(helper);
    }

    @GameTest(maxTicks = 100)
    public void everySpawnerTagAllowsAnyLight(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.everySpawnerTagAllowsAnyLight(helper);
    }

    @GameTest(maxTicks = 600)
    public void themedFloorsKeepTheirThemesPalette(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.themedFloorsKeepTheirThemesPalette(helper);
    }

    @GameTest(maxTicks = 600)
    public void cobwebsHangInEveryDimension(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.cobwebsHangInEveryDimension(helper);
    }

    @GameTest(maxTicks = 400)
    public void everyTrapTemplateTakesItsPlaceInACorridor(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.everyTrapTemplateTakesItsPlaceInACorridor(helper);
    }

    @GameTest(maxTicks = 400)
    public void phantomRoostJoinsEndCityFloorsFromTierFour(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.phantomRoostJoinsEndCityFloorsFromTierFour(helper);
    }

    @GameTest(maxTicks = 600)
    public void phantomRoostIsReachableAndSpawnsPhantoms(final @NotNull GameTestHelper helper) {
        GeneratorSanityGameTests.phantomRoostIsReachableAndSpawnsPhantoms(helper);
    }
}
