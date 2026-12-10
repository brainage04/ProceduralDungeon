package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class MechanicsGameTest {
    @GameTest(maxTicks = 400)
    public void naturalGenerationSwitchesStopNewDungeonStarts(final GameTestHelper helper) {
        MechanicsGameTests.naturalGenerationSwitchesStopNewDungeonStarts(helper);
    }

    @GameTest
    public void grindstoneSalvageGameRuleRestoresTheVanillaGrindstone(final GameTestHelper helper) {
        MechanicsGameTests.grindstoneSalvageGameRuleRestoresTheVanillaGrindstone(helper);
    }

    @GameTest
    public void globalMechanicsScopeTurnsOffSalvageAnvilsAndSoulbound(final GameTestHelper helper) {
        MechanicsGameTests.globalMechanicsScopeTurnsOffSalvageAnvilsAndSoulbound(helper);
    }

    @GameTest
    public void guardianNameTagsAreOffUntilTheGameRuleShowsThem(final GameTestHelper helper) {
        MechanicsGameTests.guardianNameTagsAreOffUntilTheGameRuleShowsThem(helper);
    }
}
