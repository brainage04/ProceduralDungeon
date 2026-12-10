package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;

public final class LayoutGameTest {
    @GameTest
    public void releasedServersReadSpecsFromTheJar(final GameTestHelper helper) {
        LayoutGameTests.releasedServersReadSpecsFromTheJar(helper);
    }

    @GameTest
    public void solidDensitySamplesEachColumnOnce(final GameTestHelper helper) {
        LayoutGameTests.solidDensitySamplesEachColumnOnce(helper);
    }

    @GameTest
    public void weightedTemplatesAreTriedOncePerSocket(final GameTestHelper helper) {
        LayoutGameTests.weightedTemplatesAreTriedOncePerSocket(helper);
    }

    @GameTest
    public void bossKeyVaultIsOnAnotherBranch(final GameTestHelper helper) {
        LayoutGameTests.bossKeyVaultIsOnAnotherBranch(helper);
    }

    @GameTest
    public void buriedProgressionRoomsAreCarvedOut(final GameTestHelper helper) {
        LayoutGameTests.buriedProgressionRoomsAreCarvedOut(helper);
    }

    @GameTest(maxTicks = 1200)
    public void naturalStartsBuildInTheOverworld(final GameTestHelper helper) {
        LayoutGameTests.naturalStartsBuild(helper, Level.OVERWORLD);
    }

    @GameTest(maxTicks = 1200)
    public void naturalStartsBuildInTheNether(final GameTestHelper helper) {
        LayoutGameTests.naturalStartsBuild(helper, Level.NETHER);
    }

    @GameTest(maxTicks = 1200)
    public void naturalStartsBuildInTheEnd(final GameTestHelper helper) {
        LayoutGameTests.naturalStartsBuild(helper, Level.END);
    }

    @GameTest(maxTicks = 1200)
    public void biomeIsReadAtTheStartPiece(final GameTestHelper helper) {
        LayoutGameTests.biomeIsReadAtTheStartPiece(helper);
    }

    @GameTest
    public void savedElementsOf0f433effStillDecode(final GameTestHelper helper) {
        LayoutGameTests.savedElementsOf0f433effStillDecode(helper);
    }

    @GameTest
    public void savedElementsOfOlderReleasesStillDecode(final GameTestHelper helper) {
        LayoutGameTests.savedElementsOfOlderReleasesStillDecode(helper);
    }

    @GameTest
    public void terrainIsBuriedAroundEveryRoom(final GameTestHelper helper) {
        LayoutGameTests.terrainIsBuriedAroundEveryRoom(helper);
    }

    @GameTest
    public void geometryCachesFollowReloadedTemplates(final GameTestHelper helper) {
        LayoutGameTests.geometryCachesFollowReloadedTemplates(helper);
    }

    @GameTest(maxTicks = 1200)
    public void planFailuresStayAtTheBaseRateAsTheRoomsGrow(final GameTestHelper helper) {
        LayoutGameTests.planFailuresStayAtTheBaseRateAsTheRoomsGrow(helper);
    }

    @GameTest(maxTicks = 1200)
    public void roomTargetsAreMetByMostSeeds(final GameTestHelper helper) {
        LayoutGameTests.roomTargetsAreMetByMostSeeds(helper);
    }
}
