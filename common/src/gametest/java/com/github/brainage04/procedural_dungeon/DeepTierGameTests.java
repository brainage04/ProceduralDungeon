package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonChampions;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobTiers;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import com.github.brainage04.procedural_dungeon.guardian.DungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import com.github.brainage04.procedural_dungeon.lock.PuzzleWrongAnswers;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.block.Rotation;

/**
 * Tiers past 5 (Dungeon Crawl's deep floors, A-1047): the mobs, champions, spawners, puzzle waves
 * and guardians keep getting harder with no top tier, on the curves of
 * ~/agent-work/DcTierScale/DESIGN.md section 3.2 and Thomas's +10% health and damage per tier (15
 * Nov 2026). Tiers 1-5 stay as {@link TierPinGameTests} pins them.
 */
public final class DeepTierGameTests {
    private static final Identifier ARMOUR = ProceduralDungeon.of("dungeon_armour");
    private static final Identifier SPEED = ProceduralDungeon.of("dungeon_speed");
    private static final Identifier HEALTH = ProceduralDungeon.of("dungeon_health");
    private static final Identifier ENRAGE_DAMAGE = ProceduralDungeon.of("guardian_enrage_damage");

    private DeepTierGameTests() {}

    public static List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_spawner_mobs_keep_growing_past_tier_five",
                        DeepTierGameTests::deepTierSpawnerMobsKeepGrowingPastTierFive),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_numbers_keep_growing_past_tier_five",
                        DeepTierGameTests::deepTierNumbersKeepGrowingPastTierFive));
    }

    /**
     * A tier-10 spawner's undead wear 7 armour and move 12% faster (tier 5: 2 and 6%), have half
     * again their health and hit half again as hard, about one in six of them is an elite (tier 5:
     * one in twelve) and about 35% of the plain ones spawn with Strength II.
     */
    public static void deepTierSpawnerMobsKeepGrowingPastTierFive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spawner = DungeonGameTestSuite.darkSpawnerRoom(level, helper);
        ServerPlayer player = DungeonGameTestSuite.joinMockPlayer(helper, spawner.offset(1, 0, 0));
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

    private static void spawnerMobs(GameTestHelper helper, ServerLevel level, BlockPos spawner) {
        DungeonTheme theme = DungeonTheme.find("cobblestone").orElseThrow();
        Mob five = plainZombie(level, spawner, 5, theme);
        assertMark(helper, five, Attributes.ARMOR, ARMOUR, 2.0, "tier 5 armour");
        assertMark(helper, five, Attributes.MOVEMENT_SPEED, SPEED, 0.06, "tier 5 speed");
        assertMark(helper, five, Attributes.MAX_HEALTH, HEALTH, 0.0, "tier 5 health");
        float fiveHits = hitOnACow(level, spawner, five);

        Mob ten = plainZombie(level, spawner, 10, theme);
        assertMark(helper, ten, Attributes.ARMOR, ARMOUR, 7.0, "tier 10 armour");
        assertMark(helper, ten, Attributes.MOVEMENT_SPEED, SPEED, 0.12, "tier 10 speed");
        assertMark(helper, ten, Attributes.MAX_HEALTH, HEALTH, 0.5, "tier 10 health");
        helper.assertTrue(
                ten.getHealth() == ten.getMaxHealth(),
                "A tier 10 mob spawns at its full, raised health: "
                        + ten.getHealth()
                        + " of "
                        + ten.getMaxHealth());
        helper.assertTrue(
                DungeonMobEffects.tierOf(ten) == 10,
                "A tier 10 mob carries its tier, got " + DungeonMobEffects.tierOf(ten));
        float tenHits = hitOnACow(level, spawner, ten);
        helper.assertTrue(
                Math.abs(fiveHits - 4.0F) < 1.0E-3F && Math.abs(tenHits - 6.0F) < 1.0E-3F,
                "A 4-damage hit must deal 4 at tier 5 and 6 at tier 10, dealt %s and %s"
                        .formatted(fiveHits, tenHits));

        int zombies = 480;
        int elites = 0;
        int plain = 0;
        int strong = 0;
        int wrongLevel = 0;
        for (int index = 0; index < zombies; index++) {
            Mob zombie =
                    DungeonGameTestSuite.spawnFromSpawner(
                            level, spawner, "minecraft:zombie", 10, theme);
            if (DungeonMobEffects.elite(zombie)) {
                elites++;
                continue;
            }
            plain++;
            MobEffectInstance strength = zombie.getEffect(MobEffects.STRENGTH);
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
     * The per-tier numbers that are not a mob's body: spawner delays shorten to 75/150 ticks at
     * tier 10 and stop at 50/100 while the spawn count and caps stay tier 5's, a champion's
     * cooldown loses 5 ticks a tier down to its wind-up, a puzzle wave stays at tier 5's size and
     * Strength III, the veteran and heavyweight weigh more, armour keeps rising, and a guardian
     * hits one more per tier and still enrages.
     */
    public static void deepTierNumbersKeepGrowingPastTierFive(GameTestHelper helper) {
        DungeonTheme theme = DungeonTheme.find("cobblestone").orElseThrow();
        CompoundTag five = DungeonSpawners.spawnerTag(theme, 5, 1, RandomSource.create(47L));
        int[][] delays = {{6, 95, 190}, {10, 75, 150}, {15, 50, 100}, {40, 50, 100}};
        for (int[] row : delays) {
            CompoundTag deep =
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
            for (String key : List.of("SpawnCount", "MaxNearbyEntities", "RequiredPlayerRange")) {
                helper.assertTrue(
                        deep.getIntOr(key, -1) == five.getIntOr(key, -2),
                        "A tier %d spawner keeps tier 5's %s".formatted(row[0], key));
            }
        }

        int[][] cooldowns = {{5, 60}, {6, 55}, {10, 35}, {13, 20}, {50, 20}};
        for (int[] row : cooldowns) {
            helper.assertTrue(
                    DungeonChampions.cooldownFor(row[0]) == row[1],
                    "A tier %d champion waits %d ticks, got %d"
                            .formatted(row[0], row[1], DungeonChampions.cooldownFor(row[0])));
        }

        for (int tier : new int[] {5, 10, 30}) {
            helper.assertTrue(
                    PuzzleWrongAnswers.waveSize(tier) == 10
                            && PuzzleWrongAnswers.maxLive(tier) == 20
                            && PuzzleWrongAnswers.strength(tier) == 3,
                    "A tier %d wave is 10 mobs, 20 live, Strength III; got %d, %d, %d"
                            .formatted(
                                    tier,
                                    PuzzleWrongAnswers.waveSize(tier),
                                    PuzzleWrongAnswers.maxLive(tier),
                                    PuzzleWrongAnswers.strength(tier)));
        }

        // A deep evoker's vexes live as long as a tier-5 one's, so they do not pile up.
        helper.assertTrue(
                DungeonMobEffects.vexLifeFor(600, 10) == DungeonMobEffects.vexLifeFor(600, 5)
                        && DungeonMobEffects.vexLifeFor(600, 50)
                                == DungeonMobEffects.vexLifeFor(600, 5),
                "A deep vex lives tier 5's %d ticks, got %d at tier 10 and %d at tier 50"
                        .formatted(
                                DungeonMobEffects.vexLifeFor(600, 5),
                                DungeonMobEffects.vexLifeFor(600, 10),
                                DungeonMobEffects.vexLifeFor(600, 50)));

        Map<String, Integer> poolFive = weights(DungeonMobTiers.pool(theme, 5));
        Map<String, Integer> poolSix = weights(DungeonMobTiers.pool(theme, 6));
        Map<String, Integer> poolEight = weights(DungeonMobTiers.pool(theme, 8));
        String veteran = "minecraft:" + DungeonMobTiers.veteran(theme);
        String heavyweight = "minecraft:" + DungeonMobTiers.heavyweight(theme);
        helper.assertTrue(
                poolSix.get(veteran) == poolFive.get(veteran) + 1
                        && poolSix.get(heavyweight) == poolFive.get(heavyweight) + 1
                        && poolEight.get(veteran) == poolFive.get(veteran) + 1
                        && poolEight.get(heavyweight) == poolFive.get(heavyweight) + 2,
                ("The veteran weighs 3 from tier 6 and the heavyweight 2, then 3 from tier 8: %s,"
                                + " %s, %s")
                        .formatted(poolFive, poolSix, poolEight));

        helper.assertTrue(
                DungeonMobEffects.armourFor(20) == 17.0 && DungeonMobEffects.speedFor(20) == 0.12,
                "A tier 20 undead wears 17 armour and moves 12%% faster, got %s and %s"
                        .formatted(
                                DungeonMobEffects.armourFor(20), DungeonMobEffects.speedFor(20)));

        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        Mob bossFive = DungeonGuardian.BOSS.spawn(level, at, Rotation.NONE, 5).orElseThrow();
        Mob bossTen = DungeonGuardian.BOSS.spawn(level, at, Rotation.NONE, 10).orElseThrow();
        double attackFive = bossFive.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double attackTen = bossTen.getAttributeValue(Attributes.ATTACK_DAMAGE);
        helper.assertTrue(
                Math.abs(attackTen - attackFive - 5.0) < 1.0E-6,
                "A tier 10 boss hits 5 harder than a tier 5 one: %s and %s"
                        .formatted(attackFive, attackTen));
        double enragedFive = enrageBonus(bossFive);
        double enragedTen = enrageBonus(bossTen);
        helper.assertTrue(
                enragedFive > 0.0 && Math.abs(enragedTen - enragedFive) < 1.0E-6,
                "A tier 10 boss enrages as much as a tier 5 one: %s and %s"
                        .formatted(enragedFive, enragedTen));
        bossFive.discard();
        bossTen.discard();
        helper.succeed();
    }

    /** A spawner mob of {@code tier} that is not an elite. */
    private static Mob plainZombie(
            ServerLevel level, BlockPos spawner, int tier, DungeonTheme theme) {
        for (int attempt = 0; attempt < 64; attempt++) {
            Mob zombie =
                    DungeonGameTestSuite.spawnFromSpawner(
                            level, spawner, "minecraft:zombie", tier, theme);
            if (!DungeonMobEffects.elite(zombie)) {
                return zombie;
            }
        }
        throw new IllegalStateException("64 tier " + tier + " zombies in a row were elites");
    }

    private static void assertMark(
            GameTestHelper helper,
            Mob mob,
            Holder<Attribute> attribute,
            Identifier id,
            double expected,
            String what) {
        AttributeInstance instance = mob.getAttribute(attribute);
        AttributeModifier modifier = instance == null ? null : instance.getModifier(id);
        double amount = modifier == null ? 0.0 : modifier.amount();
        helper.assertTrue(
                Math.abs(amount - expected) < 1.0E-6,
                "%s must be %s, got %s".formatted(what, expected, amount));
    }

    /** The health a fresh cow loses to a 4-damage hit from {@code attacker}. */
    private static float hitOnACow(ServerLevel level, BlockPos spawner, Mob attacker) {
        Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.snapTo(spawner.getX() + 0.5, spawner.getY() + 8, spawner.getZ() + 0.5, 0.0F, 0.0F);
        level.addFreshEntity(cow);
        float before = cow.getHealth();
        cow.hurtServer(level, level.damageSources().mobAttack(attacker), 4.0F);
        float dealt = before - cow.getHealth();
        cow.discard();
        return dealt;
    }

    /** The attack damage {@code guardian}'s enrage adds once it is at 40% of its health. */
    private static double enrageBonus(Mob guardian) {
        guardian.setHealth(guardian.getMaxHealth() * 0.4F);
        GuardianCombat.updateEnrage(guardian);
        AttributeModifier modifier =
                guardian.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(ENRAGE_DAMAGE);
        return modifier == null ? 0.0 : modifier.amount();
    }

    private static Map<String, Integer> weights(List<DungeonTheme.WeightedEntitySpec> pool) {
        Map<String, Integer> weights = new HashMap<>();
        for (DungeonTheme.WeightedEntitySpec mob : pool) {
            weights.merge(mob.entity(), mob.weight(), Integer::sum);
        }
        return weights;
    }
}
