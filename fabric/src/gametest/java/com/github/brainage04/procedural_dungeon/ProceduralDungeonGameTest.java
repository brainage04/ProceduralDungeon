package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import org.jetbrains.annotations.NotNull;

public final class ProceduralDungeonGameTest {
    @GameTest
    public void commandArgumentsValidateUuidsBoundsAndUnknownThemes(
            final @NotNull GameTestHelper helper) {
        CommandValidationGameTests.commandArgumentsValidateUuidsBoundsAndUnknownThemes(helper);
    }

    @GameTest
    public void eliteOnlyTagsStillScaleDeepDamageTaken(final @NotNull GameTestHelper helper) {
        CommandValidationGameTests.eliteOnlyTagsStillScaleDeepDamageTaken(helper);
    }

    @GameTest
    public void numericBoundariesKeepTierHelpersInRange(final @NotNull GameTestHelper helper) {
        CommandValidationGameTests.numericBoundariesKeepTierHelpersInRange(helper);
    }

    @GameTest
    public void puzzleRoomsStartSettled(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.puzzleRoomsStartSettled(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleLadderCluesPinTheirAnswer(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.cluesPinTheirAnswer(helper);
    }

    @GameTest
    public void puzzleSignsFitTheClient(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.signsFitTheClient(helper);
    }

    @GameTest
    public void puzzleLeverSignsReadLeftToRight(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.leverSignsReadLeftToRight(helper);
    }

    @GameTest
    public void puzzleCrafterRoomLeversStayOffTheCrafter(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.crafterRoomLeversStayOffTheCrafter(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWallsHoldNoLava(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.wallsHoldNoLava(helper);
    }

    @GameTest(maxTicks = 2600)
    public void puzzleRoomsWaitForEntityTicking(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.roomsWaitForEntityTicking(helper);
    }

    @GameTest(maxTicks = 400)
    public void puzzleAnswerDrawRefusesAnImpossibleRequest(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.answerDrawRefusesAnImpossibleRequest(helper);
    }

    @GameTest
    public void puzzleLadderAnswersAndCluesVary(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.answersAndCluesVary(helper);
    }

    @GameTest(maxTicks = 30000)
    public void puzzleEveryRoomOpensForItsOwnAnswer(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.everyRoomOpensForItsOwnAnswer(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleTargetsRoomDoesNotBurn(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.targetsRoomDoesNotBurn(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleLadderSolvesAtEveryTier(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.solvesAtEveryTier(helper);
    }

    @GameTest(maxTicks = 1200)
    public void bookshelfPuzzleIsSolvableWithEmptyHands(final @NotNull GameTestHelper helper) {
        PuzzleLadderGameTests.bookshelfSolvableEmptyHanded(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWaveGrowsWithTheTier(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.waveGrowsWithTheTier(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWrongAnswerCorrectAnswerIsNotPunished(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.correctAnswerIsNotPunished(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleWrongAnswerRightAnswerOpensOnlyOnSubmit(
            final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.rightAnswerOpensOnlyOnSubmit(helper);
    }

    @GameTest(maxTicks = 800)
    public void puzzleWrongAnswerRoomWithoutAButtonOpensOnItsMechanism(
            final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.roomWithoutAButtonOpensOnItsMechanism(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerRepeatPressKeepsTheJudgingTime(
            final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.repeatPressKeepsTheJudgingTime(helper);
    }

    @GameTest(maxTicks = 300)
    public void puzzleWrongAnswerLiveCountReachesSixteenBlocks(
            final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.liveCountReachesSixteenBlocks(helper);
    }

    @GameTest(maxTicks = 100)
    public void puzzleWrongAnswerNoRuleTurnsABlockIntoAFluid(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.noRuleTurnsABlockIntoAFluid(helper);
    }

    @GameTest(maxTicks = 1200)
    public void puzzleWrongAnswerLiveWaveIsCapped(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.liveWaveIsCapped(helper);
    }

    @GameTest(maxTicks = 2400)
    public void puzzleWrongAnswerCoolsDownPerRoom(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.coolsDownPerRoom(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerCooldownIsSaved(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.cooldownIsSaved(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWaveDropsNothing(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.waveDropsNothing(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerButtonLeavesASolvedRoom(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonLeavesASolvedRoom(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerButtonIgnoresArrows(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonIgnoresArrows(helper);
    }

    @GameTest
    public void puzzleWrongAnswerButtonNeverRots(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.buttonNeverRots(helper);
    }

    @GameTest
    public void puzzleWrongAnswerTemplatesCarryOneButton(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.templatesCarryOneButton(helper);
    }

    @GameTest
    public void puzzleWrongAnswerEveryThemeHasWaveMobs(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.everyThemeHasWaveMobs(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerTollsTheRoomAwake(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wrongAnswerTollsTheRoomAwake(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWakeHardensWithTheTier(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wakeHardensWithTheTier(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleChestRefusesRightAndWrongAlikeBeforeSubmit(
            final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.chestRefusesRightAndWrongAlikeBeforeSubmit(helper);
    }

    @GameTest(maxTicks = 600)
    public void puzzleWrongAnswerWeakensAndSlowsTheRoom(final @NotNull GameTestHelper helper) {
        PuzzleWrongAnswerGameTests.wrongAnswerWeakensAndSlowsTheRoom(helper);
    }

    @GameTest
    public void variantCatalogIsStableAndComplete(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.variantCatalogIsStableAndComplete(helper);
    }

    @GameTest
    public void seededLootSelectionIsRepeatableAndTierBounded(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.seededLootSelectionIsRepeatableAndTierBounded(helper);
    }

    @GameTest
    public void everyLayoutHasABossRoomAndABossKeyVault(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.everyLayoutHasABossRoomAndABossKeyVault(helper);
    }

    @GameTest
    public void guardedDoorOpensOnlyWithItsKey(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.guardedDoorOpensOnlyWithItsKey(helper);
    }

    @GameTest
    public void doubleChestUnlocksBothHalvesWithOneKey(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.doubleChestUnlocksBothHalvesWithOneKey(helper);
    }

    @GameTest
    public void lockRecordsSurviveSaveAndReload(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.lockRecordsSurviveSaveAndReload(helper);
    }

    @GameTest
    public void commandsRejectInvalidArgumentsAndNonOperators(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.commandsRejectInvalidArgumentsAndNonOperators(helper);
    }

    @GameTest(maxTicks = 400)
    public void generationCommandFinishesItsQueuedDungeon(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.generationCommandFinishesItsQueuedDungeon(helper);
    }

    @GameTest
    public void lockedDoorsIgnoreRedstoneUntilUnlocked(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.lockedDoorsIgnoreRedstoneUntilUnlocked(helper);
    }

    @GameTest
    public void placedBossRoomIsGuardedLockedAndStocked(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.placedBossRoomIsGuardedLockedAndStocked(helper);
    }

    @GameTest(maxTicks = 400)
    public void lootSeedsAreIndependentOfPlacementParts(final @NotNull GameTestHelper helper) {
        LootSeedGameTests.lootSeedsAreIndependentOfPlacementParts(helper);
    }

    @GameTest
    public void tierBookLevelsHoldForTiersOneToFive(final @NotNull GameTestHelper helper) {
        TierPinGameTests.tierBookLevelsHoldForTiersOneToFive(helper);
    }

    @GameTest
    public void tierGearFloorHoldsForTiersOneToFive(final @NotNull GameTestHelper helper) {
        TierPinGameTests.tierGearFloorHoldsForTiersOneToFive(helper);
    }

    @GameTest
    public void tierNumbersHoldForTiersOneToFive(final @NotNull GameTestHelper helper) {
        TierPinGameTests.tierNumbersHoldForTiersOneToFive(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierSpawnerMobsKeepGrowingPastTierFive(final @NotNull GameTestHelper helper) {
        DeepTierGameTests.deepTierSpawnerMobsKeepGrowingPastTierFive(helper);
    }

    @GameTest
    public void deepTierNumbersKeepGrowingPastTierFive(final @NotNull GameTestHelper helper) {
        DeepTierGameTests.deepTierNumbersKeepGrowingPastTierFive(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierMobsMoveJumpStepAndAttackFaster(final @NotNull GameTestHelper helper) {
        DeepTierGameTests.deepTierMobsMoveJumpStepAndAttackFaster(helper);
    }

    @GameTest
    public void deepTierBossChestsRollStrongerRelicsAndLongerFeasts(
            final @NotNull GameTestHelper helper) {
        DeepTierGameTests.deepTierBossChestsRollStrongerRelicsAndLongerFeasts(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierStrengthStartsAtTierFive(final @NotNull GameTestHelper helper) {
        DeepTierGameTests.deepTierStrengthStartsAtTierFive(helper);
    }

    @GameTest
    public void deepTierRoomTargetPassesOneHundred(final @NotNull GameTestHelper helper) {
        DeepTierGameTests.deepTierRoomTargetPassesOneHundred(helper);
    }

    @GameTest(maxTicks = 6000)
    public void deepTierScalingHasNoCaps(final @NotNull GameTestHelper helper) {
        DeepTierGameTests.deepTierScalingHasNoCaps(helper);
    }

    @GameTest(maxTicks = 200)
    public void deepTierChampionAttackRateBecomesDamage(final @NotNull GameTestHelper helper) {
        ChampionGameTests.deepTierChampionAttackRateBecomesDamage(helper);
    }

    @GameTest
    public void mobCountsStopAtTheBudgetTier(final @NotNull GameTestHelper helper) {
        MobBudgetGameTests.mobCountsStopAtTheBudgetTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void mobStrengthKeepsGrowingPastTheBudgetTier(final @NotNull GameTestHelper helper) {
        MobBudgetGameTests.mobStrengthKeepsGrowingPastTheBudgetTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void tiersOneToFiveGainALittleStrength(final @NotNull GameTestHelper helper) {
        MobBudgetGameTests.tiersOneToFiveGainALittleStrength(helper);
    }

    @GameTest(maxTicks = 6000)
    public void forgetDropsATierOneSpawnerMobToo(final @NotNull GameTestHelper helper) {
        MobBudgetGameTests.forgetDropsATierOneSpawnerMobToo(helper);
    }

    @GameTest(maxTicks = 460)
    public void corneredGuardianCanStillHitBack(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.corneredGuardianCanStillHitBack(helper);
    }

    @GameTest(maxTicks = 300)
    public void bossShockwaveAnswersHitsFromOutOfReach(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.bossShockwaveAnswersHitsFromOutOfReach(helper);
    }

    @GameTest(maxTicks = 120)
    public void enragedGuardianGainsSpeedAndDamage(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.enragedGuardianGainsSpeedAndDamage(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnersRollElitesFromTheThirdTier(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnersRollElitesFromTheThirdTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerRoomSpawnsTheTallestMobEveryTime(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerRoomSpawnsTheTallestMobEveryTime(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerMobsGainFamilyTraitsByTier(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerMobsGainFamilyTraitsByTier(helper);
    }

    @GameTest
    public void dungeonSpawnersScaleTheirPoolWithTheTier(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnersScaleTheirPoolWithTheTier(helper);
    }

    @GameTest
    public void themesAddTheirNewMobTypesFromTheirTier(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.themesAddTheirNewMobTypesFromTheirTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void newMobTypesSpawnFromTheirThemesSpawner(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.newMobTypesSpawnFromTheirThemesSpawner(helper);
    }

    @GameTest
    public void mountedAndArmedMobTypesJoinTheirPoolFromTheirTier(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.mountedAndArmedMobTypesJoinTheirPoolFromTheirTier(helper);
    }

    @GameTest(maxTicks = 6000)
    public void floodedThemeMobsSpawnInWater(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.floodedThemeMobsSpawnInWater(helper);
    }

    @GameTest(maxTicks = 6000)
    public void mountedAndArmedMobTypesSpawnWithTheirRiderAndGear(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.mountedAndArmedMobTypesSpawnWithTheirRiderAndGear(helper);
    }

    @GameTest
    public void everyThemeSpawnsAWidePoolOfMobs(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.everyThemeSpawnsAWidePoolOfMobs(helper);
    }

    @GameTest
    public void guardiansIgnoreTheirKindsKnockback(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.guardiansIgnoreTheirKindsKnockback(helper);
    }

    @GameTest
    public void bossBarNamesTheBossOnlyInsideItsRoom(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.bossBarNamesTheBossOnlyInsideItsRoom(helper);
    }

    @GameTest
    public void trialSpawnersEjectTieredDungeonLoot(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.trialSpawnersEjectTieredDungeonLoot(helper);
    }

    @GameTest
    public void surfaceEntrancesLeadDownIntoAFullDungeon(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.surfaceEntrancesLeadDownIntoAFullDungeon(helper);
    }

    @GameTest
    public void dungeonEnchantmentsAreRewardOnlyAndTakeEffect(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.dungeonEnchantmentsAreRewardOnlyAndTakeEffect(helper);
    }

    @GameTest
    public void bossRewardsAreExclusiveAndRelicsKeepBaseStats(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.bossRewardsAreExclusiveAndRelicsKeepBaseStats(helper);
    }

    @GameTest
    public void feastLoreStatesItsTierAndBuffDurations(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.feastLoreStatesItsTierAndBuffDurations(helper);
    }

    @GameTest
    public void overMaxBooksApplyThroughAnvils(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.overMaxBooksApplyThroughAnvils(helper);
    }

    @GameTest
    public void enchantmentBlastsSpareAllies(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.enchantmentBlastsSpareAllies(helper);
    }

    @GameTest
    public void cataclysmBreaksNoBlocksWhereMobsMayNotGrief(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.cataclysmBreaksNoBlocksWhereMobsMayNotGrief(helper);
    }

    @GameTest
    public void killEnchantmentsRewardTheKillerAndBurstOnEnemies(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.killEnchantmentsRewardTheKillerAndBurstOnEnemies(helper);
    }

    @GameTest
    public void soulboundItemsSurviveDeath(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.soulboundItemsSurviveDeath(helper);
    }

    @GameTest
    public void grindstonesSalvageBooksAndEssenceThatAnvilsReapply(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.grindstonesSalvageBooksAndEssenceThatAnvilsReapply(helper);
    }

    @GameTest(maxTicks = 100)
    public void puzzleRoomsPlaceWholeAndHoldTheirChests(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.puzzleRoomsPlaceWholeAndHoldTheirChests(helper);
    }

    @GameTest(maxTicks = 100)
    public void framePuzzleOpensWhenEveryArrowPointsUp(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.framePuzzleOpensWhenEveryArrowPointsUp(helper);
    }

    @GameTest(maxTicks = 100)
    public void bookshelfPuzzleOpensWhenEveryShelfEndsOnItsLastSlot(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.bookshelfPuzzleOpensWhenEveryShelfEndsOnItsLastSlot(helper);
    }

    @GameTest(maxTicks = 150)
    public void targetPuzzleOpensWhenEveryBulbIsLit(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.targetPuzzleOpensWhenEveryBulbIsLit(helper);
    }

    @GameTest(maxTicks = 100)
    public void chordPuzzleOpensOnlyForItsChord(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.chordPuzzleOpensOnlyForItsChord(helper);
    }

    @GameTest(maxTicks = 400)
    public void sluicePuzzleOpensWhenTheStreamReachesTheTorch(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.sluicePuzzleOpensWhenTheStreamReachesTheTorch(helper);
    }

    @GameTest(maxTicks = 100)
    public void crafterPuzzleOpensWhenTheDiscPlays(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.crafterPuzzleOpensWhenTheDiscPlays(helper);
    }

    @GameTest(maxTicks = 200)
    public void everyPuzzleChestOpensLikeAVanillaChest(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.everyPuzzleChestOpensLikeAVanillaChest(helper);
    }

    @GameTest(maxTicks = 200)
    public void everyPuzzleRoomHidesItsMachinery(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.everyPuzzleRoomHidesItsMachinery(helper);
    }

    @GameTest(maxTicks = 400)
    public void puzzleSolvePlaysItsFanfareWhenTheAnswerIsSubmitted(
            final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.puzzleSolvePlaysItsFanfareWhenTheAnswerIsSubmitted(helper);
    }

    @GameTest(maxTicks = 100)
    public void lockRefusalsKnockOncePerHalfSecond(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.lockRefusalsKnockOncePerHalfSecond(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerMobsCarryVanillaGear(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerMobsCarryVanillaGear(helper);
    }

    @GameTest(maxTicks = 6000)
    public void dungeonSpawnerGearScalesWithTier(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.dungeonSpawnerGearScalesWithTier(helper);
    }

    @GameTest(maxTicks = 100)
    public void aRefusedClickSaysItsMessageOnce(final @NotNull GameTestHelper helper) {
        DungeonGameTestSuite.aRefusedClickSaysItsMessageOnce(helper);
    }

    @GameTest(maxTicks = 200)
    public void lavaTrapTakesTheThemeAndKeepsItsLava(final @NotNull GameTestHelper helper) {
        LavaTrapGameTests.lavaTrapTakesTheThemeAndKeepsItsLava(helper);
    }

    @GameTest(maxTicks = 100)
    public void lavaTrapIsInNoTrapPool(final @NotNull GameTestHelper helper) {
        LavaTrapGameTests.lavaTrapIsInNoTrapPool(helper);
    }

    @GameTest(maxTicks = 100)
    public void championsGlintAndShowTheirName(final @NotNull GameTestHelper helper) {
        ChampionGameTests.championsGlintAndShowTheirName(helper);
    }

    @GameTest(maxTicks = 100)
    public void championsGlowInTheirMobsColour(final @NotNull GameTestHelper helper) {
        ChampionGameTests.championsGlowInTheirMobsColour(helper);
    }

    @GameTest(maxTicks = 200)
    public void leapingChampionCrouchesThenPounces(final @NotNull GameTestHelper helper) {
        ChampionGameTests.leapingChampionCrouchesThenPounces(helper);
    }

    @GameTest(maxTicks = 200)
    public void crushingChampionHopsThenSlams(final @NotNull GameTestHelper helper) {
        ChampionGameTests.crushingChampionHopsThenSlams(helper);
    }

    @GameTest(maxTicks = 200)
    public void graspingChampionGlowsThenPulls(final @NotNull GameTestHelper helper) {
        ChampionGameTests.graspingChampionGlowsThenPulls(helper);
    }

    @GameTest(maxTicks = 200)
    public void championsAttackOnTheirOwnTicks(final @NotNull GameTestHelper helper) {
        ChampionGameTests.championsAttackOnTheirOwnTicks(helper);
    }

    @GameTest(maxTicks = 100)
    public void evokerVexesCarryTheFloorsMark(final @NotNull GameTestHelper helper) {
        ChampionGameTests.evokerVexesCarryTheFloorsMark(helper);
    }

    @GameTest(maxTicks = 400)
    public void deadEndsEveryPassageLeadsToADestination(final @NotNull GameTestHelper helper) {
        DeadEndGameTests.everyPassageLeadsToADestination(helper);
    }

    @GameTest(maxTicks = 200)
    public void deadEndsLockPlanPointsAtKeptPieces(final @NotNull GameTestHelper helper) {
        DeadEndGameTests.lockPlanPointsAtKeptPieces(helper);
    }

    @GameTest(maxTicks = 400)
    public void deadEndsPlacedFloorsHaveNoBlindDoorwayOrStub(final @NotNull GameTestHelper helper) {
        DeadEndGameTests.placedFloorsHaveNoBlindDoorwayOrStub(helper);
    }

    @GameTest(maxTicks = 2400)
    public void deadEndsStagedBuildsHaveNoBlindDoorwayOrStub(final @NotNull GameTestHelper helper) {
        DeadEndGameTests.stagedBuildsHaveNoBlindDoorwayOrStub(helper);
    }

    @GameTest(maxTicks = 400)
    public void floorLiquidsOnlyWhereTemplatesPutThem(final @NotNull GameTestHelper helper) {
        FloorLiquidGameTests.liquidsOnlyWhereTemplatesPutThem(helper);
    }

    @GameTest(maxTicks = 100)
    public void floorLiquidsPassagesKeepOutTheWaterAroundThem(
            final @NotNull GameTestHelper helper) {
        FloorLiquidGameTests.passagesKeepOutTheWaterAroundThem(helper);
    }

    @GameTest(maxTicks = 100)
    public void floorLiquidsRoomsKeepOutTheWaterAroundThem(final @NotNull GameTestHelper helper) {
        FloorLiquidGameTests.roomsKeepOutTheWaterAroundThem(helper);
    }

    @GameTest(maxTicks = 200)
    public void themeStairsEveryStaircaseKeepsItsSteps(final @NotNull GameTestHelper helper) {
        ThemeStairsGameTests.everyStaircaseKeepsItsSteps(helper);
    }

    @GameTest(maxTicks = 400)
    public void themeStairsLevelsChangeOnlyOnStaircases(final @NotNull GameTestHelper helper) {
        ThemeStairsGameTests.levelsChangeOnlyOnStaircases(helper);
    }

    @GameTest(maxTicks = 100)
    public void themeStairsEveryStaircaseOpensOutOfBothEnds(final @NotNull GameTestHelper helper) {
        ThemeStairsGameTests.everyStaircaseOpensOutOfBothEnds(helper);
    }

    @GameTest(maxTicks = 100)
    public void entranceFallingBlocksRestOnTheEntrance(final @NotNull GameTestHelper helper) {
        EntranceGameTests.fallingBlocksRestOnTheEntrance(helper);
    }

    @GameTest(maxTicks = 200)
    public void entranceSurfaceSitsAtTerrainHeight(final @NotNull GameTestHelper helper) {
        EntranceGameTests.surfaceSitsAtTerrainHeight(helper);
    }

    @GameTest(maxTicks = 200)
    public void entranceArchwaySupportsSurviveThemeWeathering(
            final @NotNull GameTestHelper helper) {
        EntranceGameTests.archwaySupportsSurviveThemeWeathering(helper);
    }

    @GameTest(maxTicks = 200)
    public void drownedDepthsJoinsTheRotationAndPlansEveryTier(
            final @NotNull GameTestHelper helper) {
        DrownedDepthsGameTests.joinsRotationAndPlansEveryTier(helper);
    }

    @GameTest(maxTicks = 400)
    public void drownedDepthsFloorIsReachableAndBreathable(final @NotNull GameTestHelper helper) {
        DrownedDepthsGameTests.floorIsReachableAndBreathable(helper);
    }

    @GameTest(maxTicks = 100)
    public void drownedDepthsDrownedCarryTridentsFromTier3(final @NotNull GameTestHelper helper) {
        DrownedDepthsGameTests.drownedCarryTridentsFromTier3(helper);
    }

    @GameTest(maxTicks = 400)
    public void drownedDepthsForgeFloorDoesNotDragASwimmerDown(
            final @NotNull GameTestHelper helper) {
        DrownedDepthsGameTests.forgeFloorDoesNotDragASwimmerDown(helper);
    }

    @GameTest(maxTicks = 100)
    public void drownedDepthsSluiceRoomKeepsItsOwnWater(final @NotNull GameTestHelper helper) {
        DrownedDepthsGameTests.sluiceRoomKeepsItsOwnWater(helper);
    }
}
