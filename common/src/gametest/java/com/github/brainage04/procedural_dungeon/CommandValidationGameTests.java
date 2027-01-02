package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonChampions;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonElites;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobTiers;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.test.DungeonVariantSmokeTester;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseBox;
import net.minecraft.commands.ParseContext;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public enum CommandValidationGameTests {
    ;

    private static final int DEEP_TIER = 500;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "command_arguments_validate_uuids_bounds_and_unknown_themes",
                        CommandValidationGameTests
                                ::commandArgumentsValidateUuidsBoundsAndUnknownThemes),
                new DungeonGameTestSuite.TestCase(
                        "elite_only_tags_still_scale_deep_damage_taken",
                        CommandValidationGameTests::eliteOnlyTagsStillScaleDeepDamageTaken),
                new DungeonGameTestSuite.TestCase(
                        "numeric_boundaries_keep_tier_helpers_in_range",
                        CommandValidationGameTests::numericBoundariesKeepTierHelpersInRange));
    }

    private static int executeCommand(
            final @NotNull CommandSourceStack source, final @NotNull String command)
            throws CommandSyntaxException {
        final ParseBox.Result parsed =
                source.getServer().getCommands().parseBox().parse(command, ParseContext.of(source));
        return parsed.unpack().executeAll(source, (context, success, result) -> {});
    }

    public static void commandArgumentsValidateUuidsBoundsAndUnknownThemes(
            final @NotNull GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ParseBox parseBox = server.getCommands().parseBox();
        final CommandSourceStack unprivileged =
                server.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
        for (final String command :
                List.of(
                        "generatedungeon",
                        "generatedungeonstatus",
                        "dungeonlocks",
                        "testdungeonvariants",
                        "benchmarkdungeons",
                        "structuregallery",
                        "dungeon",
                        "dungeondebug")) {
            helper.assertTrue(
                    parseBox.parse(command, ParseContext.of(unprivileged)).isEmpty(),
                    command + " must reject non-operators");
        }

        final CommandSourceStack source =
                server.createCommandSourceStack()
                        .withLevel(helper.getLevel())
                        .withPosition(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)))
                        .withSuppressedOutput();
        final List<String> rejected =
                List.of(
                        "dungeondebug retry not-a-uuid",
                        "dungeondebug cancel not-a-uuid",
                        "dungeondebug retry 123",
                        "dungeondebug build procedural_dungeon:cobblestone 6 1",
                        "dungeondebug build procedural_dungeon:cobblestone 1 0",
                        "dungeondebug build procedural_dungeon:cobblestone 1 "
                                + (JigsawStructure.MAX_DEPTH + 1),
                        "testdungeonvariants 0",
                        "testdungeonvariants "
                                + (DungeonVariantSmokeTester.getVariantKeys().size() + 1),
                        "testdungeonvariants 1 63",
                        "testdungeonvariants 1 1025",
                        "benchmarkdungeons preload 0",
                        "benchmarkdungeons preload 1 256 17",
                        "benchmarkdungeons generation " + (EnumDungeonTheme.values().length + 1),
                        "benchmarkdungeons generation 1 0",
                        "benchmarkdungeons generation 1 2049",
                        "structuregallery build -1",
                        "structuregallery build 257",
                        "dungeonlocks list 101",
                        "dungeonlocks doors reveal 513",
                        "dungeonlocks keys list 0");
        for (final String command : rejected) {
            boolean syntaxError = false;
            try {
                executeCommand(source, command);
            } catch (CommandSyntaxException expected) {
                syntaxError = true;
            }
            helper.assertTrue(
                    syntaxError,
                    "Out-of-range or malformed arguments must be rejected: " + command);
        }

        try {
            helper.assertTrue(
                    executeCommand(source, "dungeondebug build procedural_dungeon:missing 1 1")
                            == 0,
                    "An unknown dungeon theme must be rejected without building");
            final UUID missingJob = UUID.fromString("00000000-0000-0000-0000-000000000000");
            helper.assertTrue(
                    executeCommand(source, "dungeondebug retry " + missingJob) == 0,
                    "A well-formed unknown job must reach the retry handler");
            helper.assertTrue(
                    executeCommand(source, "dungeondebug cancel " + missingJob) == 0,
                    "A well-formed unknown job must reach the cancel handler");
        } catch (CommandSyntaxException exception) {
            throw new AssertionError(
                    "The documented debug command shape must parse its arguments", exception);
        }
        helper.succeed();
    }

    public static void eliteOnlyTagsStillScaleDeepDamageTaken(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Mob zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(zombie != null, "A zombie must be created for the tag check");
        DungeonMobEffects.apply(
                zombie, DEEP_TIER, EnumDungeonTheme.COBBLESTONE, helper.absolutePos(BlockPos.ZERO));
        helper.assertTrue(
                DungeonMobEffects.elite(zombie) && DungeonMobEffects.tierOf(zombie) == DEEP_TIER,
                "A tier " + DEEP_TIER + " mob must carry both its tier and elite marks");
        final float withTierTag = DungeonMobEffects.damageTakenScale(zombie);
        final String tierTag = DungeonMobEffects.TIER_TAG_PREFIX + DEEP_TIER;
        zombie.removeTag(tierTag);
        helper.assertTrue(
                !zombie.entityTags().contains(tierTag),
                "Removing the tier tag must leave only the elite mark");
        final float eliteOnly = DungeonMobEffects.damageTakenScale(zombie);
        helper.assertTrue(
                withTierTag < 1.0F && Math.abs(eliteOnly - withTierTag) < 1.0E-6F,
                "An elite-only deep mob must keep the damage scaling of its elite tier: "
                        + eliteOnly
                        + " against "
                        + withTierTag);
        zombie.discard();
        helper.succeed();
    }

    public static void numericBoundariesKeepTierHelpersInRange(
            final @NotNull GameTestHelper helper) {
        helper.assertTrue(
                DungeonMobTiers.veteranWeight(Integer.MIN_VALUE) == DungeonMobTiers.VETERAN_WEIGHT
                        && DungeonMobTiers.heavyweightWeight(Integer.MIN_VALUE)
                                == DungeonMobTiers.HEAVYWEIGHT_WEIGHT,
                "Negative tiers must not overflow veteran or heavyweight weights");
        helper.assertTrue(
                DungeonSpawners.delayScale(Integer.MIN_VALUE) == 1.0,
                "A negative tier must keep the undiminished spawner delay");
        helper.assertTrue(
                DungeonMobEffects.vexLifeFor(600, Integer.MIN_VALUE) == 600,
                "A negative tier must not extend a vex's life");
        helper.assertTrue(
                Math.abs(DungeonMobEffects.strengthShare(Integer.MIN_VALUE) - 1.0) < 1.0E-9,
                "A negative tier must not overflow its strength share");
        helper.assertTrue(
                DungeonChampions.cooldownFor(Integer.MIN_VALUE) > DungeonChampions.cooldownFor(-3)
                        && DungeonChampions.cooldownFor(Integer.MIN_VALUE) >= 0
                        && DungeonChampions.rateDamage(Integer.MIN_VALUE) == 1.0,
                "A negative tier must not overflow a champion's cooldown or rate damage");
        helper.assertTrue(
                DungeonChampions.knockbackResistanceFor(
                                DungeonChampions.EnumKind.LEAPING, Integer.MIN_VALUE)
                        == 0.0,
                "A negative tier must not add negative knockback resistance");
        helper.assertTrue(
                DungeonElites.lootRolls(Integer.MIN_VALUE) == 1
                        && DungeonElites.lootRolls(50) == 24,
                "Elite loot rolls must stay positive at the integer boundary and keep tier 50"
                        + " at 24");
        helper.assertTrue(
                DungeonChampions.cooldownFor(21) == 0
                        && Math.abs(DungeonChampions.rateDamage(21) - 2.0) < 1.0E-9,
                "Deep champion cooldown and rate damage must keep their documented values");
        helper.assertTrue(
                EnumDungeonTier.spawnerValue(6, tier -> tier.spawnerRequiredPlayerRange) == 36
                        && EnumDungeonTier.spawnerValue(
                                        Integer.MAX_VALUE, tier -> tier.spawnerRequiredPlayerRange)
                                == Short.MAX_VALUE,
                "Spawner ranges must keep their tier step and upper bound");
        helper.assertTrue(
                EnumDungeonTheme.find("cobblestone").orElseThrow() == EnumDungeonTheme.COBBLESTONE
                        && EnumDungeonTheme.find("procedural_dungeon:cobblestone").orElseThrow()
                                == EnumDungeonTheme.COBBLESTONE
                        && EnumDungeonTheme.find("not_a_theme").isEmpty(),
                "Theme lookup must accept bare and namespaced names and reject unknown themes");
        helper.succeed();
    }
}
