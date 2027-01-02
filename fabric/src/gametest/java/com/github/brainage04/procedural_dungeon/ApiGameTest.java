package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.worldgen.structure.PlacementBoundaryGameTests;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import org.jetbrains.annotations.NotNull;

public final class ApiGameTest {
    @GameTest(maxTicks = 100)
    public void rotatedChunkClipsMatchVanilla(final @NotNull GameTestHelper helper) {
        PlacementBoundaryGameTests.rotatedChunkClipsMatchVanilla(helper);
    }

    @GameTest(maxTicks = 100)
    public void apiRejectsWorldEdgeOverruns(final @NotNull GameTestHelper helper) {
        PlacementBoundaryGameTests.apiRejectsWorldEdgeOverruns(helper);
    }

    @GameTest(
            maxTicks = 2_000_000,
            environment = "procedural_dungeon:api_plans_compile_off_thread_from_the_request_alone")
    public void apiPlansCompileOffThreadFromTheRequestAlone(final @NotNull GameTestHelper helper) {
        ApiGameTests.apiPlansCompileOffThreadFromTheRequestAlone(helper);
    }

    @GameTest(
            maxTicks = 400,
            environment =
                    "procedural_dungeon:api_build_follows_the_callers_budget_and_cancel_releases_its_tickets")
    public void apiBuildFollowsTheCallersBudgetAndCancelReleasesItsTickets(
            final @NotNull GameTestHelper helper) {
        ApiGameTests.apiBuildFollowsTheCallersBudgetAndCancelReleasesItsTickets(helper);
    }

    @GameTest(
            maxTicks = 400,
            environment = "procedural_dungeon:api_reset_and_forget_rebuild_and_drop_a_dungeon")
    public void apiResetAndForgetRebuildAndDropADungeon(final @NotNull GameTestHelper helper) {
        ApiGameTests.apiResetAndForgetRebuildAndDropADungeon(helper);
    }

    @GameTest(maxTicks = 100)
    public void apiRoomTargetsGiveExactlyThatManyRooms(final @NotNull GameTestHelper helper) {
        ApiGameTests.apiRoomTargetsGiveExactlyThatManyRooms(helper);
    }

    @GameTest(maxTicks = 100)
    public void apiEveryPoolTemplateHasAKind(final @NotNull GameTestHelper helper) {
        ApiGameTests.apiEveryPoolTemplateHasAKind(helper);
    }

    @GameTest(maxTicks = 100)
    public void apiUntargetedPlansKeepTheirLayoutAndDepthBoundsTargets(
            final @NotNull GameTestHelper helper) {
        ApiGameTests.apiUntargetedPlansKeepTheirLayoutAndDepthBoundsTargets(helper);
    }

    @GameTest(maxTicks = 100)
    public void apiEveryTierReachesItsRoomCap(final @NotNull GameTestHelper helper) {
        ApiGameTests.apiEveryTierReachesItsRoomCap(helper);
    }

    @GameTest(maxTicks = 800, environment = "procedural_dungeon:api_room_furnishings_are_breakable")
    public void apiRoomFurnishingsAreBreakable(final @NotNull GameTestHelper helper) {
        ApiGameTests.apiRoomFurnishingsAreBreakable(helper);
    }

    @GameTest(
            maxTicks = 800,
            environment = "procedural_dungeon:api_entrance_furnishings_are_breakable")
    public void apiEntranceFurnishingsAreBreakable(final @NotNull GameTestHelper helper) {
        ApiGameTests.apiEntranceFurnishingsAreBreakable(helper);
    }

    @GameTest(maxTicks = 800)
    public void apiBlockRecordsSeparateObstaclesFromStructure(
            final @NotNull GameTestHelper helper) {
        ApiGameTests.apiBlockRecordsSeparateObstaclesFromStructure(helper);
    }

    @GameTest(maxTicks = 800)
    public void apiATierEightDungeonBuildsTierFiveRoomsAndFightsAtTierEight(
            final @NotNull GameTestHelper helper) {
        ApiGameTests.apiATierEightDungeonBuildsTierFiveRoomsAndFightsAtTierEight(helper);
    }
}
