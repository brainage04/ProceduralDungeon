package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonChampions;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobTiers;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawnerCaps;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTier;
import com.github.brainage04.procedural_dungeon.guardian.DungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import com.github.brainage04.procedural_dungeon.lock.PuzzleWrongAnswers;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
                        DeepTierGameTests::deepTierNumbersKeepGrowingPastTierFive),
                new DungeonGameTestSuite.TestCase(
                        "deep_tier_boss_chests_roll_stronger_relics_and_longer_feasts",
                        DeepTierGameTests::deepTierBossChestsRollStrongerRelicsAndLongerFeasts));
    }

    /**
     * A tier-8 boss chest has no table of its own: it rolls tier 5's boss table with the relic and
     * the Victor's Feast made for tier 8 (DESIGN.md 3.1). The relic is a strength-6 one (5 + (8 -
     * 5) / 2) where tier 5's is strength 5, so its enchantments and bonuses are higher; the feast's
     * buffs last 30 + 15 * 8 = 150 s (tier 5: 105 s). Every other stack, and the slot each stack
     * lands in, is tier 5's roll of the same seed.
     */
    public static void deepTierBossChestsRollStrongerRelicsAndLongerFeasts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos fivePos = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos eightPos = helper.absolutePos(new BlockPos(3, 1, 1));
        int relics = 0;
        int feasts = 0;
        for (long seed = 1; seed <= 16; seed++) {
            List<ItemStack> five = rollChest(level, fivePos, "boss_room/cobblestone/tier_5", seed);
            List<ItemStack> eight =
                    rollChest(level, eightPos, "boss_room/cobblestone/tier_8", seed);
            for (int slot = 0; slot < five.size(); slot++) {
                ItemStack top = five.get(slot);
                ItemStack deep = eight.get(slot);
                String where =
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
    private static List<ItemStack> rollChest(
            ServerLevel level, BlockPos pos, String path, long seed) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
            throw new IllegalStateException("No chest at " + pos);
        }
        chest.clearContent();
        chest.setLootTable(
                ResourceKey.create(Registries.LOOT_TABLE, ProceduralDungeon.of(path)), seed);
        chest.unpackLootTable(null);
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            stacks.add(chest.getItem(slot).copy());
        }
        return stacks;
    }

    /**
     * The total size of a relic's own bonuses (attribute modifiers whose id names a relic), or 0. A
     * size, since some affixes grow by shrinking a multiplier (fall damage, burning time).
     */
    private static double relicBonusTotal(ItemStack stack) {
        double total = 0;
        for (ItemAttributeModifiers.Entry entry :
                stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                        .modifiers()) {
            Identifier id = entry.modifier().id();
            if (id.getNamespace().equals(ProceduralDungeon.MOD_ID)
                    && id.getPath().startsWith("relic/")) {
                total += Math.abs(entry.modifier().amount());
            }
        }
        return total;
    }

    private static int enchantmentTotal(ItemStack stack) {
        ItemEnchantments enchantments =
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        int total = 0;
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            total += enchantments.getLevel(enchantment);
        }
        return total;
    }

    /** How many ticks of Strength eating {@code stack} gives, or 0. */
    private static int strengthTicks(ItemStack stack) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable == null) return 0;
        for (ConsumeEffect effect : consumable.onConsumeEffects()) {
            if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
                for (MobEffectInstance instance : apply.effects()) {
                    if (instance.getEffect().equals(MobEffects.STRENGTH)) {
                        return instance.getDuration();
                    }
                }
            }
        }
        return 0;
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
        assertMark(
                helper,
                ten,
                Attributes.ARMOR,
                ARMOUR,
                expectedArmourMark(ten, 7.0),
                "tier 10 armour");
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

        // Armour stops reducing damage at 20 (CombatRules.java:20), so a deep mark raises a mob's
        // armour, gear included, to 20 at most: a tier-30 zombie gets tier 5's 2 and then only
        // what takes it to 20, never its curve's 27.
        for (int index = 0; index < 8; index++) {
            Mob deep = plainZombie(level, spawner, 30, theme);
            assertMark(
                    helper,
                    deep,
                    Attributes.ARMOR,
                    ARMOUR,
                    expectedArmourMark(deep, DungeonMobEffects.armourFor(30)),
                    "tier 30 armour (gear " + gearArmour(deep) + ")");
        }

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

        // Past tier 5 a spawner keeps tier 5's area cap, so a deep floor's spawners stop once the
        // area holds that many monsters.
        BlockPos capAt = helper.absolutePos(new BlockPos(1, 2, 1));
        int cap = DungeonTier.values()[ProceduralDungeonApi.MAX_BUILT_TIER - 1].spawnerAreaMobCap;
        helper.assertTrue(cap > 0, "Tier 5 has an area cap");
        List<Mob> filler = new ArrayList<>();
        while (DungeonSpawnerCaps.monstersWithin(level, capAt, DungeonSpawnerCaps.AREA_RADIUS)
                < cap - 1) {
            filler.add(stillZombie(level, capAt));
        }
        helper.assertFalse(
                DungeonSpawnerCaps.atAreaCap(level, capAt, 8, 1),
                "One monster below tier 5's cap of %d, a tier 8 spawner may spawn".formatted(cap));
        filler.add(stillZombie(level, capAt));
        helper.assertTrue(
                DungeonSpawnerCaps.atAreaCap(level, capAt, 8, 1)
                        && DungeonSpawnerCaps.atAreaCap(level, capAt, 50, 1),
                "At tier 5's cap of %d monsters, tier 8 and tier 50 spawners must wait"
                        .formatted(cap));
        filler.forEach(Mob::discard);

        // Vanilla stops max health at 1024 (Attributes.java:68-70). Scaled as Skyport Minigames
        // scales floor 8's guardians (x2.75), a tier-10 boss asks for 1,265 health and a tier-20
        // one for 2,365: both read 1,024, and each loses health in that proportion, so the
        // tier-20 one takes 2365 / 1265 times the hits.
        float lostTen = bossHealthLost(helper, level, at, 10, 2.75);
        float lostTwenty = bossHealthLost(helper, level, at, 20, 2.75);
        double wanted = DungeonGuardian.BOSS.maxHealth(20) / DungeonGuardian.BOSS.maxHealth(10);
        helper.assertTrue(
                Math.abs(lostTen / lostTwenty - wanted) < 0.01 * wanted,
                ("A tier 20 boss must lose %s times less health to a hit than a tier 10 one, lost"
                                + " %s and %s")
                        .formatted(wanted, lostTwenty, lostTen));
        helper.succeed();
    }

    /**
     * The armour mark a plain undead spawner mob must carry whose tier's curve gives {@code curve}:
     * tier 5's 2 and then what takes its own armour and its gear's to 20 at most.
     */
    private static double expectedArmourMark(Mob mob, double curve) {
        double built = DungeonMobEffects.armourFor(ProceduralDungeonApi.MAX_BUILT_TIER);
        double room =
                20.0 - mob.getAttribute(Attributes.ARMOR).getBaseValue() - gearArmour(mob) - built;
        return built + Math.clamp(room, 0.0, curve - built);
    }

    /** The armour the items {@code mob} wears give. */
    private static double gearArmour(Mob mob) {
        double[] total = {0.0};
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.isArmor()) {
                mob.getItemBySlot(slot)
                        .forEachModifier(
                                slot,
                                (attribute, modifier) -> {
                                    if (attribute.equals(Attributes.ARMOR)
                                            && modifier.operation()
                                                    == AttributeModifier.Operation.ADD_VALUE) {
                                        total[0] += modifier.amount();
                                    }
                                });
            }
        }
        return total[0];
    }

    /** A zombie with no AI at {@code pos}, which counts towards a spawner's area cap. */
    private static Mob stillZombie(ServerLevel level, BlockPos pos) {
        Mob zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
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
            GameTestHelper helper, ServerLevel level, BlockPos at, int tier, double scale) {
        Mob boss = DungeonGuardian.BOSS.spawn(level, at, Rotation.NONE, tier).orElseThrow();
        AttributeInstance health = boss.getAttribute(Attributes.MAX_HEALTH);
        health.setBaseValue(health.getBaseValue() * scale);
        boss.setHealth(boss.getMaxHealth());
        helper.assertTrue(
                boss.getMaxHealth() == 1024.0F && boss.getHealth() == 1024.0F,
                "A tier %d boss reads vanilla's 1024 health at most, got %s of %s"
                        .formatted(tier, boss.getHealth(), boss.getMaxHealth()));
        boss.hurtServer(level, level.damageSources().generic(), 20.0F);
        float lost = 1024.0F - boss.getHealth();
        boss.discard();
        helper.assertTrue(lost > 0.0F, "A tier %d boss must take the hit".formatted(tier));
        return lost;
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
