package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class GuardianAnswerGameTest {

    @GameTest(maxTicks = 400)
    public void bossShockwavePushesPlayersAwayFromTheBoss(GameTestHelper helper) {
        GuardianAnswerGameTests.bossShockwavePushesPlayersAwayFromTheBoss(helper);
    }

    @GameTest(maxTicks = 400)
    public void enragedGuardiansNeverKillAFullHealthPlayerInOneHit(GameTestHelper helper) {
        GuardianAnswerGameTests.enragedGuardiansNeverKillAFullHealthPlayerInOneHit(helper);
    }

    @GameTest(maxTicks = 400)
    public void guardianRecordsAreFreedOnEveryWayOut(GameTestHelper helper) {
        GuardianAnswerGameTests.guardianRecordsAreFreedOnEveryWayOut(helper);
    }

    @GameTest(maxTicks = 400)
    public void minibossKeepsItsAnswerUntilItHasATarget(GameTestHelper helper) {
        GuardianAnswerGameTests.minibossKeepsItsAnswerUntilItHasATarget(helper);
    }

    @GameTest(maxTicks = 400)
    public void enragedGuardianStaysEnragedAfterAReload(GameTestHelper helper) {
        GuardianAnswerGameTests.enragedGuardianStaysEnragedAfterAReload(helper);
    }

    @GameTest(maxTicks = 400)
    public void shockwaveDamageGrowsWithTheBossTier(GameTestHelper helper) {
        GuardianAnswerGameTests.shockwaveDamageGrowsWithTheBossTier(helper);
    }

    @GameTest(maxTicks = 400)
    public void aHitFromInsideItsReachClearsTheCount(GameTestHelper helper) {
        GuardianAnswerGameTests.aHitFromInsideItsReachClearsTheCount(helper);
    }

    @GameTest(maxTicks = 600)
    public void anEnragedGuardianAnswersAgainSooner(GameTestHelper helper) {
        GuardianAnswerGameTests.anEnragedGuardianAnswersAgainSooner(helper);
    }

    @GameTest(maxTicks = 400)
    public void aHealedGuardianIsNoLongerEnraged(GameTestHelper helper) {
        GuardianAnswerGameTests.aHealedGuardianIsNoLongerEnraged(helper);
    }

    @GameTest(maxTicks = 400)
    public void minibossChargesAtItsTarget(GameTestHelper helper) {
        GuardianAnswerGameTests.minibossChargesAtItsTarget(helper);
    }
}
