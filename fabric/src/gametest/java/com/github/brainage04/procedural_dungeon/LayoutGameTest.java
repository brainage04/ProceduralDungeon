package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public final class LayoutGameTest {
    @GameTest
    public void releasedServersReadSpecsFromTheJar(final @NotNull GameTestHelper helper) {
        LayoutGameTests.releasedServersReadSpecsFromTheJar(helper);
    }

    @GameTest
    public void solidDensitySamplesEachColumnOnce(final @NotNull GameTestHelper helper) {
        LayoutGameTests.solidDensitySamplesEachColumnOnce(helper);
    }

    @GameTest
    public void weightedTemplatesAreTriedOncePerSocket(final @NotNull GameTestHelper helper) {
        LayoutGameTests.weightedTemplatesAreTriedOncePerSocket(helper);
    }

    @GameTest
    public void bossKeyVaultIsOnAnotherBranch(final @NotNull GameTestHelper helper) {
        LayoutGameTests.bossKeyVaultIsOnAnotherBranch(helper);
    }

    @GameTest
    public void buriedProgressionRoomsAreCarvedOut(final @NotNull GameTestHelper helper) {
        LayoutGameTests.buriedProgressionRoomsAreCarvedOut(helper);
    }

    @GameTest(maxTicks = 1200)
    public void naturalStartsBuildInTheOverworld(final @NotNull GameTestHelper helper) {
        LayoutGameTests.naturalStartsBuild(helper, Level.OVERWORLD);
    }

    @GameTest(maxTicks = 1200)
    public void naturalStartsBuildInTheNether(final @NotNull GameTestHelper helper) {
        LayoutGameTests.naturalStartsBuild(helper, Level.NETHER);
    }

    @GameTest(maxTicks = 1200)
    public void naturalStartsBuildInTheEnd(final @NotNull GameTestHelper helper) {
        LayoutGameTests.naturalStartsBuild(helper, Level.END);
    }

    @GameTest(maxTicks = 1200)
    public void biomeIsReadAtTheStartPiece(final @NotNull GameTestHelper helper) {
        LayoutGameTests.biomeIsReadAtTheStartPiece(helper);
    }

    @GameTest
    public void savedElementsOf0f433effStillDecode(final @NotNull GameTestHelper helper) {
        LayoutGameTests.savedElementsOf0f433effStillDecode(helper);
    }

    @GameTest
    public void savedElementsOfOlderReleasesStillDecode(final @NotNull GameTestHelper helper) {
        LayoutGameTests.savedElementsOfOlderReleasesStillDecode(helper);
    }

    @GameTest
    public void terrainIsBuriedAroundEveryRoom(final @NotNull GameTestHelper helper) {
        LayoutGameTests.terrainIsBuriedAroundEveryRoom(helper);
    }

    @GameTest
    public void geometryCachesFollowReloadedTemplates(final @NotNull GameTestHelper helper) {
        LayoutGameTests.geometryCachesFollowReloadedTemplates(helper);
    }

    @GameTest(maxTicks = 1200)
    public void planFailuresStayAtTheBaseRateAsTheRoomsGrow(final @NotNull GameTestHelper helper) {
        LayoutGameTests.planFailuresStayAtTheBaseRateAsTheRoomsGrow(helper);
    }

    @GameTest(maxTicks = 1200)
    public void roomTargetsAreMetByMostSeeds(final @NotNull GameTestHelper helper) {
        LayoutGameTests.roomTargetsAreMetByMostSeeds(helper);
    }
}
