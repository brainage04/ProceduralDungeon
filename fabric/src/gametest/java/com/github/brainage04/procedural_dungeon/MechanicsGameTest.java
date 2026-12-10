package com.github.brainage04.procedural_dungeon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import org.jetbrains.annotations.NotNull;

public final class MechanicsGameTest {
    @GameTest(maxTicks = 400)
    public void naturalGenerationSwitchesStopNewDungeonStarts(
            final @NotNull GameTestHelper helper) {
        MechanicsGameTests.naturalGenerationSwitchesStopNewDungeonStarts(helper);
    }

    @GameTest
    public void grindstoneSalvageGameRuleRestoresTheVanillaGrindstone(
            final @NotNull GameTestHelper helper) {
        MechanicsGameTests.grindstoneSalvageGameRuleRestoresTheVanillaGrindstone(helper);
    }

    @GameTest
    public void globalMechanicsScopeTurnsOffSalvageAnvilsAndSoulbound(
            final @NotNull GameTestHelper helper) {
        MechanicsGameTests.globalMechanicsScopeTurnsOffSalvageAnvilsAndSoulbound(helper);
    }

    @GameTest
    public void guardianNameTagsAreOffUntilTheGameRuleShowsThem(
            final @NotNull GameTestHelper helper) {
        MechanicsGameTests.guardianNameTagsAreOffUntilTheGameRuleShowsThem(helper);
    }
}
