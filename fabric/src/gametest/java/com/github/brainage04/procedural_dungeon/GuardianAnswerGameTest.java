package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class GuardianAnswerGameTest {

    @GameTest(maxTicks = 400)
    public void bossShockwavePushesPlayersAwayFromTheBoss(GameTestHelper helper) {
        GuardianAnswerGameTests.bossShockwavePushesPlayersAwayFromTheBoss(helper);
    }
}
