package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import org.jetbrains.annotations.NotNull;

public final class GuardianAnswerGameTest {

    @GameTest(maxTicks = 400)
    public void bossShockwavePushesPlayersAwayFromTheBoss(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.bossShockwavePushesPlayersAwayFromTheBoss(helper);
    }

    @GameTest(maxTicks = 400)
    public void enragedGuardiansNeverKillAFullHealthPlayerInOneHit(
            final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.enragedGuardiansNeverKillAFullHealthPlayerInOneHit(helper);
    }

    @GameTest(maxTicks = 400)
    public void guardianRecordsAreFreedOnEveryWayOut(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.guardianRecordsAreFreedOnEveryWayOut(helper);
    }

    @GameTest(maxTicks = 400)
    public void minibossKeepsItsAnswerUntilItHasATarget(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.minibossKeepsItsAnswerUntilItHasATarget(helper);
    }

    @GameTest(maxTicks = 400)
    public void enragedGuardianStaysEnragedAfterAReload(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.enragedGuardianStaysEnragedAfterAReload(helper);
    }

    @GameTest(maxTicks = 400)
    public void shockwaveDamageGrowsWithTheBossTier(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.shockwaveDamageGrowsWithTheBossTier(helper);
    }

    @GameTest(maxTicks = 400)
    public void aHitFromInsideItsReachClearsTheCount(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.aHitFromInsideItsReachClearsTheCount(helper);
    }

    @GameTest(maxTicks = 600)
    public void anEnragedGuardianAnswersAgainSooner(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.anEnragedGuardianAnswersAgainSooner(helper);
    }

    @GameTest(maxTicks = 400)
    public void aHealedGuardianIsNoLongerEnraged(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.aHealedGuardianIsNoLongerEnraged(helper);
    }

    @GameTest(maxTicks = 400)
    public void minibossChargesAtItsTarget(final @NotNull GameTestHelper helper) {
        GuardianAnswerGameTests.minibossChargesAtItsTarget(helper);
    }
}
