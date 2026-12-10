package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonChampions;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobTiers;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawnerCaps;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.enchantment.DungeonEnchantments;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import com.github.brainage04.procedural_dungeon.lock.PuzzleWrongAnswers;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.MeleeAttack;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Tiers past 5 (Dungeon Crawl's deep floors, A-1047): the mobs, champions, spawners, puzzle waves
 * and guardians keep getting harder with no top tier, on the curves of
 * ~/agent-work/DcTierScale/DESIGN.md section 3.2 and Thomas's +10% health and damage per tier (15
 * Nov 2026). Tiers 1-5 stay as {@link TierPinGameTests} pins them.
 */
public enum DeepTierGameTests {
    ;

    private static final @NotNull Identifier ARMOUR = ProceduralDungeon.of("dungeon_armour");
    private static final @NotNull Identifier SPEED = ProceduralDungeon.of("dungeon_speed");
    private static final @NotNull Identifier JUMP = ProceduralDungeon.of("dungeon_jump");
    private static final @NotNull Identifier HEALTH = ProceduralDungeon.of("dungeon_health");
    private static final @NotNull Identifier ENRAGE_DAMAGE =
            ProceduralDungeon.of("guardian_enrage_damage");

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_spawner_mobs_keep_growing_past_tier_five",
                        DeepTierGameTests::deepTierSpawnerMobsKeepGrowingPastTierFive),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_numbers_keep_growing_past_tier_five",
                        DeepTierGameTests::deepTierNumbersKeepGrowingPastTierFive),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_mobs_move_jump_step_and_attack_faster",
                        DeepTierGameTests::deepTierMobsMoveJumpStepAndAttackFaster),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_boss_chests_roll_stronger_relics_and_longer_feasts",
                        DeepTierGameTests::deepTierBossChestsRollStrongerRelicsAndLongerFeasts),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_strength_starts_at_tier_five",
                        DeepTierGameTests::deepTierStrengthStartsAtTierFive),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_room_target_passes_one_hundred",
                        DeepTierGameTests::deepTierRoomTargetPassesOneHundred),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_scaling_has_no_caps",
                        DeepTierGameTests::deepTierScalingHasNoCaps),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_champion_attack_rate_becomes_damage",
                        ChampionGameTests::deepTierChampionAttackRateBecomesDamage));
    }

    /**
     * Strength's level is the tier over 5 (Thomas, 16 Nov 2026: I at tier 5, II at 10, III at 15,
     * no cap): a tier-4 zombie never spawns with it, and every zombie that rolls its family's
     * effect at tiers 5, 10 and 50 has Strength I, II and X. At tier 50 every plain zombie rolls
     * it.
     */
    public static void deepTierStrengthStartsAtTierFive(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = DungeonGameTestSuite.darkSpawnerRoom(level, helper);
        final ServerPlayer player =
                DungeonGameTestSuite.joinMockPlayer(helper, spawner.offset(1, 0, 0));
        DungeonGameTestSuite.whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    // A spawner that names no theme rolls no elites, so every zombie is plain.
                    final int[][] rows = {{4, 0, 200}, {5, 1, 200}, {10, 2, 80}, {50, 10, 20}};
                    for (final int[] row : rows) {
                        final int tier = row[0];
                        int strong = 0;
                        for (int index = 0; index < row[2]; index++) {
                            final Mob zombie =
                                    DungeonGameTestSuite.spawnFromSpawner(
                                            level, spawner, "minecraft:zombie", tier, null);
                            final MobEffectInstance strength =
                                    zombie.getEffect(MobEffects.STRENGTH);
                            zombie.discard();
                            if (strength == null) {
                                continue;
                            }
                            strong++;
                            helper.assertTrue(
                                    row[1] > 0 && strength.getAmplifier() == row[1] - 1,
                                    "A tier %d zombie must have Strength level %d, got amplifier %d"
                                            .formatted(tier, row[1], strength.getAmplifier()));
                        }
                        helper.assertTrue(
                                row[1] == 0 || strong > 0,
                                "Some tier %d zombies must roll Strength".formatted(tier));
                        helper.assertTrue(
                                tier != 50 || strong == row[2],
                                "Every tier 50 zombie rolls Strength, %d of %d did"
                                        .formatted(strong, row[2]));
                    }
                    DungeonGameTestSuite.leaveMockPlayers(helper, player);
                    helper.succeed();
                });
    }

    /**
     * A deep tier's room target has no top (Thomas, 16 Nov 2026: no caps on floors): tiers 8 and
     * 500 accept a 201-room target, and a 150-room target plans exactly 150 rooms within seeds 0-7.
     */
    public static void deepTierRoomTargetPassesOneHundred(final @NotNull GameTestHelper helper) {
        final int tier = 8;
        final int rooms = 150;
        helper.assertTrue(
                ProceduralDungeonApi.maxRooms(tier) > ProceduralDungeonApi.MAX_ROOMS,
                "A tier %d room target goes past %d, got a top of %d"
                        .formatted(
                                tier,
                                ProceduralDungeonApi.MAX_ROOMS,
                                ProceduralDungeonApi.maxRooms(tier)));
        for (final int deep : new int[] {8, 500}) {
            boolean refused = false;
            try {
                DungeonPlanner.planNow(
                        helper.getLevel().getServer(),
                        new DungeonRequest(
                                "cobblestone",
                                deep,
                                ProceduralDungeonApi.MAX_DEPTH,
                                0L,
                                false,
                                201));
            } catch (IllegalArgumentException expected) {
                refused = true;
            }
            helper.assertTrue(
                    ProceduralDungeonApi.maxRooms(deep) == Integer.MAX_VALUE && !refused,
                    "A tier %d room target has no top and accepts 201: top %d, refused %s"
                            .formatted(deep, ProceduralDungeonApi.maxRooms(deep), refused));
        }
        IDungeonPlan found = null;
        for (long seed = 0; seed < 8 && found == null; seed++) {
            found =
                    DungeonPlanner.planNow(
                                    helper.getLevel().getServer(),
                                    new DungeonRequest(
                                            "cobblestone",
                                            tier,
                                            ProceduralDungeonApi.MAX_DEPTH,
                                            seed,
                                            false,
                                            rooms))
                            .orElse(null);
        }
        helper.assertTrue(
                found != null && found.rooms() == rooms,
                "A seed of 0-7 must plan a tier %d dungeon of exactly %d rooms, got %s"
                        .formatted(tier, rooms, found == null ? "none" : found.rooms()));
        helper.succeed();
    }

    /**
     * Values that stopped at a cap past tier 5 keep growing (Thomas, 16 Nov 2026: no caps on
     * scaling for anything). Each number named here was the old cap.
     */
    public static void deepTierScalingHasNoCaps(final @NotNull GameTestHelper helper) {
        helper.assertTrue(
                PuzzleWrongAnswers.waveSize(10) == 20
                        && PuzzleWrongAnswers.maxLive(10) == 40
                        && PuzzleWrongAnswers.strength(50) == 10,
                "Tier 10 wave: 20 mobs (was 10), 40 live; tier 50 Strength X (was III): %d, %d, %d"
                        .formatted(
                                PuzzleWrongAnswers.waveSize(10),
                                PuzzleWrongAnswers.maxLive(10),
                                PuzzleWrongAnswers.strength(50)));
        helper.assertTrue(
                PuzzleWrongAnswers.debuffLevel(20) == 5
                        && PuzzleWrongAnswers.debuffTicks(20) == 20 * 105,
                "A tier 20 wrong answer debuffs at level V (was III) for 105 s (was 60); got %d, %d"
                        .formatted(
                                PuzzleWrongAnswers.debuffLevel(20),
                                PuzzleWrongAnswers.debuffTicks(20)));
        helper.assertTrue(
                DungeonMobEffects.vexLifeFor(600, 10) > DungeonMobEffects.vexLifeFor(600, 5),
                "A tier 10 vex outlives a tier 5 one: %d and %d"
                        .formatted(
                                DungeonMobEffects.vexLifeFor(600, 10),
                                DungeonMobEffects.vexLifeFor(600, 5)));
        helper.assertTrue(
                DungeonMobEffects.eliteOneIn(20) == 1,
                "Every tier 20 mob is an elite (was 1 in 4), got 1 in "
                        + DungeonMobEffects.eliteOneIn(20));
        helper.assertTrue(
                DungeonMobEffects.speedFor(30) > 0.20
                        && DungeonMobEffects.jumpFor(30) > 0.2
                        && DungeonMobEffects.stepHeightFor(20) > 1.5,
                "Tier 30 walk, jump pass +20%% and +0.2, tier 20 step passes 1.5: %s, %s, %s"
                        .formatted(
                                DungeonMobEffects.speedFor(30),
                                DungeonMobEffects.jumpFor(30),
                                DungeonMobEffects.stepHeightFor(20)));
        helper.assertTrue(
                DungeonChampions.cooldownFor(30) < DungeonChampions.WIND_UP_TICKS,
                "A tier 30 champion waits less than its wind-up, got "
                        + DungeonChampions.cooldownFor(30));

        final EnumDungeonTheme theme = EnumDungeonTheme.find("cobblestone").orElseThrow();
        final CompoundTag five = DungeonSpawners.spawnerTag(theme, 5, 1, RandomSource.create(47L));
        final CompoundTag ten = DungeonSpawners.spawnerTag(theme, 10, 1, RandomSource.create(47L));
        final CompoundTag thirty =
                DungeonSpawners.spawnerTag(theme, 30, 1, RandomSource.create(47L));
        for (final String key : List.of("SpawnCount", "MaxNearbyEntities", "RequiredPlayerRange")) {
            helper.assertTrue(
                    ten.getIntOr(key, -1) > five.getIntOr(key, -1),
                    "A tier 10 spawner's %s passes tier 5's %d, got %d"
                            .formatted(key, five.getIntOr(key, -1), ten.getIntOr(key, -1)));
        }
        helper.assertTrue(
                thirty.getIntOr("MinSpawnDelay", -1) < 50
                        && thirty.getIntOr("MaxSpawnDelay", -1) < 100,
                "A tier 30 spawner waits less than 50-100 ticks, got %d-%d"
                        .formatted(
                                thirty.getIntOr("MinSpawnDelay", -1),
                                thirty.getIntOr("MaxSpawnDelay", -1)));
        final Map<String, Integer> poolTwenty = weights(DungeonMobTiers.pool(theme, 20));
        final String veteran = "minecraft:" + DungeonMobTiers.veteran(theme);
        final String heavyweight = "minecraft:" + DungeonMobTiers.heavyweight(theme);
        helper.assertTrue(
                poolTwenty.get(veteran) > 3 && poolTwenty.get(heavyweight) > 3,
                "At tier 20 the veteran and heavyweight weigh more than 3: " + poolTwenty);

        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = DungeonGameTestSuite.darkSpawnerRoom(level, helper);
        final ServerPlayer player =
                DungeonGameTestSuite.joinMockPlayer(helper, spawner.offset(1, 0, 0));
        DungeonGameTestSuite.whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    // Tier 30: the strength curve's share, and an attack rate of 2.25 where a swing
                    // can only halve (the hurt window), so the rest, 2.25 / 2, multiplies the hit.
                    final Mob deep =
                            DungeonGameTestSuite.spawnFromSpawner(
                                    level, spawner, "minecraft:zombie", 30, null);
                    final float dealt = hitOnACow(level, spawner, deep);
                    helper.assertTrue(
                            Math.abs(dealt - 16.47F) < 1.0E-2F,
                            "A tier 30 zombie's 4-damage hit deals 16.47, got " + dealt);
                    helper.assertTrue(
                            DungeonMobEffects.attackInterval(deep, 20) == 10,
                            "A tier 30 zombie swings every 10 ticks, got "
                                    + DungeonMobEffects.attackInterval(deep, 20));
                    assertMark(
                            helper,
                            deep,
                            Attributes.ARMOR,
                            ARMOUR,
                            DungeonMobEffects.armourFor(30),
                            "tier 30 armour mark, whatever the mob wears");
                    deep.discard();
                    DungeonGameTestSuite.leaveMockPlayers(helper, player);

                    final BlockPos chestPos = helper.absolutePos(new BlockPos(1, 1, 1));
                    int stormstrings = 0;
                    for (long seed = 1; seed <= 64 && stormstrings == 0; seed++) {
                        for (final ItemStack stack :
                                rollChest(level, chestPos, "boss_room/cobblestone/tier_20", seed)) {
                            final int stormcaller = stormcallerLevel(stack);
                            if (stormcaller == 0) {
                                continue;
                            }
                            stormstrings++;
                            helper.assertTrue(
                                    stormcaller > 3,
                                    "A tier 20 Stormstring's Stormcaller passes III, got "
                                            + stormcaller);
                        }
                    }
                    helper.assertTrue(
                            stormstrings > 0, "64 tier 20 boss chests must roll a Stormstring");
                    helper.succeed();
                });
    }

    /** The level of Stormcaller on {@code stack}, or 0. */
    private static int stormcallerLevel(final @NotNull ItemStack stack) {
        final ItemEnchantments enchantments =
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (final Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.is(DungeonEnchantments.STORMCALLER)) {
                return enchantments.getLevel(enchantment);
            }
        }
        return 0;
    }

    /**
     * What a deep mob's body does with its tier (Thomas, 15 Nov 2026: scale more attributes per
     * tier past 5; 16 Nov: no caps). Each value grows by the same step every tier past 5, with no
     * top; tier 5 keeps vanilla's numbers. Expected, from {@link DungeonMobEffects}: undead walk
     * speed +20% at tier 10 and +48% at tier 20, jump strength +0.15 and +0.45, step height 1.275
     * and 2.625, chase speed x1.1875 and x1.5625, and every attack interval at vanilla's over 1.25
     * and 1.75 (a 20-tick melee swing 16 and 11 ticks).
     */
    public static void deepTierMobsMoveJumpStepAndAttackFaster(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = DungeonGameTestSuite.darkSpawnerRoom(level, helper);
        final ServerPlayer player =
                DungeonGameTestSuite.joinMockPlayer(helper, spawner.offset(1, 0, 0));
        DungeonGameTestSuite.whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    final BlockPos arena = openFloor(level, spawner.above(6));
                    deepBody(helper, level, spawner, arena, 5, 0.06, 0.0, 0.6, 1.0, Map.of());
                    deepBody(
                            helper,
                            level,
                            spawner,
                            arena,
                            10,
                            0.20,
                            0.15,
                            1.275,
                            1.1875,
                            Map.of(20, 16, 40, 32, 60, 48, 100, 80));
                    deepBody(
                            helper,
                            level,
                            spawner,
                            arena,
                            20,
                            0.48,
                            0.45,
                            2.625,
                            1.5625,
                            Map.of(20, 11, 40, 23, 60, 34, 100, 57));
                    deepStrength(helper, level, spawner);
                    DungeonGameTestSuite.leaveMockPlayers(helper, player);
                    helper.succeed();
                });
    }

    /**
     * Checks the body of tier {@code tier}'s mobs: an adult zombie's walk speed, jump, step height,
     * chase speed and melee interval, and the rate of fire of a skeleton's bow, a witch's potions
     * and a blaze's volleys, and a piglin brute's swing (a brain mob, which swings through {@code
     * MeleeAttack}). {@code intervals} maps a vanilla interval in ticks to the tier's; one it does
     * not name stays vanilla's.
     */
    private static void deepBody(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull BlockPos arena,
            final int tier,
            final double walk,
            final double jump,
            final double step,
            final double chase,
            final @NotNull Map<Integer, Integer> intervals) {
        final String at = "tier " + tier + " ";
        final Cow target = stillCow(level, arena.offset(2, 0, 0));

        Mob zombie = plainZombie(level, spawner, tier);
        for (int attempt = 0; zombie.isBaby() && attempt < 64; attempt++) {
            zombie.discard();
            zombie = plainZombie(level, spawner, tier);
        }
        toArena(zombie, arena);
        assertClose(
                helper, markOf(zombie, Attributes.MOVEMENT_SPEED, SPEED), walk, at + "walk speed");
        assertClose(helper, markOf(zombie, Attributes.JUMP_STRENGTH, JUMP), jump, at + "jump");
        assertClose(
                helper, zombie.getAttributeValue(Attributes.STEP_HEIGHT), step, at + "step height");
        final MeleeAttackGoal melee = goal(zombie, MeleeAttackGoal.class);
        call(melee, MeleeAttackGoal.class, "resetAttackCooldown");
        final int swing = (int) field(melee, MeleeAttackGoal.class, "ticksUntilNextAttack");
        final int interval = (int) call(melee, MeleeAttackGoal.class, "getAttackInterval");
        final int wantedSwing = intervals.getOrDefault(20, 20);
        helper.assertTrue(
                swing == wantedSwing && interval == wantedSwing,
                "A %szombie swings every %d ticks, got %d (interval %d)"
                        .formatted(at, wantedSwing, swing, interval));
        zombie.setTarget(target);
        // The goal looks for a path at most once every 20 game ticks from tick 0, and a test
        // world can be younger than that.
        setField(melee, MeleeAttackGoal.class, "lastCanUseCheck", -1000L);
        helper.assertTrue(melee.canUse(), at + "zombie must find a path to its target");
        melee.start();
        final double goalSpeed = (double) field(melee, MeleeAttackGoal.class, "speedModifier");
        final double navigationSpeed =
                (double) field(zombie.getNavigation(), PathNavigation.class, "speedModifier");
        assertClose(helper, navigationSpeed, goalSpeed * chase, at + "chase speed");
        melee.stop();
        zombie.discard();

        final Mob skeleton =
                DungeonGameTestSuite.spawnFromSpawner(
                        level, spawner, "minecraft:skeleton", tier, null);
        toArena(skeleton, arena);
        skeleton.setTarget(target);
        final RangedBowAttackGoal<?> bow = goal(skeleton, RangedBowAttackGoal.class);
        final int bowVanilla = (int) field(bow, RangedBowAttackGoal.class, "attackIntervalMin");
        helper.assertTrue(
                skeleton.getMainHandItem().is(Items.BOW), at + "skeleton must hold its bow");
        skeleton.startUsingItem(InteractionHand.MAIN_HAND);
        setField(
                skeleton,
                LivingEntity.class,
                "useItemRemaining",
                skeleton.getUseItem().getUseDuration(skeleton) - 20);
        bow.tick();
        final int bowWait = (int) field(bow, RangedBowAttackGoal.class, "attackTime");
        helper.assertTrue(
                bowWait == intervals.getOrDefault(bowVanilla, bowVanilla),
                "A %sskeleton waits %d ticks after a shot (vanilla %d), got %d"
                        .formatted(
                                at,
                                intervals.getOrDefault(bowVanilla, bowVanilla),
                                bowVanilla,
                                bowWait));
        skeleton.discard();

        final Mob witch =
                DungeonGameTestSuite.spawnFromSpawner(
                        level, spawner, "minecraft:witch", tier, null);
        toArena(witch, arena);
        witch.setTarget(target);
        final RangedAttackGoal potions = goal(witch, RangedAttackGoal.class);
        helper.assertTrue(potions.canUse(), at + "witch must take its target");
        setField(potions, RangedAttackGoal.class, "attackTime", 1);
        potions.tick();
        final int potionWait = (int) field(potions, RangedAttackGoal.class, "attackTime");
        helper.assertTrue(
                potionWait == intervals.getOrDefault(60, 60),
                "A %switch waits %d ticks after a throw, got %d"
                        .formatted(at, intervals.getOrDefault(60, 60), potionWait));
        witch.discard();

        final Mob blaze =
                DungeonGameTestSuite.spawnFromSpawner(
                        level, spawner, "minecraft:blaze", tier, null);
        toArena(blaze, arena);
        blaze.setTarget(target);
        final Class<?> volleyClass = blazeAttackGoal();
        final Goal volleys = (Goal) goal(blaze, volleyClass);
        setField(volleys, volleyClass, "attackStep", 4);
        setField(volleys, volleyClass, "attackTime", 1);
        volleys.tick();
        final int rest = (int) field(volleys, volleyClass, "attackTime");
        setField(volleys, volleyClass, "attackTime", 1);
        volleys.tick();
        final int warmUp = (int) field(volleys, volleyClass, "attackTime");
        helper.assertTrue(
                rest == intervals.getOrDefault(100, 100)
                        && warmUp == intervals.getOrDefault(60, 60),
                "A %sblaze rests %d ticks after a volley and warms up %d, got %d and %d"
                        .formatted(
                                at,
                                intervals.getOrDefault(100, 100),
                                intervals.getOrDefault(60, 60),
                                rest,
                                warmUp));
        blaze.discard();

        final Mob brute =
                DungeonGameTestSuite.spawnFromSpawner(
                        level, spawner, "minecraft:piglin_brute", tier, null);
        toArena(brute, arena.offset(3, 0, 0));
        final Brain<?> brain = brute.getBrain();
        brain.eraseMemory(MemoryModuleType.ATTACK_COOLING_DOWN);
        brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
        brain.setMemory(
                MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES,
                new NearestVisibleLivingEntities(level, brute, List.of(target)));
        helper.assertTrue(
                MeleeAttack.<Mob>create(20).tryStart(level, brute, level.getGameTime()),
                at + "piglin brute must swing at a target beside it");
        final long cooldown = brain.getTimeUntilExpiry(MemoryModuleType.ATTACK_COOLING_DOWN);
        helper.assertTrue(
                cooldown == intervals.getOrDefault(20, 20),
                "A %spiglin brute waits %d ticks after a swing, got %d"
                        .formatted(at, intervals.getOrDefault(20, 20), cooldown));
        brute.discard();

        for (final Entity left : level.getEntities((Entity) null, new AABB(arena).inflate(6.0))) {
            if (!(left instanceof ServerPlayer)) {
                left.discard();
            }
        }
    }

    /**
     * Strength's level is a fifth of the tier: none at 4, I up to tier 9, II at 10, IV at 20 and X
     * at 50. A tier-20 zombie that rolls its family's effect gets Strength IV.
     */
    private static void deepStrength(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner) {
        final int[][] levels = {{4, 0}, {5, 1}, {9, 1}, {10, 2}, {14, 2}, {20, 4}, {50, 10}};
        for (final int[] row : levels) {
            helper.assertTrue(
                    DungeonMobEffects.strengthLevel(row[0]) == row[1],
                    "A tier %d mob's Strength level is %d, got %d"
                            .formatted(row[0], row[1], DungeonMobEffects.strengthLevel(row[0])));
        }
        // A spawner that names no theme rolls no elites; every tier-20 mob of a theme is one.
        int strong = 0;
        int wrongLevel = 0;
        for (int index = 0; index < 40; index++) {
            final Mob zombie =
                    DungeonGameTestSuite.spawnFromSpawner(
                            level, spawner, "minecraft:zombie", 20, null);
            final MobEffectInstance strength = zombie.getEffect(MobEffects.STRENGTH);
            if (strength != null) {
                strong++;
                if (strength.getAmplifier() != 3) {
                    wrongLevel++;
                }
            }
            zombie.discard();
        }
        helper.assertTrue(
                strong > 0 && wrongLevel == 0,
                "Tier 20 zombies with Strength must have Strength IV: %d of %d had another level"
                        .formatted(wrongLevel, strong));
    }

    /** A 5x5 stone floor at {@code center} with four blocks of air above it, out of any room. */
    private static @NotNull BlockPos openFloor(
            final @NotNull ServerLevel level, final @NotNull BlockPos center) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(center.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 1; y <= 4; y++) {
                    level.setBlock(center.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        return center.above();
    }

    /** Puts {@code mob} on the open floor, two blocks west of its middle. */
    private static void toArena(final @NotNull Mob mob, final @NotNull BlockPos arena) {
        mob.snapTo(arena.getX() - 1.5, arena.getY(), arena.getZ() + 0.5, 0.0F, 0.0F);
        // A ground mob only paths from the ground (GroundPathNavigation.java:34-35), and a moved
        // mob counts as airborne until it next ticks.
        mob.setOnGround(true);
    }

    /** A cow with no AI at {@code pos}, for a mob to aim at. */
    private static @NotNull Cow stillCow(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        cow.setNoAi(true);
        level.addFreshEntity(cow);
        return cow;
    }

    private static double markOf(
            final @NotNull Mob mob,
            final @NotNull Holder<Attribute> attribute,
            final @NotNull Identifier id) {
        final AttributeInstance instance = mob.getAttribute(attribute);
        final AttributeModifier modifier = instance == null ? null : instance.getModifier(id);
        return modifier == null ? 0.0 : modifier.amount();
    }

    private static void assertClose(
            final @NotNull GameTestHelper helper,
            final double actual,
            final double expected,
            final @NotNull String what) {
        helper.assertTrue(
                Math.abs(actual - expected) < 1.0E-4,
                "%s must be %s, got %s".formatted(what, expected, actual));
    }

    /** The goal of {@code type} in {@code mob}'s goal selector. */
    private static <G> @NotNull G goal(final @NotNull Mob mob, final @NotNull Class<G> type) {
        final GoalSelector goals = (GoalSelector) field(mob, Mob.class, "goalSelector");
        for (final WrappedGoal wrapped : goals.getAvailableGoals()) {
            if (type.isInstance(wrapped.getGoal())) {
                return type.cast(wrapped.getGoal());
            }
        }
        throw new IllegalStateException(mob.getType() + " has no " + type.getSimpleName());
    }

    private static @NotNull Class<?> blazeAttackGoal() {
        try {
            return Class.forName("net.minecraft.world.entity.monster.Blaze$BlazeAttackGoal");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    // 26.3's names are vanilla's own at run time, so the tests read a goal's private state by
    // name rather than through accessors the mod itself would never use.
    private static @Nullable Object field(
            final @NotNull Object owner, final @NotNull Class<?> type, final @NotNull String name) {
        try {
            final Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setField(
            final @NotNull Object owner,
            final @NotNull Class<?> type,
            final @NotNull String name,
            final @Nullable Object value) {
        try {
            final Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            field.set(owner, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static @Nullable Object call(
            final @NotNull Object owner, final @NotNull Class<?> type, final @NotNull String name) {
        try {
            final Method method = type.getDeclaredMethod(name);
            method.setAccessible(true);
            return method.invoke(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * A tier-8 boss chest has no table of its own: it rolls tier 5's boss table with the relic and
     * the Victor's Feast made for tier 8 (DESIGN.md 3.1). The relic is a strength-6 one (5 + (8 -
     * 5) / 2) where tier 5's is strength 5, so its enchantments and bonuses are higher; the feast's
     * buffs last 30 + 15 * 8 = 150 s (tier 5: 105 s). Every other stack, and the slot each stack
     * lands in, is tier 5's roll of the same seed.
     */
    public static void deepTierBossChestsRollStrongerRelicsAndLongerFeasts(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos fivePos = helper.absolutePos(new BlockPos(1, 1, 1));
        final BlockPos eightPos = helper.absolutePos(new BlockPos(3, 1, 1));
        int relics = 0;
        int feasts = 0;
        for (long seed = 1; seed <= 16; seed++) {
            final List<ItemStack> five =
                    rollChest(level, fivePos, "boss_room/cobblestone/tier_5", seed);
            final List<ItemStack> eight =
                    rollChest(level, eightPos, "boss_room/cobblestone/tier_8", seed);
            for (int slot = 0; slot < five.size(); slot++) {
                final ItemStack top = five.get(slot);
                final ItemStack deep = eight.get(slot);
                final String where =
                        "seed %d slot %d: tier 5 %s, tier 8 %s".formatted(seed, slot, top, deep);
                if (relicBonusTotal(top) > 0) {
                    relics++;
                    helper.assertTrue(
                            deep.is(top.getItem())
                                    && enchantmentTotal(deep) > enchantmentTotal(top)
                                    && relicBonusTotal(deep) > relicBonusTotal(top),
                            "A tier 8 relic must be the same relic, stronger: " + where);
                } else if (top.has(DataComponents.CONSUMABLE) && top.is(Items.GOLDEN_CARROT)) {
                    feasts++;
                    helper.assertTrue(
                            strengthTicks(top) == 20 * (30 + 15 * 5)
                                    && strengthTicks(deep) == 20 * (30 + 15 * 8)
                                    && deep.getCount() == top.getCount(),
                            "A tier 8 feast's buffs last 150 s where tier 5's last 105 s: "
                                    + where);
                } else {
                    helper.assertTrue(
                            ItemStack.matches(top, deep),
                            "A tier 8 boss chest must hold tier 5's roll: " + where);
                }
            }
        }
        helper.assertTrue(
                relics > 0 && feasts > 0,
                "16 seeds must roll a relic and a feast, got %d and %d".formatted(relics, feasts));
        helper.succeed();
    }

    /**
     * The stacks a chest at {@code pos} rolls from ProceduralDungeon's {@code path}, slot by slot.
     */
    private static @NotNull List<ItemStack> rollChest(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull String path,
            final long seed) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
            throw new IllegalStateException("No chest at " + pos);
        }
        chest.clearContent();
        chest.setLootTable(
                ResourceKey.create(Registries.LOOT_TABLE, ProceduralDungeon.of(path)), seed);
        chest.unpackLootTable(null);
        final List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            stacks.add(chest.getItem(slot).copy());
        }
        return stacks;
    }

    /**
     * The total size of a relic's own bonuses (attribute modifiers whose id names a relic), or 0. A
     * size, since some affixes grow by shrinking a multiplier (fall damage, burning time).
     */
    private static double relicBonusTotal(final @NotNull ItemStack stack) {
        double total = 0;
        for (final ItemAttributeModifiers.Entry entry :
                stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                        .modifiers()) {
            final Identifier id = entry.modifier().id();
            if (id.getNamespace().equals(ProceduralDungeon.MOD_ID)
                    && id.getPath().startsWith("relic/")) {
                total += Math.abs(entry.modifier().amount());
            }
        }
        return total;
    }

    private static int enchantmentTotal(final @NotNull ItemStack stack) {
        final ItemEnchantments enchantments =
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        int total = 0;
        for (final Holder<Enchantment> enchantment : enchantments.keySet()) {
            total += enchantments.getLevel(enchantment);
        }
        return total;
    }

    /** How many ticks of Strength eating {@code stack} gives, or 0. */
    private static int strengthTicks(final @NotNull ItemStack stack) {
        final Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable == null) {
            return 0;
        }
        for (final ConsumeEffect effect : consumable.onConsumeEffects()) {
            if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
                for (final MobEffectInstance instance : apply.effects()) {
                    if (instance.getEffect().equals(MobEffects.STRENGTH)) {
                        return instance.getDuration();
                    }
                }
            }
        }
        return 0;
    }

    /**
     * A tier-10 spawner's undead wear 7 armour and move 20% faster (tier 5: 2 and 6%), have half
     * again their health and hit half again as hard, about one in six of them is an elite (tier 5:
     * one in twelve) and about 35% of the plain ones spawn with Strength II.
     */
    public static void deepTierSpawnerMobsKeepGrowingPastTierFive(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = DungeonGameTestSuite.darkSpawnerRoom(level, helper);
        final ServerPlayer player =
                DungeonGameTestSuite.joinMockPlayer(helper, spawner.offset(1, 0, 0));
        DungeonGameTestSuite.whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    spawnerMobs(helper, level, spawner);
                    DungeonGameTestSuite.leaveMockPlayers(helper, player);
                    helper.succeed();
                });
    }

    /**
     * {@code mob} without the gear its spawner gave it: vanilla may enchant that gear, and
     * Protection and Fire Protection cut a hit after armour
     * (CombatRules.getDamageAfterMagicAbsorb), which would blur the share armour alone leaves.
     */
    private static @NotNull Mob bare(final @NotNull Mob mob) {
        for (final EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                mob.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        return mob;
    }

    private static void spawnerMobs(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner) {
        final EnumDungeonTheme theme = EnumDungeonTheme.find("cobblestone").orElseThrow();
        final Mob five = plainZombie(level, spawner, 5);
        assertMark(helper, five, Attributes.ARMOR, ARMOUR, 2.0, "tier 5 armour");
        assertMark(helper, five, Attributes.MOVEMENT_SPEED, SPEED, 0.06, "tier 5 speed");
        assertMark(
                helper,
                five,
                Attributes.MAX_HEALTH,
                HEALTH,
                DungeonMobEffects.healthFor(5),
                "tier 5 health");
        final float fiveHits = hitOnACow(level, spawner, five);

        final Mob ten = plainZombie(level, spawner, 10);
        assertMark(helper, ten, Attributes.ARMOR, ARMOUR, 7.0, "tier 10 armour");
        assertClose(helper, markOf(ten, Attributes.MOVEMENT_SPEED, SPEED), 0.20, "tier 10 speed");
        assertMark(
                helper,
                ten,
                Attributes.MAX_HEALTH,
                HEALTH,
                DungeonMobEffects.healthFor(10),
                "tier 10 health");
        helper.assertTrue(
                ten.getHealth() == ten.getMaxHealth(),
                "A tier 10 mob spawns at its full, raised health: "
                        + ten.getHealth()
                        + " of "
                        + ten.getMaxHealth());
        helper.assertTrue(
                DungeonMobEffects.tierOf(ten) == 10,
                "A tier 10 mob carries its tier, got " + DungeonMobEffects.tierOf(ten));
        final float tenHits = hitOnACow(level, spawner, ten);
        helper.assertTrue(
                Math.abs(fiveHits - 4.0F * (float) DungeonMobEffects.strengthShare(5)) < 1.0E-3F
                        && Math.abs(tenHits - 4.0F * (float) DungeonMobEffects.strengthShare(10))
                                < 1.0E-3F,
                "A 4-damage hit must deal 4.64 at tier 5 and 6.64 at tier 10, dealt %s and %s"
                        .formatted(fiveHits, tenHits));

        // Vanilla's armour stops reducing a hit at 20 points (CombatRules.java:10,20). Past the
        // built tiers the armour a mob asks for keeps reducing the hits armour reduces
        // (DungeonMobEffects.armourShare), and never a hit that bypasses armour
        // (LivingEntity.java:1907-1910): magic, fire and a fall take their full share.
        final Mob armoured =
                DungeonGameTestSuite.spawnFromSpawner(level, spawner, "minecraft:zombie", 40, null);
        assertMark(
                helper,
                armoured,
                Attributes.ARMOR,
                ARMOUR,
                DungeonMobEffects.armourFor(40),
                "tier 40 armour mark");
        armoured.discard();
        final Cow hitter = stillCow(level, spawner.offset(0, 8, 0));
        for (final DamageSource bypassing :
                List.of(
                        level.damageSources().magic(),
                        level.damageSources().onFire(),
                        level.damageSources().fall())) {
            final Mob deep =
                    bare(
                            DungeonGameTestSuite.spawnFromSpawner(
                                    level, spawner, "minecraft:zombie", 40, null));
            final float lost = lost(level, deep, bypassing, 10.0F);
            helper.assertTrue(
                    Math.abs(lost - 10.0F) < 1.0E-3F,
                    "A tier 40 zombie must take all 10 of a %s hit, took %s"
                            .formatted(bypassing.getMsgId(), lost));
            deep.discard();
        }
        final Mob deep =
                bare(
                        DungeonGameTestSuite.spawnFromSpawner(
                                level, spawner, "minecraft:zombie", 40, null));
        final double asked = askedArmour(deep);
        final double toughness = deep.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        final double real =
                Math.max(
                        asked - 10.0 / (2.0 + toughness / 4.0),
                        asked * CombatRules.MIN_ARMOR_RATIO);
        // Past 20 points the share left falls as 1/(armour - 15): at 20 it is vanilla's 1/5 and
        // falls by vanilla's 1/25 a point, and it never reaches 0.
        final double share = 1.0 / (real - 15.0);
        final float melee = lost(level, deep, level.damageSources().mobAttack(hitter), 10.0F);
        helper.assertTrue(
                real > CombatRules.MAX_ARMOR
                        && Math.abs(melee - 10.0 * share) < 1.0E-3
                        && melee < 10.0F * (1.0F - CombatRules.MAX_ARMOR / 25.0F),
                "A tier 40 zombie with %s armour (%s counted) must take %s of a 10 hit, less than"
                                .formatted(asked, real, 10.0 * share)
                        + " vanilla's 2; took "
                        + melee);
        deep.discard();

        // Tiers 1-5 keep vanilla's armour exactly, even with more than 20 points.
        final Mob fifth =
                bare(
                        DungeonGameTestSuite.spawnFromSpawner(
                                level, spawner, "minecraft:zombie", 5, null));
        fifth.getAttribute(Attributes.ARMOR)
                .addOrReplacePermanentModifier(
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(
                                        "procedural_dungeon", "test_armour"),
                                24.0,
                                AttributeModifier.Operation.ADD_VALUE));
        final DamageSource bite = level.damageSources().mobAttack(hitter);
        final float vanilla =
                CombatRules.getDamageAfterAbsorb(
                        fifth,
                        4.0F,
                        bite,
                        fifth.getArmorValue(),
                        (float) fifth.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        final float taken = lost(level, fifth, bite, 4.0F);
        helper.assertTrue(
                fifth.getArmorValue() > CombatRules.MAX_ARMOR
                        && Math.abs(taken - vanilla) < 1.0E-4F,
                "A tier 5 zombie with %s armour must take vanilla's %s of a 4 hit, took %s"
                        .formatted(fifth.getArmorValue(), vanilla, taken));
        fifth.discard();

        // However much armour a deep mob asks for, a hit still hurts it.
        final Mob thousand =
                DungeonGameTestSuite.spawnFromSpawner(
                        level, spawner, "minecraft:zombie", 1000, null);
        final float hurt = lost(level, thousand, level.damageSources().mobAttack(hitter), 10.0F);
        helper.assertTrue(
                hurt > 0.0F, "A tier 1000 zombie must still lose health to a 10 hit, lost " + hurt);
        thousand.discard();
        hitter.discard();

        final int zombies = 480;
        int elites = 0;
        int plain = 0;
        int strong = 0;
        int wrongLevel = 0;
        for (int index = 0; index < zombies; index++) {
            final Mob zombie =
                    DungeonGameTestSuite.spawnFromSpawner(
                            level, spawner, "minecraft:zombie", 10, theme);
            if (DungeonMobEffects.elite(zombie)) {
                elites++;
                continue;
            }
            plain++;
            final MobEffectInstance strength = zombie.getEffect(MobEffects.STRENGTH);
            if (strength != null) {
                strong++;
                if (strength.getAmplifier() != 1) {
                    wrongLevel++;
                }
            }
        }
        // Expected 80 elites (1 in 6) and 35% of about 400 plain zombies, 140; tier 5's rates would
        // give 40 and 40.
        helper.assertTrue(
                elites >= 55 && elites <= 110,
                "About one tier 10 mob in six must be an elite, found %d of %d"
                        .formatted(elites, zombies));
        helper.assertTrue(
                strong >= plain * 0.25 && strong <= plain * 0.45,
                "About 35%% of plain tier 10 zombies must spawn with Strength, found %d of %d"
                        .formatted(strong, plain));
        helper.assertTrue(
                wrongLevel == 0,
                wrongLevel + " tier 10 zombies spawned with Strength other than II");
    }

    /**
     * The per-tier numbers that are not a mob's body: spawner delays shorten by 5% of tier 5's a
     * tier, to 68/135 ticks at tier 10 and none from tier 25, while the reach a spawner needs keeps
     * growing and its counts stop at {@link EnumDungeonTier#MOB_BUDGET_TIER} (MobBudgetGameTests);
     * a champion's cooldown loses 5 ticks a tier down to none; a puzzle wave keeps one Strength
     * level a tier; the veteran and heavyweight weigh more; armour keeps rising; and a guardian
     * hits one more per tier and still enrages.
     */
    public static void deepTierNumbersKeepGrowingPastTierFive(
            final @NotNull GameTestHelper helper) {
        final EnumDungeonTheme theme = EnumDungeonTheme.find("cobblestone").orElseThrow();
        final CompoundTag five = DungeonSpawners.spawnerTag(theme, 5, 1, RandomSource.create(47L));
        final int[][] delays = {
            {6, 86, 171}, {10, 68, 135}, {15, 45, 90}, {20, 23, 45}, {40, 0, 0}
        };
        for (final int[] row : delays) {
            final CompoundTag deep =
                    DungeonSpawners.spawnerTag(theme, row[0], 1, RandomSource.create(47L));
            helper.assertTrue(
                    deep.getIntOr("MinSpawnDelay", -1) == row[1]
                            && deep.getIntOr("MaxSpawnDelay", -1) == row[2],
                    "A tier %d spawner waits %d-%d ticks, got %d-%d"
                            .formatted(
                                    row[0],
                                    row[1],
                                    row[2],
                                    deep.getIntOr("MinSpawnDelay", -1),
                                    deep.getIntOr("MaxSpawnDelay", -1)));
            // The counts and the spawn range stop at the budget tier (MobBudgetGameTests); the
            // reach and the delays keep growing, so a deep floor's spawners are not left waiting
            // longer or reaching less far.
            final int steps = Math.min(row[0], EnumDungeonTier.MOB_BUDGET_TIER) - 5;
            final int[][] grown = {
                {five.getIntOr("SpawnCount", -1) + steps, deep.getIntOr("SpawnCount", -2)},
                {
                    five.getIntOr("MaxNearbyEntities", -1) + 2 * steps,
                    deep.getIntOr("MaxNearbyEntities", -2)
                },
                {
                    five.getIntOr("RequiredPlayerRange", -1) + 4 * (row[0] - 5),
                    deep.getIntOr("RequiredPlayerRange", -2)
                },
                {five.getIntOr("SpawnRange", -1) + steps, deep.getIntOr("SpawnRange", -2)}
            };
            for (final int[] pair : grown) {
                helper.assertTrue(
                        pair[0] == pair[1],
                        "A tier %d spawner's counts follow the budget and its ranges grow: %s"
                                .formatted(row[0], deep));
            }
        }

        final int[][] cooldowns = {{5, 60}, {6, 55}, {10, 35}, {13, 20}, {17, 0}, {50, 0}};
        for (final int[] row : cooldowns) {
            helper.assertTrue(
                    DungeonChampions.cooldownFor(row[0]) == row[1],
                    "A tier %d champion waits %d ticks, got %d"
                            .formatted(row[0], row[1], DungeonChampions.cooldownFor(row[0])));
        }

        // A wave mob's Strength follows the tier over 5 like every other mob's (Thomas, 16 Nov
        // 2026: I at tier 5, II at 10, III at 15): none at tier 4. The wave's own size stops at the
        // budget tier (MobBudgetGameTests).
        for (final int tier : new int[] {4, 5, 10, 15, 30}) {
            final int sized = 2 * Math.min(tier, EnumDungeonTier.MOB_BUDGET_TIER);
            helper.assertTrue(
                    PuzzleWrongAnswers.waveSize(tier) == sized
                            && PuzzleWrongAnswers.maxLive(tier) == 2 * sized
                            && PuzzleWrongAnswers.strength(tier) == tier / 5,
                    "A tier %d wave is %d mobs, %d live, Strength %d; got %d, %d, %d"
                            .formatted(
                                    tier,
                                    sized,
                                    2 * sized,
                                    tier / 5,
                                    PuzzleWrongAnswers.waveSize(tier),
                                    PuzzleWrongAnswers.maxLive(tier),
                                    PuzzleWrongAnswers.strength(tier)));
        }

        // A vex lives a quarter of vanilla's life longer for each tier above 3, with no top.
        helper.assertTrue(
                DungeonMobEffects.vexLifeFor(600, 5) == 900
                        && DungeonMobEffects.vexLifeFor(600, 10) == 1650
                        && DungeonMobEffects.vexLifeFor(600, 50) == 7650,
                "A vex of 600 ticks lives 900 at tier 5, 1650 at 10, 7650 at 50; got %d, %d, %d"
                        .formatted(
                                DungeonMobEffects.vexLifeFor(600, 5),
                                DungeonMobEffects.vexLifeFor(600, 10),
                                DungeonMobEffects.vexLifeFor(600, 50)));

        final Map<String, Integer> poolFive = weights(DungeonMobTiers.pool(theme, 5));
        final Map<String, Integer> poolSix = weights(DungeonMobTiers.pool(theme, 6));
        final Map<String, Integer> poolEight = weights(DungeonMobTiers.pool(theme, 8));
        final String veteran = "minecraft:" + DungeonMobTiers.veteran(theme);
        final String heavyweight = "minecraft:" + DungeonMobTiers.heavyweight(theme);
        helper.assertTrue(
                poolSix.get(veteran) == poolFive.get(veteran) + 1
                        && poolSix.get(heavyweight) == poolFive.get(heavyweight) + 1
                        && poolEight.get(veteran) == poolFive.get(veteran) + 1
                        && poolEight.get(heavyweight) == poolFive.get(heavyweight) + 2,
                ("The veteran weighs 3 from tier 6 and the heavyweight 2, then 3 from tier 8: %s,"
                                + " %s, %s")
                        .formatted(poolFive, poolSix, poolEight));

        helper.assertTrue(
                DungeonMobEffects.armourFor(20) == 17.0
                        && Math.abs(DungeonMobEffects.speedFor(20) - 0.48) < 1.0E-4,
                "A tier 20 undead wears 17 armour and moves 48%% faster, got %s and %s"
                        .formatted(
                                DungeonMobEffects.armourFor(20), DungeonMobEffects.speedFor(20)));

        final ServerLevel level = helper.getLevel();
        final BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        final Mob bossFive =
                EnumDungeonGuardian.BOSS.spawn(level, at, Rotation.NONE, 5).orElseThrow();
        final Mob bossTen =
                EnumDungeonGuardian.BOSS.spawn(level, at, Rotation.NONE, 10).orElseThrow();
        final double attackFive = bossFive.getAttributeValue(Attributes.ATTACK_DAMAGE);
        final double attackTen = bossTen.getAttributeValue(Attributes.ATTACK_DAMAGE);
        helper.assertTrue(
                Math.abs(attackTen - attackFive - 5.0) < 1.0E-6,
                "A tier 10 boss hits 5 harder than a tier 5 one: %s and %s"
                        .formatted(attackFive, attackTen));
        final double enragedFive = enrageBonus(bossFive);
        final double enragedTen = enrageBonus(bossTen);
        helper.assertTrue(
                enragedFive > 0.0 && Math.abs(enragedTen - enragedFive) < 1.0E-6,
                "A tier 10 boss enrages as much as a tier 5 one: %s and %s"
                        .formatted(enragedFive, enragedTen));
        bossFive.discard();
        bossTen.discard();

        // Past tier 5 a spawner's area cap keeps tier 4's step to tier 5 each tier: tier 8's is
        // tier 5's and 3 steps more, so a tier 8 spawner waits where tier 5's would and tier 50's
        // still spawns.
        final BlockPos capAt = helper.absolutePos(new BlockPos(1, 2, 1));
        final int capFive =
                EnumDungeonTier.values()[ProceduralDungeonApi.MAX_BUILT_TIER - 1].spawnerAreaMobCap;
        final int step =
                capFive
                        - EnumDungeonTier.values()[ProceduralDungeonApi.MAX_BUILT_TIER - 2]
                                .spawnerAreaMobCap;
        final int cap = capFive + 3 * step;
        helper.assertTrue(step > 0, "Tier 5's area cap is above tier 4's");
        final List<Mob> filler = new ArrayList<>();
        while (DungeonSpawnerCaps.monstersWithin(level, capAt, DungeonSpawnerCaps.AREA_RADIUS)
                < cap - 1) {
            filler.add(stillZombie(level, capAt));
        }
        helper.assertTrue(
                DungeonSpawnerCaps.atAreaCap(level, capAt, 5, 1)
                        && !DungeonSpawnerCaps.atAreaCap(level, capAt, 8, 1),
                "One below tier 8's cap of %d: a tier 5 spawner waits, a tier 8 one spawns"
                        .formatted(cap));
        filler.add(stillZombie(level, capAt));
        helper.assertTrue(
                DungeonSpawnerCaps.atAreaCap(level, capAt, 8, 1)
                        && !DungeonSpawnerCaps.atAreaCap(level, capAt, 50, 1),
                "At tier 8's cap of %d: a tier 8 spawner waits, a tier 50 one spawns"
                        .formatted(cap));
        filler.forEach(Mob::discard);

        // Vanilla stops max health at 1024 (Attributes.java:68-70). Scaled as Skyport Minigames
        // scales floor 8's guardians (x2.75), a tier-10 boss asks for 1,265 health and a tier-20
        // one for 2,365: both read 1,024, and each loses health in that proportion, so the
        // tier-20 one takes 2365 / 1265 times the hits.
        final float lostTen = bossHealthLost(helper, level, at, 10, 2.75);
        final float lostTwenty = bossHealthLost(helper, level, at, 20, 2.75);
        final double wanted =
                EnumDungeonGuardian.BOSS.maxHealth(20) / EnumDungeonGuardian.BOSS.maxHealth(10);
        helper.assertTrue(
                Math.abs(lostTen / lostTwenty - wanted) < 0.01 * wanted,
                ("A tier 20 boss must lose %s times less health to a hit than a tier 10 one, lost"
                                + " %s and %s")
                        .formatted(wanted, lostTwenty, lostTen));
        helper.succeed();
    }

    /** A zombie with no AI at {@code pos}, which counts towards a spawner's area cap. */
    private static @NotNull Mob stillZombie(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final Mob zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        zombie.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        zombie.setNoAi(true);
        level.addFreshEntity(zombie);
        return zombie;
    }

    /**
     * The health a fresh tier-{@code tier} boss, its health scaled by {@code scale} as {@code
     * BuildOptions#guardianHealthScale} scales it, loses to a 20-damage hit. Its maximum health
     * must stay at vanilla's 1024.
     */
    private static float bossHealthLost(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos at,
            final int tier,
            final double scale) {
        final Mob boss =
                EnumDungeonGuardian.BOSS.spawn(level, at, Rotation.NONE, tier).orElseThrow();
        final AttributeInstance health = boss.getAttribute(Attributes.MAX_HEALTH);
        health.setBaseValue(health.getBaseValue() * scale);
        boss.setHealth(boss.getMaxHealth());
        helper.assertTrue(
                boss.getMaxHealth() == 1024.0F && boss.getHealth() == 1024.0F,
                "A tier %d boss reads vanilla's 1024 health at most, got %s of %s"
                        .formatted(tier, boss.getHealth(), boss.getMaxHealth()));
        boss.hurtServer(level, level.damageSources().generic(), 20.0F);
        final float lost = 1024.0F - boss.getHealth();
        boss.discard();
        helper.assertTrue(lost > 0.0F, "A tier %d boss must take the hit".formatted(tier));
        return lost;
    }

    /**
     * A spawner mob of {@code tier} that is not an elite: one from a spawner that names no theme,
     * which rolls none (from tier 15 every themed mob is one).
     */
    private static @NotNull Mob plainZombie(
            final @NotNull ServerLevel level, final @NotNull BlockPos spawner, final int tier) {
        return DungeonGameTestSuite.spawnFromSpawner(
                level, spawner, "minecraft:zombie", tier, null);
    }

    private static void assertMark(
            final @NotNull GameTestHelper helper,
            final @NotNull Mob mob,
            final @NotNull Holder<Attribute> attribute,
            final @NotNull Identifier id,
            final double expected,
            final @NotNull String what) {
        final AttributeInstance instance = mob.getAttribute(attribute);
        final AttributeModifier modifier = instance == null ? null : instance.getModifier(id);
        final double amount = modifier == null ? 0.0 : modifier.amount();
        helper.assertTrue(
                Math.abs(amount - expected) < 1.0E-6,
                "%s must be %s, got %s".formatted(what, expected, amount));
    }

    /**
     * The health a fresh cow, given 1,000 health so no hit kills it, loses to a 4-damage hit from
     * {@code attacker}.
     */
    private static float hitOnACow(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull Mob attacker) {
        final Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.snapTo(spawner.getX() + 0.5, spawner.getY() + 8, spawner.getZ() + 0.5, 0.0F, 0.0F);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        cow.setHealth(cow.getMaxHealth());
        level.addFreshEntity(cow);
        final float before = cow.getHealth();
        cow.hurtServer(level, level.damageSources().mobAttack(attacker), 4.0F);
        final float dealt = before - cow.getHealth();
        cow.discard();
        return dealt;
    }

    /** The health {@code mob} loses to a fresh {@code damage} hit of {@code source}. */
    private static float lost(
            final @NotNull ServerLevel level,
            final @NotNull Mob mob,
            final @NotNull DamageSource source,
            final float damage) {
        final float before = mob.getHealth();
        mob.hurtServer(level, source, damage);
        return before - mob.getHealth();
    }

    /** The armour {@code mob}'s attribute asks for, before vanilla's range clamps it. */
    private static double askedArmour(final @NotNull Mob mob) {
        final AttributeInstance armour = mob.getAttribute(Attributes.ARMOR);
        double asked = armour.getBaseValue();
        for (final AttributeModifier modifier : armour.getModifiers()) {
            asked += modifier.amount();
        }
        return asked;
    }

    /** The attack damage {@code guardian}'s enrage adds once it is at 40% of its health. */
    private static double enrageBonus(final @NotNull Mob guardian) {
        guardian.setHealth(guardian.getMaxHealth() * 0.4F);
        GuardianCombat.updateEnrage(guardian);
        final AttributeModifier modifier =
                guardian.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(ENRAGE_DAMAGE);
        return modifier == null ? 0.0 : modifier.amount();
    }

    private static @NotNull Map<String, Integer> weights(
            final @NotNull List<EnumDungeonTheme.WeightedEntitySpec> pool) {
        final Map<String, Integer> weights = new HashMap<>();
        for (final EnumDungeonTheme.WeightedEntitySpec mob : pool) {
            weights.merge(mob.entity(), mob.weight(), Integer::sum);
        }
        return weights;
    }
}
