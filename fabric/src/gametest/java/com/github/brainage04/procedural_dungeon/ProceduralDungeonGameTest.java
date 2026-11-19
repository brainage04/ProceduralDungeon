package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class ProceduralDungeonGameTest {
    @GameTest
    public void puzzleRoomsStartSettled(GameTestHelper helper) {
        DungeonGameTestSuite.puzzleRoomsStartSettled(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleLadderCluesPinTheirAnswer(GameTestHelper helper) {
        PuzzleLadderGameTests.cluesPinTheirAnswer(helper);
    }

    @GameTest
    public void puzzleSignsFitTheClient(GameTestHelper helper) {
        PuzzleLadderGameTests.signsFitTheClient(helper);
    }

    @GameTest
    public void puzzleLeverSignsReadLeftToRight(GameTestHelper helper) {
        PuzzleLadderGameTests.leverSignsReadLeftToRight(helper);
    }

    @GameTest
    public void puzzleCrafterRoomLeversStayOffTheCrafter(GameTestHelper helper) {
        PuzzleLadderGameTests.crafterRoomLeversStayOffTheCrafter(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWallsHoldNoLava(GameTestHelper helper) {
        PuzzleLadderGameTests.wallsHoldNoLava(helper);
    }

    @GameTest(maxTicks = 2600)
    public void puzzleRoomsWaitForEntityTicking(GameTestHelper helper) {
        PuzzleLadderGameTests.roomsWaitForEntityTicking(helper);
    }

    @GameTest(maxTicks = 400)
    public void puzzleAnswerDrawRefusesAnImpossibleRequest(GameTestHelper helper) {
        PuzzleLadderGameTests.answerDrawRefusesAnImpossibleRequest(helper);
    }

    @GameTest
    public void puzzleLadderAnswersAndCluesVary(GameTestHelper helper) {
        PuzzleLadderGameTests.answersAndCluesVary(helper);
    }

    @GameTest(maxTicks = 30000)
    public void puzzleEveryRoomOpensForItsOwnAnswer(GameTestHelper helper) {
        PuzzleLadderGameTests.everyRoomOpensForItsOwnAnswer(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleTargetsRoomDoesNotBurn(GameTestHelper helper) {
        PuzzleLadderGameTests.targetsRoomDoesNotBurn(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleLadderSolvesAtEveryTier(GameTestHelper helper) {
        PuzzleLadderGameTests.solvesAtEveryTier(helper);
    }

    @GameTest(maxTicks = 1200)
    public void bookshelfPuzzleIsSolvableWithEmptyHands(GameTestHelper helper) {
        PuzzleLadderGameTests.bookshelfSolvableEmptyHanded(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWaveGrowsWithTheTier(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.waveGrowsWithTheTier(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWrongAnswerCorrectAnswerIsNotPunished(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.correctAnswerIsNotPunished(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleWrongAnswerRightAnswerOpensOnlyOnSubmit(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.rightAnswerOpensOnlyOnSubmit(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWrongAnswerRoomWithoutAButtonOpensOnItsMechanism(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.roomWithoutAButtonOpensOnItsMechanism(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerRepeatPressKeepsTheJudgingTime(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.repeatPressKeepsTheJudgingTime(helper);
    }

    @GameTest(maxTicks = 300)
    public void puzzleWrongAnswerLiveCountReachesSixteenBlocks(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.liveCountReachesSixteenBlocks(helper);
    }

    @GameTest(maxTicks = 100)
    public void puzzleWrongAnswerNoRuleTurnsABlockIntoAFluid(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.noRuleTurnsABlockIntoAFluid(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleWrongAnswerLiveWaveIsCapped(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.liveWaveIsCapped(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleWrongAnswerCoolsDownPerRoom(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.coolsDownPerRoom(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerCooldownIsSaved(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.cooldownIsSaved(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWaveDropsNothing(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.waveDropsNothing(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerButtonLeavesASolvedRoom(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonLeavesASolvedRoom(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerButtonIgnoresArrows(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonIgnoresArrows(helper);
    }

    @GameTest
    public void puzzleWrongAnswerButtonNeverRots(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonNeverRots(helper);
    }

    @GameTest
    public void puzzleWrongAnswerTemplatesCarryOneButton(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.templatesCarryOneButton(helper);
    }

    @GameTest
    public void puzzleWrongAnswerEveryThemeHasWaveMobs(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.everyThemeHasWaveMobs(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerTollsTheRoomAwake(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wrongAnswerTollsTheRoomAwake(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWakeHardensWithTheTier(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wakeHardensWithTheTier(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleChestRefusesRightAndWrongAlikeBeforeSubmit(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.chestRefusesRightAndWrongAlikeBeforeSubmit(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWeakensAndSlowsTheRoom(GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wrongAnswerWeakensAndSlowsTheRoom(helper);
    }

    @GameTest
    public void variantCatalogIsStableAndComplete(GameTestHelper helper) {
        DungeonGameTestSuite.variantCatalogIsStableAndComplete(helper);
    }

    @GameTest
    public void seededLootSelectionIsRepeatableAndTierBounded(GameTestHelper helper) {
        DungeonGameTestSuite.seededLootSelectionIsRepeatableAndTierBounded(helper);
    }

    @GameTest
    public void everyLayoutHasABossRoomAndABossKeyVault(GameTestHelper helper) {
        DungeonGameTestSuite.everyLayoutHasABossRoomAndABossKeyVault(helper);
    }

    @GameTest
    public void guardedDoorOpensOnlyWithItsKey(GameTestHelper helper) {
        DungeonGameTestSuite.guardedDoorOpensOnlyWithItsKey(helper);
    }

    @GameTest
    public void doubleChestUnlocksBothHalvesWithOneKey(GameTestHelper helper) {
        DungeonGameTestSuite.doubleChestUnlocksBothHalvesWithOneKey(helper);
    }

    @GameTest
    public void lockRecordsSurviveSaveAndReload(GameTestHelper helper) {
        DungeonGameTestSuite.lockRecordsSurviveSaveAndReload(helper);
    }

    @GameTest
    public void commandsRejectInvalidArgumentsAndNonOperators(GameTestHelper helper) {
        DungeonGameTestSuite.commandsRejectInvalidArgumentsAndNonOperators(helper);
    }

    @GameTest(maxTicks = 400)
    public void generationCommandFinishesItsQueuedDungeon(GameTestHelper helper) {
        DungeonGameTestSuite.generationCommandFinishesItsQueuedDungeon(helper);
    }

    @GameTest
    public void lockedDoorsIgnoreRedstoneUntilUnlocked(GameTestHelper helper) {
        DungeonGameTestSuite.lockedDoorsIgnoreRedstoneUntilUnlocked(helper);
    }

    @GameTest
    public void placedBossRoomIsGuardedLockedAndStocked(GameTestHelper helper) {
        DungeonGameTestSuite.placedBossRoomIsGuardedLockedAndStocked(helper);
    }

    @GameTest(maxTicks = 400)
    public void lootSeedsAreIndependentOfPlacementParts(GameTestHelper helper) {
        LootSeedGameTests.lootSeedsAreIndependentOfPlacementParts(helper);
    }

    @GameTest
    public void tierBookLevelsHoldForTiersOneToFive(GameTestHelper helper) {
        TierPinGameTests.tierBookLevelsHoldForTiersOneToFive(helper);
    }

    @GameTest
    public void tierGearFloorHoldsForTiersOneToFive(GameTestHelper helper) {
        TierPinGameTests.tierGearFloorHoldsForTiersOneToFive(helper);
    }

    @GameTest
    public void tierNumbersHoldForTiersOneToFive(GameTestHelper helper) {
        TierPinGameTests.tierNumbersHoldForTiersOneToFive(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierSpawnerMobsKeepGrowingPastTierFive(GameTestHelper helper) {
        DeepTierGameTests.deepTierSpawnerMobsKeepGrowingPastTierFive(helper);
    }

    @GameTest
    public void deepTierNumbersKeepGrowingPastTierFive(GameTestHelper helper) {
        DeepTierGameTests.deepTierNumbersKeepGrowingPastTierFive(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierMobsMoveJumpStepAndAttackFaster(GameTestHelper helper) {
        DeepTierGameTests.deepTierMobsMoveJumpStepAndAttackFaster(helper);
    }

    @GameTest
    public void deepTierBossChestsRollStrongerRelicsAndLongerFeasts(GameTestHelper helper) {
        DeepTierGameTests.deepTierBossChestsRollStrongerRelicsAndLongerFeasts(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierStrengthStartsAtTierFive(GameTestHelper helper) {
        DeepTierGameTests.deepTierStrengthStartsAtTierFive(helper);
    }

    @GameTest
    public void deepTierRoomTargetPassesOneHundred(GameTestHelper helper) {
        DeepTierGameTests.deepTierRoomTargetPassesOneHundred(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierScalingHasNoCaps(GameTestHelper helper) {
        DeepTierGameTests.deepTierScalingHasNoCaps(helper);
    }

    @GameTest(maxTicks = 200)
    public void deepTierChampionAttackRateBecomesDamage(GameTestHelper helper) {
        ChampionGameTests.deepTierChampionAttackRateBecomesDamage(helper);
    }

    @GameTest
    public void mobCountsStopAtTheBudgetTier(GameTestHelper helper) {
        MobBudgetGameTests.mobCountsStopAtTheBudgetTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void mobStrengthKeepsGrowingPastTheBudgetTier(GameTestHelper helper) {
        MobBudgetGameTests.mobStrengthKeepsGrowingPastTheBudgetTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void tiersOneToFiveGainALittleStrength(GameTestHelper helper) {
        MobBudgetGameTests.tiersOneToFiveGainALittleStrength(helper);
    }

    @GameTest(maxTicks = 6000)
    public void forgetDropsATierOneSpawnerMobToo(GameTestHelper helper) {
        MobBudgetGameTests.forgetDropsATierOneSpawnerMobToo(helper);
    }

    @GameTest(maxTicks = 460)
    public void corneredGuardianCanStillHitBack(GameTestHelper helper) {
        DungeonGameTestSuite.corneredGuardianCanStillHitBack(helper);
    }

    @GameTest(maxTicks = 300)
    public void bossShockwaveAnswersHitsFromOutOfReach(GameTestHelper helper) {
        DungeonGameTestSuite.bossShockwaveAnswersHitsFromOutOfReach(helper);
    }

    @GameTest(maxTicks = 120)
    public void enragedGuardianGainsSpeedAndDamage(GameTestHelper helper) {
        DungeonGameTestSuite.enragedGuardianGainsSpeedAndDamage(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnersRollElitesFromTheThirdTier(GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnersRollElitesFromTheThirdTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerRoomSpawnsTheTallestMobEveryTime(GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerRoomSpawnsTheTallestMobEveryTime(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerMobsGainFamilyTraitsByTier(GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerMobsGainFamilyTraitsByTier(helper);
    }

    @GameTest
    public void dungeonSpawnersScaleTheirPoolWithTheTier(GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnersScaleTheirPoolWithTheTier(helper);
    }

    @GameTest
    public void themesAddTheirNewMobTypesFromTheirTier(GameTestHelper helper) {
        DungeonGameTestSuite.themesAddTheirNewMobTypesFromTheirTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void newMobTypesSpawnFromTheirThemesSpawner(GameTestHelper helper) {
        DungeonGameTestSuite.newMobTypesSpawnFromTheirThemesSpawner(helper);
    }

    @GameTest
    public void mountedAndArmedMobTypesJoinTheirPoolFromTheirTier(GameTestHelper helper) {
        DungeonGameTestSuite.mountedAndArmedMobTypesJoinTheirPoolFromTheirTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void mountedAndArmedMobTypesSpawnWithTheirRiderAndGear(GameTestHelper helper) {
        DungeonGameTestSuite.mountedAndArmedMobTypesSpawnWithTheirRiderAndGear(helper);
    }

    @GameTest
    public void everyThemeSpawnsAWidePoolOfMobs(GameTestHelper helper) {
        DungeonGameTestSuite.everyThemeSpawnsAWidePoolOfMobs(helper);
    }

    @GameTest
    public void guardiansIgnoreTheirKindsKnockback(GameTestHelper helper) {
        DungeonGameTestSuite.guardiansIgnoreTheirKindsKnockback(helper);
    }

    @GameTest
    public void bossBarNamesTheBossOnlyInsideItsRoom(GameTestHelper helper) {
        DungeonGameTestSuite.bossBarNamesTheBossOnlyInsideItsRoom(helper);
    }

    @GameTest
    public void trialSpawnersEjectTieredDungeonLoot(GameTestHelper helper) {
        DungeonGameTestSuite.trialSpawnersEjectTieredDungeonLoot(helper);
    }

    @GameTest
    public void surfaceEntrancesLeadDownIntoAFullDungeon(GameTestHelper helper) {
        DungeonGameTestSuite.surfaceEntrancesLeadDownIntoAFullDungeon(helper);
    }

    @GameTest
    public void dungeonEnchantmentsAreRewardOnlyAndTakeEffect(GameTestHelper helper) {
        DungeonGameTestSuite.dungeonEnchantmentsAreRewardOnlyAndTakeEffect(helper);
    }

    @GameTest
    public void bossRewardsAreExclusiveAndRelicsKeepBaseStats(GameTestHelper helper) {
        DungeonGameTestSuite.bossRewardsAreExclusiveAndRelicsKeepBaseStats(helper);
    }

    @GameTest
    public void feastLoreStatesItsTierAndBuffDurations(GameTestHelper helper) {
        DungeonGameTestSuite.feastLoreStatesItsTierAndBuffDurations(helper);
    }

    @GameTest
    public void overMaxBooksApplyThroughAnvils(GameTestHelper helper) {
        DungeonGameTestSuite.overMaxBooksApplyThroughAnvils(helper);
    }

    @GameTest
    public void enchantmentBlastsSpareAllies(GameTestHelper helper) {
        DungeonGameTestSuite.enchantmentBlastsSpareAllies(helper);
    }

    @GameTest
    public void cataclysmBreaksNoBlocksWhereMobsMayNotGrief(GameTestHelper helper) {
        DungeonGameTestSuite.cataclysmBreaksNoBlocksWhereMobsMayNotGrief(helper);
    }

    @GameTest
    public void killEnchantmentsRewardTheKillerAndBurstOnEnemies(GameTestHelper helper) {
        DungeonGameTestSuite.killEnchantmentsRewardTheKillerAndBurstOnEnemies(helper);
    }

    @GameTest
    public void soulboundItemsSurviveDeath(GameTestHelper helper) {
        DungeonGameTestSuite.soulboundItemsSurviveDeath(helper);
    }

    @GameTest
    public void grindstonesSalvageBooksAndEssenceThatAnvilsReapply(GameTestHelper helper) {
        DungeonGameTestSuite.grindstonesSalvageBooksAndEssenceThatAnvilsReapply(helper);
    }

    @GameTest(maxTicks = 100)
    public void puzzleRoomsPlaceWholeAndHoldTheirChests(GameTestHelper helper) {
        DungeonGameTestSuite.puzzleRoomsPlaceWholeAndHoldTheirChests(helper);
    }

    @GameTest(maxTicks = 100)
    public void framePuzzleOpensWhenEveryArrowPointsUp(GameTestHelper helper) {
        DungeonGameTestSuite.framePuzzleOpensWhenEveryArrowPointsUp(helper);
    }

    @GameTest(maxTicks = 100)
    public void bookshelfPuzzleOpensWhenEveryShelfEndsOnItsLastSlot(GameTestHelper helper) {
        DungeonGameTestSuite.bookshelfPuzzleOpensWhenEveryShelfEndsOnItsLastSlot(helper);
    }

    @GameTest(maxTicks = 150)
    public void targetPuzzleOpensWhenEveryBulbIsLit(GameTestHelper helper) {
        DungeonGameTestSuite.targetPuzzleOpensWhenEveryBulbIsLit(helper);
    }

    @GameTest(maxTicks = 100)
    public void chordPuzzleOpensOnlyForItsChord(GameTestHelper helper) {
        DungeonGameTestSuite.chordPuzzleOpensOnlyForItsChord(helper);
    }

    @GameTest(maxTicks = 400)
    public void sluicePuzzleOpensWhenTheStreamReachesTheTorch(GameTestHelper helper) {
        DungeonGameTestSuite.sluicePuzzleOpensWhenTheStreamReachesTheTorch(helper);
    }

    @GameTest(maxTicks = 100)
    public void crafterPuzzleOpensWhenTheDiscPlays(GameTestHelper helper) {
        DungeonGameTestSuite.crafterPuzzleOpensWhenTheDiscPlays(helper);
    }

    @GameTest(maxTicks = 200)
    public void everyPuzzleChestOpensLikeAVanillaChest(GameTestHelper helper) {
        DungeonGameTestSuite.everyPuzzleChestOpensLikeAVanillaChest(helper);
    }

    @GameTest(maxTicks = 200)
    public void everyPuzzleRoomHidesItsMachinery(GameTestHelper helper) {
        DungeonGameTestSuite.everyPuzzleRoomHidesItsMachinery(helper);
    }

    @GameTest(maxTicks = 400)
    public void puzzleSolvePlaysItsFanfareWhenTheAnswerIsSubmitted(GameTestHelper helper) {
        DungeonGameTestSuite.puzzleSolvePlaysItsFanfareWhenTheAnswerIsSubmitted(helper);
    }

    @GameTest(maxTicks = 100)
    public void lockRefusalsKnockOncePerHalfSecond(GameTestHelper helper) {
        DungeonGameTestSuite.lockRefusalsKnockOncePerHalfSecond(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerMobsCarryVanillaGear(GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerMobsCarryVanillaGear(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerGearScalesWithTier(GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerGearScalesWithTier(helper);
    }

    @GameTest(maxTicks = 100)
    public void aRefusedClickSaysItsMessageOnce(GameTestHelper helper) {
        DungeonGameTestSuite.aRefusedClickSaysItsMessageOnce(helper);
    }

    @GameTest(maxTicks = 200)
    public void lava_trap_takes_the_theme_and_keeps_its_lava(GameTestHelper helper) {
        LavaTrapGameTests.lavaTrapTakesTheThemeAndKeepsItsLava(helper);
    }

    @GameTest(maxTicks = 100)
    public void lava_trap_is_in_no_trap_pool(GameTestHelper helper) {
        LavaTrapGameTests.lavaTrapIsInNoTrapPool(helper);
    }

    @GameTest(maxTicks = 100)
    public void championsGlintAndShowTheirName(GameTestHelper helper) {
        ChampionGameTests.championsGlintAndShowTheirName(helper);
    }

    @GameTest(maxTicks = 100)
    public void championsGlowInTheirMobsColour(GameTestHelper helper) {
        ChampionGameTests.championsGlowInTheirMobsColour(helper);
    }

    @GameTest(maxTicks = 200)
    public void leapingChampionCrouchesThenPounces(GameTestHelper helper) {
        ChampionGameTests.leapingChampionCrouchesThenPounces(helper);
    }

    @GameTest(maxTicks = 200)
    public void crushingChampionHopsThenSlams(GameTestHelper helper) {
        ChampionGameTests.crushingChampionHopsThenSlams(helper);
    }

    @GameTest(maxTicks = 200)
    public void graspingChampionGlowsThenPulls(GameTestHelper helper) {
        ChampionGameTests.graspingChampionGlowsThenPulls(helper);
    }

    @GameTest(maxTicks = 200)
    public void championsAttackOnTheirOwnTicks(GameTestHelper helper) {
        ChampionGameTests.championsAttackOnTheirOwnTicks(helper);
    }

    @GameTest(maxTicks = 100)
    public void evokerVexesCarryTheFloorsMark(GameTestHelper helper) {
        ChampionGameTests.evokerVexesCarryTheFloorsMark(helper);
    }

    @GameTest(maxTicks = 400)
    public void dead_ends_every_passage_leads_to_a_destination(GameTestHelper helper) {
        DeadEndGameTests.everyPassageLeadsToADestination(helper);
    }

    @GameTest(maxTicks = 200)
    public void dead_ends_lock_plan_points_at_kept_pieces(GameTestHelper helper) {
        DeadEndGameTests.lockPlanPointsAtKeptPieces(helper);
    }

    @GameTest(maxTicks = 400)
    public void dead_ends_placed_floors_have_no_blind_doorway_or_stub(GameTestHelper helper) {
        DeadEndGameTests.placedFloorsHaveNoBlindDoorwayOrStub(helper);
    }

    @GameTest(maxTicks = 2400)
    public void dead_ends_staged_builds_have_no_blind_doorway_or_stub(GameTestHelper helper) {
        DeadEndGameTests.stagedBuildsHaveNoBlindDoorwayOrStub(helper);
    }

    @GameTest(maxTicks = 400)
    public void floor_liquids_only_where_templates_put_them(GameTestHelper helper) {
        FloorLiquidGameTests.liquidsOnlyWhereTemplatesPutThem(helper);
    }

    @GameTest(maxTicks = 100)
    public void floor_liquids_passages_keep_out_the_water_around_them(GameTestHelper helper) {
        FloorLiquidGameTests.passagesKeepOutTheWaterAroundThem(helper);
    }

    @GameTest(maxTicks = 100)
    public void floor_liquids_rooms_keep_out_the_water_around_them(GameTestHelper helper) {
        FloorLiquidGameTests.roomsKeepOutTheWaterAroundThem(helper);
    }

    @GameTest(maxTicks = 200)
    public void theme_stairs_every_staircase_keeps_its_steps(GameTestHelper helper) {
        ThemeStairsGameTests.everyStaircaseKeepsItsSteps(helper);
    }

    @GameTest(maxTicks = 400)
    public void theme_stairs_levels_change_only_on_staircases(GameTestHelper helper) {
        ThemeStairsGameTests.levelsChangeOnlyOnStaircases(helper);
    }

    @GameTest(maxTicks = 100)
    public void theme_stairs_every_staircase_opens_out_of_both_ends(GameTestHelper helper) {
        ThemeStairsGameTests.everyStaircaseOpensOutOfBothEnds(helper);
    }

    @GameTest(maxTicks = 100)
    public void entrance_falling_blocks_rest_on_the_entrance(GameTestHelper helper) {
        EntranceGameTests.fallingBlocksRestOnTheEntrance(helper);
    }

    @GameTest(maxTicks = 200)
    public void drowned_depths_is_hidden_but_plans_every_tier(GameTestHelper helper) {
        DrownedDepthsGameTests.hiddenButPlansEveryTier(helper);
    }

    @GameTest(maxTicks = 400)
    public void drowned_depths_floor_is_reachable_and_breathable(GameTestHelper helper) {
        DrownedDepthsGameTests.floorIsReachableAndBreathable(helper);
    }

    @GameTest(maxTicks = 100)
    public void drowned_depths_drowned_carry_tridents_from_tier_3(GameTestHelper helper) {
        DrownedDepthsGameTests.drownedCarryTridentsFromTier3(helper);
    }

    @GameTest(maxTicks = 400)
    public void drowned_depths_forge_floor_does_not_drag_a_swimmer_down(GameTestHelper helper) {
        DrownedDepthsGameTests.forgeFloorDoesNotDragASwimmerDown(helper);
    }

    @GameTest(maxTicks = 100)
    public void drowned_depths_sluice_room_keeps_its_own_water(GameTestHelper helper) {
        DrownedDepthsGameTests.sluiceRoomKeepsItsOwnWater(helper);
    }
}
