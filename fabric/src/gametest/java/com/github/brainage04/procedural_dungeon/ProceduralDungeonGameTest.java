package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class ProceduralDungeonGameTest {
    @GameTest
    public void puzzleRoomsStartSettled(final GameTestHelper helper) {
        DungeonGameTestSuite.puzzleRoomsStartSettled(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleLadderCluesPinTheirAnswer(final GameTestHelper helper) {
        PuzzleLadderGameTests.cluesPinTheirAnswer(helper);
    }

    @GameTest
    public void puzzleSignsFitTheClient(final GameTestHelper helper) {
        PuzzleLadderGameTests.signsFitTheClient(helper);
    }

    @GameTest
    public void puzzleLeverSignsReadLeftToRight(final GameTestHelper helper) {
        PuzzleLadderGameTests.leverSignsReadLeftToRight(helper);
    }

    @GameTest
    public void puzzleCrafterRoomLeversStayOffTheCrafter(final GameTestHelper helper) {
        PuzzleLadderGameTests.crafterRoomLeversStayOffTheCrafter(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWallsHoldNoLava(final GameTestHelper helper) {
        PuzzleLadderGameTests.wallsHoldNoLava(helper);
    }

    @GameTest(maxTicks = 2600)
    public void puzzleRoomsWaitForEntityTicking(final GameTestHelper helper) {
        PuzzleLadderGameTests.roomsWaitForEntityTicking(helper);
    }

    @GameTest(maxTicks = 400)
    public void puzzleAnswerDrawRefusesAnImpossibleRequest(final GameTestHelper helper) {
        PuzzleLadderGameTests.answerDrawRefusesAnImpossibleRequest(helper);
    }

    @GameTest
    public void puzzleLadderAnswersAndCluesVary(final GameTestHelper helper) {
        PuzzleLadderGameTests.answersAndCluesVary(helper);
    }

    @GameTest(maxTicks = 30000)
    public void puzzleEveryRoomOpensForItsOwnAnswer(final GameTestHelper helper) {
        PuzzleLadderGameTests.everyRoomOpensForItsOwnAnswer(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleTargetsRoomDoesNotBurn(final GameTestHelper helper) {
        PuzzleLadderGameTests.targetsRoomDoesNotBurn(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleLadderSolvesAtEveryTier(final GameTestHelper helper) {
        PuzzleLadderGameTests.solvesAtEveryTier(helper);
    }

    @GameTest(maxTicks = 1200)
    public void bookshelfPuzzleIsSolvableWithEmptyHands(final GameTestHelper helper) {
        PuzzleLadderGameTests.bookshelfSolvableEmptyHanded(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWaveGrowsWithTheTier(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.waveGrowsWithTheTier(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWrongAnswerCorrectAnswerIsNotPunished(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.correctAnswerIsNotPunished(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleWrongAnswerRightAnswerOpensOnlyOnSubmit(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.rightAnswerOpensOnlyOnSubmit(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWrongAnswerRoomWithoutAButtonOpensOnItsMechanism(
            final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.roomWithoutAButtonOpensOnItsMechanism(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerRepeatPressKeepsTheJudgingTime(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.repeatPressKeepsTheJudgingTime(helper);
    }

    @GameTest(maxTicks = 300)
    public void puzzleWrongAnswerLiveCountReachesSixteenBlocks(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.liveCountReachesSixteenBlocks(helper);
    }

    @GameTest(maxTicks = 100)
    public void puzzleWrongAnswerNoRuleTurnsABlockIntoAFluid(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.noRuleTurnsABlockIntoAFluid(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleWrongAnswerLiveWaveIsCapped(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.liveWaveIsCapped(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleWrongAnswerCoolsDownPerRoom(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.coolsDownPerRoom(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerCooldownIsSaved(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.cooldownIsSaved(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWaveDropsNothing(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.waveDropsNothing(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerButtonLeavesASolvedRoom(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonLeavesASolvedRoom(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerButtonIgnoresArrows(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonIgnoresArrows(helper);
    }

    @GameTest
    public void puzzleWrongAnswerButtonNeverRots(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonNeverRots(helper);
    }

    @GameTest
    public void puzzleWrongAnswerTemplatesCarryOneButton(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.templatesCarryOneButton(helper);
    }

    @GameTest
    public void puzzleWrongAnswerEveryThemeHasWaveMobs(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.everyThemeHasWaveMobs(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerTollsTheRoomAwake(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wrongAnswerTollsTheRoomAwake(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWakeHardensWithTheTier(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wakeHardensWithTheTier(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleChestRefusesRightAndWrongAlikeBeforeSubmit(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.chestRefusesRightAndWrongAlikeBeforeSubmit(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWeakensAndSlowsTheRoom(final GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wrongAnswerWeakensAndSlowsTheRoom(helper);
    }

    @GameTest
    public void variantCatalogIsStableAndComplete(final GameTestHelper helper) {
        DungeonGameTestSuite.variantCatalogIsStableAndComplete(helper);
    }

    @GameTest
    public void seededLootSelectionIsRepeatableAndTierBounded(final GameTestHelper helper) {
        DungeonGameTestSuite.seededLootSelectionIsRepeatableAndTierBounded(helper);
    }

    @GameTest
    public void everyLayoutHasABossRoomAndABossKeyVault(final GameTestHelper helper) {
        DungeonGameTestSuite.everyLayoutHasABossRoomAndABossKeyVault(helper);
    }

    @GameTest
    public void guardedDoorOpensOnlyWithItsKey(final GameTestHelper helper) {
        DungeonGameTestSuite.guardedDoorOpensOnlyWithItsKey(helper);
    }

    @GameTest
    public void doubleChestUnlocksBothHalvesWithOneKey(final GameTestHelper helper) {
        DungeonGameTestSuite.doubleChestUnlocksBothHalvesWithOneKey(helper);
    }

    @GameTest
    public void lockRecordsSurviveSaveAndReload(final GameTestHelper helper) {
        DungeonGameTestSuite.lockRecordsSurviveSaveAndReload(helper);
    }

    @GameTest
    public void commandsRejectInvalidArgumentsAndNonOperators(final GameTestHelper helper) {
        DungeonGameTestSuite.commandsRejectInvalidArgumentsAndNonOperators(helper);
    }

    @GameTest(maxTicks = 400)
    public void generationCommandFinishesItsQueuedDungeon(final GameTestHelper helper) {
        DungeonGameTestSuite.generationCommandFinishesItsQueuedDungeon(helper);
    }

    @GameTest
    public void lockedDoorsIgnoreRedstoneUntilUnlocked(final GameTestHelper helper) {
        DungeonGameTestSuite.lockedDoorsIgnoreRedstoneUntilUnlocked(helper);
    }

    @GameTest
    public void placedBossRoomIsGuardedLockedAndStocked(final GameTestHelper helper) {
        DungeonGameTestSuite.placedBossRoomIsGuardedLockedAndStocked(helper);
    }

    @GameTest(maxTicks = 400)
    public void lootSeedsAreIndependentOfPlacementParts(final GameTestHelper helper) {
        LootSeedGameTests.lootSeedsAreIndependentOfPlacementParts(helper);
    }

    @GameTest
    public void tierBookLevelsHoldForTiersOneToFive(final GameTestHelper helper) {
        TierPinGameTests.tierBookLevelsHoldForTiersOneToFive(helper);
    }

    @GameTest
    public void tierGearFloorHoldsForTiersOneToFive(final GameTestHelper helper) {
        TierPinGameTests.tierGearFloorHoldsForTiersOneToFive(helper);
    }

    @GameTest
    public void tierNumbersHoldForTiersOneToFive(final GameTestHelper helper) {
        TierPinGameTests.tierNumbersHoldForTiersOneToFive(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierSpawnerMobsKeepGrowingPastTierFive(final GameTestHelper helper) {
        DeepTierGameTests.deepTierSpawnerMobsKeepGrowingPastTierFive(helper);
    }

    @GameTest
    public void deepTierNumbersKeepGrowingPastTierFive(final GameTestHelper helper) {
        DeepTierGameTests.deepTierNumbersKeepGrowingPastTierFive(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierMobsMoveJumpStepAndAttackFaster(final GameTestHelper helper) {
        DeepTierGameTests.deepTierMobsMoveJumpStepAndAttackFaster(helper);
    }

    @GameTest
    public void deepTierBossChestsRollStrongerRelicsAndLongerFeasts(final GameTestHelper helper) {
        DeepTierGameTests.deepTierBossChestsRollStrongerRelicsAndLongerFeasts(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierStrengthStartsAtTierFive(final GameTestHelper helper) {
        DeepTierGameTests.deepTierStrengthStartsAtTierFive(helper);
    }

    @GameTest
    public void deepTierRoomTargetPassesOneHundred(final GameTestHelper helper) {
        DeepTierGameTests.deepTierRoomTargetPassesOneHundred(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierScalingHasNoCaps(final GameTestHelper helper) {
        DeepTierGameTests.deepTierScalingHasNoCaps(helper);
    }

    @GameTest(maxTicks = 200)
    public void deepTierChampionAttackRateBecomesDamage(final GameTestHelper helper) {
        ChampionGameTests.deepTierChampionAttackRateBecomesDamage(helper);
    }

    @GameTest
    public void mobCountsStopAtTheBudgetTier(final GameTestHelper helper) {
        MobBudgetGameTests.mobCountsStopAtTheBudgetTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void mobStrengthKeepsGrowingPastTheBudgetTier(final GameTestHelper helper) {
        MobBudgetGameTests.mobStrengthKeepsGrowingPastTheBudgetTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void tiersOneToFiveGainALittleStrength(final GameTestHelper helper) {
        MobBudgetGameTests.tiersOneToFiveGainALittleStrength(helper);
    }

    @GameTest(maxTicks = 6000)
    public void forgetDropsATierOneSpawnerMobToo(final GameTestHelper helper) {
        MobBudgetGameTests.forgetDropsATierOneSpawnerMobToo(helper);
    }

    @GameTest(maxTicks = 460)
    public void corneredGuardianCanStillHitBack(final GameTestHelper helper) {
        DungeonGameTestSuite.corneredGuardianCanStillHitBack(helper);
    }

    @GameTest(maxTicks = 300)
    public void bossShockwaveAnswersHitsFromOutOfReach(final GameTestHelper helper) {
        DungeonGameTestSuite.bossShockwaveAnswersHitsFromOutOfReach(helper);
    }

    @GameTest(maxTicks = 120)
    public void enragedGuardianGainsSpeedAndDamage(final GameTestHelper helper) {
        DungeonGameTestSuite.enragedGuardianGainsSpeedAndDamage(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnersRollElitesFromTheThirdTier(final GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnersRollElitesFromTheThirdTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerRoomSpawnsTheTallestMobEveryTime(final GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerRoomSpawnsTheTallestMobEveryTime(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerMobsGainFamilyTraitsByTier(final GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerMobsGainFamilyTraitsByTier(helper);
    }

    @GameTest
    public void dungeonSpawnersScaleTheirPoolWithTheTier(final GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnersScaleTheirPoolWithTheTier(helper);
    }

    @GameTest
    public void themesAddTheirNewMobTypesFromTheirTier(final GameTestHelper helper) {
        DungeonGameTestSuite.themesAddTheirNewMobTypesFromTheirTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void newMobTypesSpawnFromTheirThemesSpawner(final GameTestHelper helper) {
        DungeonGameTestSuite.newMobTypesSpawnFromTheirThemesSpawner(helper);
    }

    @GameTest
    public void mountedAndArmedMobTypesJoinTheirPoolFromTheirTier(final GameTestHelper helper) {
        DungeonGameTestSuite.mountedAndArmedMobTypesJoinTheirPoolFromTheirTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void mountedAndArmedMobTypesSpawnWithTheirRiderAndGear(final GameTestHelper helper) {
        DungeonGameTestSuite.mountedAndArmedMobTypesSpawnWithTheirRiderAndGear(helper);
    }

    @GameTest
    public void everyThemeSpawnsAWidePoolOfMobs(final GameTestHelper helper) {
        DungeonGameTestSuite.everyThemeSpawnsAWidePoolOfMobs(helper);
    }

    @GameTest
    public void guardiansIgnoreTheirKindsKnockback(final GameTestHelper helper) {
        DungeonGameTestSuite.guardiansIgnoreTheirKindsKnockback(helper);
    }

    @GameTest
    public void bossBarNamesTheBossOnlyInsideItsRoom(final GameTestHelper helper) {
        DungeonGameTestSuite.bossBarNamesTheBossOnlyInsideItsRoom(helper);
    }

    @GameTest
    public void trialSpawnersEjectTieredDungeonLoot(final GameTestHelper helper) {
        DungeonGameTestSuite.trialSpawnersEjectTieredDungeonLoot(helper);
    }

    @GameTest
    public void surfaceEntrancesLeadDownIntoAFullDungeon(final GameTestHelper helper) {
        DungeonGameTestSuite.surfaceEntrancesLeadDownIntoAFullDungeon(helper);
    }

    @GameTest
    public void dungeonEnchantmentsAreRewardOnlyAndTakeEffect(final GameTestHelper helper) {
        DungeonGameTestSuite.dungeonEnchantmentsAreRewardOnlyAndTakeEffect(helper);
    }

    @GameTest
    public void bossRewardsAreExclusiveAndRelicsKeepBaseStats(final GameTestHelper helper) {
        DungeonGameTestSuite.bossRewardsAreExclusiveAndRelicsKeepBaseStats(helper);
    }

    @GameTest
    public void feastLoreStatesItsTierAndBuffDurations(final GameTestHelper helper) {
        DungeonGameTestSuite.feastLoreStatesItsTierAndBuffDurations(helper);
    }

    @GameTest
    public void overMaxBooksApplyThroughAnvils(final GameTestHelper helper) {
        DungeonGameTestSuite.overMaxBooksApplyThroughAnvils(helper);
    }

    @GameTest
    public void enchantmentBlastsSpareAllies(final GameTestHelper helper) {
        DungeonGameTestSuite.enchantmentBlastsSpareAllies(helper);
    }

    @GameTest
    public void cataclysmBreaksNoBlocksWhereMobsMayNotGrief(final GameTestHelper helper) {
        DungeonGameTestSuite.cataclysmBreaksNoBlocksWhereMobsMayNotGrief(helper);
    }

    @GameTest
    public void killEnchantmentsRewardTheKillerAndBurstOnEnemies(final GameTestHelper helper) {
        DungeonGameTestSuite.killEnchantmentsRewardTheKillerAndBurstOnEnemies(helper);
    }

    @GameTest
    public void soulboundItemsSurviveDeath(final GameTestHelper helper) {
        DungeonGameTestSuite.soulboundItemsSurviveDeath(helper);
    }

    @GameTest
    public void grindstonesSalvageBooksAndEssenceThatAnvilsReapply(final GameTestHelper helper) {
        DungeonGameTestSuite.grindstonesSalvageBooksAndEssenceThatAnvilsReapply(helper);
    }

    @GameTest(maxTicks = 100)
    public void puzzleRoomsPlaceWholeAndHoldTheirChests(final GameTestHelper helper) {
        DungeonGameTestSuite.puzzleRoomsPlaceWholeAndHoldTheirChests(helper);
    }

    @GameTest(maxTicks = 100)
    public void framePuzzleOpensWhenEveryArrowPointsUp(final GameTestHelper helper) {
        DungeonGameTestSuite.framePuzzleOpensWhenEveryArrowPointsUp(helper);
    }

    @GameTest(maxTicks = 100)
    public void bookshelfPuzzleOpensWhenEveryShelfEndsOnItsLastSlot(final GameTestHelper helper) {
        DungeonGameTestSuite.bookshelfPuzzleOpensWhenEveryShelfEndsOnItsLastSlot(helper);
    }

    @GameTest(maxTicks = 150)
    public void targetPuzzleOpensWhenEveryBulbIsLit(final GameTestHelper helper) {
        DungeonGameTestSuite.targetPuzzleOpensWhenEveryBulbIsLit(helper);
    }

    @GameTest(maxTicks = 100)
    public void chordPuzzleOpensOnlyForItsChord(final GameTestHelper helper) {
        DungeonGameTestSuite.chordPuzzleOpensOnlyForItsChord(helper);
    }

    @GameTest(maxTicks = 400)
    public void sluicePuzzleOpensWhenTheStreamReachesTheTorch(final GameTestHelper helper) {
        DungeonGameTestSuite.sluicePuzzleOpensWhenTheStreamReachesTheTorch(helper);
    }

    @GameTest(maxTicks = 100)
    public void crafterPuzzleOpensWhenTheDiscPlays(final GameTestHelper helper) {
        DungeonGameTestSuite.crafterPuzzleOpensWhenTheDiscPlays(helper);
    }

    @GameTest(maxTicks = 200)
    public void everyPuzzleChestOpensLikeAVanillaChest(final GameTestHelper helper) {
        DungeonGameTestSuite.everyPuzzleChestOpensLikeAVanillaChest(helper);
    }

    @GameTest(maxTicks = 200)
    public void everyPuzzleRoomHidesItsMachinery(final GameTestHelper helper) {
        DungeonGameTestSuite.everyPuzzleRoomHidesItsMachinery(helper);
    }

    @GameTest(maxTicks = 400)
    public void puzzleSolvePlaysItsFanfareWhenTheAnswerIsSubmitted(final GameTestHelper helper) {
        DungeonGameTestSuite.puzzleSolvePlaysItsFanfareWhenTheAnswerIsSubmitted(helper);
    }

    @GameTest(maxTicks = 100)
    public void lockRefusalsKnockOncePerHalfSecond(final GameTestHelper helper) {
        DungeonGameTestSuite.lockRefusalsKnockOncePerHalfSecond(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerMobsCarryVanillaGear(final GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerMobsCarryVanillaGear(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerGearScalesWithTier(final GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerGearScalesWithTier(helper);
    }

    @GameTest(maxTicks = 100)
    public void aRefusedClickSaysItsMessageOnce(final GameTestHelper helper) {
        DungeonGameTestSuite.aRefusedClickSaysItsMessageOnce(helper);
    }

    @GameTest(maxTicks = 200)
    public void lava_trap_takes_the_theme_and_keeps_its_lava(final GameTestHelper helper) {
        LavaTrapGameTests.lavaTrapTakesTheThemeAndKeepsItsLava(helper);
    }

    @GameTest(maxTicks = 100)
    public void lava_trap_is_in_no_trap_pool(final GameTestHelper helper) {
        LavaTrapGameTests.lavaTrapIsInNoTrapPool(helper);
    }

    @GameTest(maxTicks = 100)
    public void championsGlintAndShowTheirName(final GameTestHelper helper) {
        ChampionGameTests.championsGlintAndShowTheirName(helper);
    }

    @GameTest(maxTicks = 100)
    public void championsGlowInTheirMobsColour(final GameTestHelper helper) {
        ChampionGameTests.championsGlowInTheirMobsColour(helper);
    }

    @GameTest(maxTicks = 200)
    public void leapingChampionCrouchesThenPounces(final GameTestHelper helper) {
        ChampionGameTests.leapingChampionCrouchesThenPounces(helper);
    }

    @GameTest(maxTicks = 200)
    public void crushingChampionHopsThenSlams(final GameTestHelper helper) {
        ChampionGameTests.crushingChampionHopsThenSlams(helper);
    }

    @GameTest(maxTicks = 200)
    public void graspingChampionGlowsThenPulls(final GameTestHelper helper) {
        ChampionGameTests.graspingChampionGlowsThenPulls(helper);
    }

    @GameTest(maxTicks = 200)
    public void championsAttackOnTheirOwnTicks(final GameTestHelper helper) {
        ChampionGameTests.championsAttackOnTheirOwnTicks(helper);
    }

    @GameTest(maxTicks = 100)
    public void evokerVexesCarryTheFloorsMark(final GameTestHelper helper) {
        ChampionGameTests.evokerVexesCarryTheFloorsMark(helper);
    }

    @GameTest(maxTicks = 400)
    public void dead_ends_every_passage_leads_to_a_destination(final GameTestHelper helper) {
        DeadEndGameTests.everyPassageLeadsToADestination(helper);
    }

    @GameTest(maxTicks = 200)
    public void dead_ends_lock_plan_points_at_kept_pieces(final GameTestHelper helper) {
        DeadEndGameTests.lockPlanPointsAtKeptPieces(helper);
    }

    @GameTest(maxTicks = 400)
    public void dead_ends_placed_floors_have_no_blind_doorway_or_stub(final GameTestHelper helper) {
        DeadEndGameTests.placedFloorsHaveNoBlindDoorwayOrStub(helper);
    }

    @GameTest(maxTicks = 2400)
    public void dead_ends_staged_builds_have_no_blind_doorway_or_stub(final GameTestHelper helper) {
        DeadEndGameTests.stagedBuildsHaveNoBlindDoorwayOrStub(helper);
    }

    @GameTest(maxTicks = 400)
    public void floor_liquids_only_where_templates_put_them(final GameTestHelper helper) {
        FloorLiquidGameTests.liquidsOnlyWhereTemplatesPutThem(helper);
    }

    @GameTest(maxTicks = 100)
    public void floor_liquids_passages_keep_out_the_water_around_them(final GameTestHelper helper) {
        FloorLiquidGameTests.passagesKeepOutTheWaterAroundThem(helper);
    }

    @GameTest(maxTicks = 100)
    public void floor_liquids_rooms_keep_out_the_water_around_them(final GameTestHelper helper) {
        FloorLiquidGameTests.roomsKeepOutTheWaterAroundThem(helper);
    }

    @GameTest(maxTicks = 200)
    public void theme_stairs_every_staircase_keeps_its_steps(final GameTestHelper helper) {
        ThemeStairsGameTests.everyStaircaseKeepsItsSteps(helper);
    }

    @GameTest(maxTicks = 400)
    public void theme_stairs_levels_change_only_on_staircases(final GameTestHelper helper) {
        ThemeStairsGameTests.levelsChangeOnlyOnStaircases(helper);
    }

    @GameTest(maxTicks = 100)
    public void theme_stairs_every_staircase_opens_out_of_both_ends(final GameTestHelper helper) {
        ThemeStairsGameTests.everyStaircaseOpensOutOfBothEnds(helper);
    }

    @GameTest(maxTicks = 100)
    public void entrance_falling_blocks_rest_on_the_entrance(final GameTestHelper helper) {
        EntranceGameTests.fallingBlocksRestOnTheEntrance(helper);
    }

    @GameTest(maxTicks = 200)
    public void drowned_depths_is_hidden_but_plans_every_tier(final GameTestHelper helper) {
        DrownedDepthsGameTests.hiddenButPlansEveryTier(helper);
    }

    @GameTest(maxTicks = 400)
    public void drowned_depths_floor_is_reachable_and_breathable(final GameTestHelper helper) {
        DrownedDepthsGameTests.floorIsReachableAndBreathable(helper);
    }

    @GameTest(maxTicks = 100)
    public void drowned_depths_drowned_carry_tridents_from_tier_3(final GameTestHelper helper) {
        DrownedDepthsGameTests.drownedCarryTridentsFromTier3(helper);
    }

    @GameTest(maxTicks = 400)
    public void drowned_depths_forge_floor_does_not_drag_a_swimmer_down(
            final GameTestHelper helper) {
        DrownedDepthsGameTests.forgeFloorDoesNotDragASwimmerDown(helper);
    }

    @GameTest(maxTicks = 100)
    public void drowned_depths_sluice_room_keeps_its_own_water(final GameTestHelper helper) {
        DrownedDepthsGameTests.sluiceRoomKeepsItsOwnWater(helper);
    }
}
