package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class GuardianAnswerGameTest {

    @GameTest(maxTicks = 400)
    public void bossShockwavePushesPlayersAwayFromTheBoss(final GameTestHelper helper) {
        GuardianAnswerGameTests.bossShockwavePushesPlayersAwayFromTheBoss(helper);
    }

    @GameTest(maxTicks = 400)
    public void enragedGuardiansNeverKillAFullHealthPlayerInOneHit(final GameTestHelper helper) {
        GuardianAnswerGameTests.enragedGuardiansNeverKillAFullHealthPlayerInOneHit(helper);
    }

    @GameTest(maxTicks = 400)
    public void guardianRecordsAreFreedOnEveryWayOut(final GameTestHelper helper) {
        GuardianAnswerGameTests.guardianRecordsAreFreedOnEveryWayOut(helper);
    }

    @GameTest(maxTicks = 400)
    public void minibossKeepsItsAnswerUntilItHasATarget(final GameTestHelper helper) {
        GuardianAnswerGameTests.minibossKeepsItsAnswerUntilItHasATarget(helper);
    }

    @GameTest(maxTicks = 400)
    public void enragedGuardianStaysEnragedAfterAReload(final GameTestHelper helper) {
        GuardianAnswerGameTests.enragedGuardianStaysEnragedAfterAReload(helper);
    }

    @GameTest(maxTicks = 400)
    public void shockwaveDamageGrowsWithTheBossTier(final GameTestHelper helper) {
        GuardianAnswerGameTests.shockwaveDamageGrowsWithTheBossTier(helper);
    }

    @GameTest(maxTicks = 400)
    public void aHitFromInsideItsReachClearsTheCount(final GameTestHelper helper) {
        GuardianAnswerGameTests.aHitFromInsideItsReachClearsTheCount(helper);
    }

    @GameTest(maxTicks = 600)
    public void anEnragedGuardianAnswersAgainSooner(final GameTestHelper helper) {
        GuardianAnswerGameTests.anEnragedGuardianAnswersAgainSooner(helper);
    }

    @GameTest(maxTicks = 400)
    public void aHealedGuardianIsNoLongerEnraged(final GameTestHelper helper) {
        GuardianAnswerGameTests.aHealedGuardianIsNoLongerEnraged(helper);
    }

    @GameTest(maxTicks = 400)
    public void minibossChargesAtItsTarget(final GameTestHelper helper) {
        GuardianAnswerGameTests.minibossChargesAtItsTarget(helper);
    }
}
