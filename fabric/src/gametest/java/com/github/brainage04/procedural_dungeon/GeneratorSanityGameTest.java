package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class GeneratorSanityGameTest {
    @GameTest(maxTicks = 400)
    public void usableBlocksKeepAReachableOpenFace(GameTestHelper helper) {
        GeneratorSanityGameTests.usableBlocksKeepAReachableOpenFace(helper);
    }

    @GameTest(maxTicks = 400)
    public void everyRoomIsCrossableFromEachEntranceToEachExit(GameTestHelper helper) {
        GeneratorSanityGameTests.everyRoomIsCrossable(helper);
    }

    @GameTest(maxTicks = 1200)
    public void spawnerRoomsStayWithinTheirCap(GameTestHelper helper) {
        GeneratorSanityGameTests.spawnerRoomsStayWithinTheirCap(helper);
    }

    @GameTest(maxTicks = 1200)
    public void spawnerPiecesNearTheBossStayWithinTheAreaCap(GameTestHelper helper) {
        GeneratorSanityGameTests.spawnersNearTheBossStayWithinTheAreaCap(helper);
    }

    @GameTest(maxTicks = 600)
    public void themedFloorsKeepTheirThemesPalette(GameTestHelper helper) {
        GeneratorSanityGameTests.themedFloorsKeepTheirThemesPalette(helper);
    }

    @GameTest(maxTicks = 600)
    public void cobwebsHangInEveryDimension(GameTestHelper helper) {
        GeneratorSanityGameTests.cobwebsHangInEveryDimension(helper);
    }

    @GameTest(maxTicks = 400)
    public void everyTrapTemplateTakesItsPlaceInACorridor(GameTestHelper helper) {
        GeneratorSanityGameTests.everyTrapTemplateTakesItsPlaceInACorridor(helper);
    }

    @GameTest(maxTicks = 400)
    public void phantomRoostJoinsEndCityFloorsFromTierFour(GameTestHelper helper) {
        GeneratorSanityGameTests.phantomRoostJoinsEndCityFloorsFromTierFour(helper);
    }

    @GameTest(maxTicks = 600)
    public void phantomRoostIsReachableAndSpawnsPhantoms(GameTestHelper helper) {
        GeneratorSanityGameTests.phantomRoostIsReachableAndSpawnsPhantoms(helper);
    }
}
