package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Fabric registrations of {@link LockGameTests}; NeoForge registers the same functions by name. */
public final class LockGameTest {
    @GameTest(maxTicks = 100)
    public void lockedChestsStayShutThroughTheLoaderUseHook(final GameTestHelper helper) {
        LockGameTests.lockedChestsStayShutThroughTheLoaderUseHook(helper);
    }

    @GameTest(maxTicks = 100)
    public void sealedBossRoomsResistDiggingAndKeepTheirDoor(final GameTestHelper helper) {
        LockGameTests.sealedBossRoomsResistDiggingAndKeepTheirDoor(helper);
    }

    @GameTest(maxTicks = 100)
    public void pistonsFluidsAndBlastsCannotOpenASealedRoom(final GameTestHelper helper) {
        LockGameTests.pistonsFluidsAndBlastsCannotOpenASealedRoom(helper);
    }

    @GameTest(maxTicks = 100)
    public void puzzleMachineryResistsDiggingUntilSolved(final GameTestHelper helper) {
        LockGameTests.puzzleMachineryResistsDiggingUntilSolved(helper);
    }

    @GameTest(maxTicks = 400)
    public void puzzleWatcherLeavesTheNeighbourChunkUnloaded(final GameTestHelper helper) {
        LockGameTests.puzzleWatcherLeavesTheNeighbourChunkUnloaded(helper);
    }

    @GameTest(maxTicks = 400)
    public void puzzleWrongAnswerLeavesTheMechanismChunkUnloaded(final GameTestHelper helper) {
        LockGameTests.puzzleWrongAnswerLeavesTheMechanismChunkUnloaded(helper);
    }

    @GameTest(maxTicks = 100)
    public void hoppersAndJoinedChestsCannotDrainLockedChests(final GameTestHelper helper) {
        LockGameTests.hoppersAndJoinedChestsCannotDrainLockedChests(helper);
    }

    @GameTest(maxTicks = 100)
    public void brokenKeyChestsLoseExplosionProtection(final GameTestHelper helper) {
        LockGameTests.brokenKeyChestsLoseExplosionProtection(helper);
    }

    @GameTest(maxTicks = 100)
    public void lockReadsDoNotCreateLockData(final GameTestHelper helper) {
        LockGameTests.lockReadsDoNotCreateLockData(helper);
    }

    @GameTest(maxTicks = 100)
    public void lockDataIsVersionedAndRoundTrips(final GameTestHelper helper) {
        LockGameTests.lockDataIsVersionedAndRoundTrips(helper);
    }

    @GameTest(maxTicks = 100)
    public void lockPlansApplyByChunk(final GameTestHelper helper) {
        LockGameTests.lockPlansApplyByChunk(helper);
    }

    @GameTest(maxTicks = 300)
    public void bossLootWaitsForTheGuardian(final GameTestHelper helper) {
        LockGameTests.bossLootWaitsForTheGuardian(helper);
    }

    @GameTest(maxTicks = 200)
    public void bossKeyBurntInLavaIsReissuedAndRetired(final GameTestHelper helper) {
        LockGameTests.bossKeyBurntInLavaIsReissuedAndRetired(helper);
    }

    @GameTest(maxTicks = 100)
    public void storedAndMovedBossKeysAreNotReissued(final GameTestHelper helper) {
        LockGameTests.storedAndMovedBossKeysAreNotReissued(helper);
    }

    @GameTest(maxTicks = 800)
    public void clearedAndCreativeDeletedBossKeysAreReissued(final GameTestHelper helper) {
        LockGameTests.clearedAndCreativeDeletedBossKeysAreReissued(helper);
    }

    @GameTest(maxTicks = 100)
    public void operatorsCanReissueALostBossKey(final GameTestHelper helper) {
        LockGameTests.operatorsCanReissueALostBossKey(helper);
    }

    @GameTest(maxTicks = 100)
    public void doorLocksFollowTheirChunkNotTheLockIndex(final GameTestHelper helper) {
        LockGameTests.doorLocksFollowTheirChunkNotTheLockIndex(helper);
    }
}
