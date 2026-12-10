package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.platform.mixin.world.entity.monster.VexAccessMixin;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What a dungeon floor's tier does to the mobs a spawner rolls.
 *
 * <p>Vanilla already scales a spawner mob's gear with the difficulty it is finalized at, so the
 * tier's own mark is on the mob's body: its family gains armour and a little speed from {@link
 * #TRAIT_TIER}, and one mob in ten of a family that can use it spawns with a single potion effect.
 * The roll is seeded by the mob's UUID, so the same mob keeps the same effect across a reload and a
 * test can reason about a batch of them.
 */
public enum DungeonMobEffects {
    ;

    /** The first tier whose mobs gain their family's armour and speed. */
    public static final int TRAIT_TIER = 3;

    /** The tier whose mobs gain the most armour and speed. */
    public static final int TOP_TIER = 4;

    /** Armour a family gains from {@link #TRAIT_TIER}, and from {@link #TOP_TIER}. */
    public static final double ARMOUR_AT_TRAIT_TIER = 1.0;

    public static final double ARMOUR_AT_TOP_TIER = 2.0;

    /** Movement speed a family gains as a share of its base, from each of those tiers. */
    public static final double SPEED_AT_TRAIT_TIER = 0.03;

    public static final double SPEED_AT_TOP_TIER = 0.06;

    /**
     * Armour a family gains for each tier past {@link ProceduralDungeonApi#MAX_BUILT_TIER}, with no
     * top. Vanilla clamps the armour attribute to 30 (Attributes.java:13) and stops counting armour
     * against a hit at 20 points (CombatRules.java:10,20); {@link #damageAfterArmour} keeps
     * counting the armour a deep mob asks for past both.
     */
    public static final double ARMOUR_PER_DEEP_TIER = 1.0;

    /** The share of its base speed a family's walk gains for each tier past the built tiers. */
    public static final double SPEED_PER_DEEP_TIER = 0.028;

    /**
     * The share of the speed it chases a target at a deep mob gains for each tier past the built
     * tiers. Vanilla's hostile mobs never sprint (only cats and ocelots call {@code setSprinting}),
     * so the chase is their sprint.
     */
    public static final double CHASE_PER_DEEP_TIER = 0.0375;

    /** The jump strength a mob gains for each tier past the built tiers. */
    public static final double JUMP_PER_DEEP_TIER = 0.03;

    /** The step height a mob gains for each tier past the built tiers. */
    public static final double STEP_PER_DEEP_TIER = 0.135;

    /**
     * The share a deep mob's attack rate gains over vanilla's for each tier past the built tiers.
     */
    public static final double ATTACK_RATE_PER_DEEP_TIER = 0.05;

    /**
     * The shortest share of a vanilla attack interval a deep mob waits: half. A 20-tick melee swing
     * then lands every 10 ticks, the fastest whose hits all count in full: vanilla deals only the
     * part of a hit above the last within 10 ticks of it (LivingEntity.java:1219-1229). A rate past
     * twice vanilla's multiplies the mob's damage instead ({@link #scaledDamage}).
     */
    public static final double MIN_ATTACK_INTERVAL_SHARE = 0.5;

    /** The tier whose mobs may spawn with their family's effect. */
    public static final int EFFECT_TIER = 4;

    /** The share of a family's mobs that spawn with its effect, up to the built tiers. */
    public static final float EFFECT_CHANCE = 0.1F;

    /** The share the effect chance gains for each tier past the built tiers, up to every mob. */
    public static final float EFFECT_CHANCE_PER_DEEP_TIER = 0.05F;

    /**
     * Strength's level is the tier over this: none below tier 5, I at 5, II at 10, III at 15, with
     * no top (Thomas, 16 Nov 2026).
     */
    public static final int TIERS_PER_STRENGTH_LEVEL = 5;

    /**
     * The share of its base health and of the damage it deals a mob gains for each tier from the
     * second, up to the built tiers: 4% a tier, so a tier-5 mob has 16% more health and hits 16%
     * harder than vanilla's (Thomas, 16 Nov 2026: start with mobs a bit stronger than today at low
     * tiers).
     */
    public static final double LOW_TIER_PER_TIER = 0.04;

    /**
     * The share of its base health and of the damage it deals a mob gains for each tier past the
     * built tiers, with no top (Thomas, 15 Nov 2026: +10% a tier, and keep scaling).
     */
    public static final double HEALTH_PER_DEEP_TIER = 0.1;

    /** The first tier whose mobs may spawn as an elite. */
    public static final int ELITE_TIER = 3;

    /**
     * The first tier whose drowned in a flooded theme all carry a trident, whatever vanilla armed
     * them with: one drowned in ten gets a weapon at spawn, a trident for ten of sixteen and a
     * fishing rod for the other six ({@code Drowned.populateDefaultEquipmentSlots},
     * Drowned.java:199-206), and a drowned holding a rod never throws ({@code
     * Drowned.java:95,553}).
     */
    public static final int TRIDENT_TIER = 3;

    /** One mob in this many spawns is an elite, from {@link #ELITE_TIER} to the built tiers. */
    public static final int ELITE_ONE_IN = 12;

    /**
     * One mob in this many is an elite on the first tier past the built tiers, one fewer each tier
     * after, until every mob is one.
     */
    public static final int ELITE_ONE_IN_PAST_BUILT = 10;

    /** The tag an elite carries: its theme, tier and spawner as {@code theme|tier|spawner}. */
    public static final @NotNull String ELITE_TAG_PREFIX =
            ProceduralDungeon.MOD_ID + ".dungeon_elite=";

    /** Health an elite adds, as a share of its maximum. */
    public static final double ELITE_HEALTH = 0.5;

    /** Armour an elite adds. */
    public static final double ELITE_ARMOUR = 2.0;

    /**
     * The tag every dungeon mob carries with its floor's tier: {@link #scaledDamage} reads it for
     * the damage the mob deals, {@link #chaseModifier} and {@link #attackInterval} for its body,
     * and a summoned vex takes its summoner's tier from it once.
     */
    public static final @NotNull String TIER_TAG_PREFIX =
            ProceduralDungeon.MOD_ID + ".dungeon_tier=";

    /**
     * The share of its vanilla life a summoned vex gains per tier above {@link #TRAIT_TIER}:
     * vanilla gives it 30 to 119 seconds ({@code Evoker.java:262}), a tier-5 floor half again.
     */
    public static final double VEX_LIFE_PER_TIER = 0.25;

    private static final float ARMOUR_TOUGHNESS_DIVISOR = 4.0F;
    private static final long ELITE_KIND_SEED_MULTIPLIER = 31L;
    private static final long ELITE_KIND_SEED_OFFSET = 7L;
    private static final long ELITE_CHANCE_SEED_MULTIPLIER = 17L;
    private static final long ELITE_CHANCE_SEED_OFFSET = 3L;

    private static final @NotNull Identifier ELITE_HEALTH_ID =
            ProceduralDungeon.of("dungeon_elite_health");
    private static final @NotNull Identifier ELITE_ARMOUR_ID =
            ProceduralDungeon.of("dungeon_elite_armour");

    private static final @NotNull Identifier ARMOUR_ID = ProceduralDungeon.of("dungeon_armour");
    private static final @NotNull Identifier SPEED_ID = ProceduralDungeon.of("dungeon_speed");
    private static final @NotNull Identifier JUMP_ID = ProceduralDungeon.of("dungeon_jump");
    private static final @NotNull Identifier STEP_ID = ProceduralDungeon.of("dungeon_step");
    private static final @NotNull Identifier HEALTH_ID = ProceduralDungeon.of("dungeon_health");

    /** The undead: zombies and skeletons of every kind, which wear armour and move faster. */
    private static final @NotNull Set<EntityType<?>> UNDEAD =
            Set.of(
                    EntityTypes.ZOMBIE,
                    EntityTypes.HUSK,
                    EntityTypes.DROWNED,
                    EntityTypes.ZOMBIFIED_PIGLIN,
                    EntityTypes.ZOMBIE_VILLAGER,
                    EntityTypes.SKELETON,
                    EntityTypes.STRAY,
                    EntityTypes.BOGGED,
                    EntityTypes.WITHER_SKELETON);

    private static final @NotNull Set<EntityType<?>> SKELETONS =
            Set.of(
                    EntityTypes.SKELETON,
                    EntityTypes.STRAY,
                    EntityTypes.BOGGED,
                    EntityTypes.WITHER_SKELETON);

    private static final @NotNull Set<EntityType<?>> ZOMBIES =
            Set.of(
                    EntityTypes.ZOMBIE,
                    EntityTypes.HUSK,
                    EntityTypes.DROWNED,
                    EntityTypes.ZOMBIFIED_PIGLIN,
                    EntityTypes.ZOMBIE_VILLAGER);

    private static final @NotNull Set<EntityType<?>> SPIDERS =
            Set.of(EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER);

    /**
     * Applies {@code tier}'s mark to a mob a dungeon spawner has just finalized. A spawner that
     * names a {@code theme} also rolls elites from tier 3; one that names none (a test's, or a
     * caller's own) rolls none. Every mob carries its tier, so the damage it deals scales with it
     * ({@link #scaledDamage}); a summoner carries it so what it summons can take the mark too.
     */
    public static void apply(
            final @NotNull Mob mob,
            final int tier,
            final @Nullable EnumDungeonTheme theme,
            final @NotNull BlockPos spawner) {
        if (tier < 1) {
            return;
        }
        if (theme != null && tier >= ELITE_TIER && eliteChanceRoll(mob, eliteOneIn(tier)) == 0) {
            makeElite(mob, tier, theme, spawner);
        }
        mob.addTag(TIER_TAG_PREFIX + tier);
        if (UNDEAD.contains(mob.getType())) {
            addArmour(mob, armourFor(tier));
            addSpeed(mob, speedFor(tier));
        }
        addFlat(mob, Attributes.JUMP_STRENGTH, JUMP_ID, jumpFor(tier));
        addFlat(mob, Attributes.STEP_HEIGHT, STEP_ID, stepHeightMark(mob, tier));
        if (tier >= EFFECT_TIER && roll(mob) < effectChance(tier)) {
            if (SKELETONS.contains(mob.getType()) || SPIDERS.contains(mob.getType())) {
                addEffect(mob, MobEffects.SPEED, 0);
            } else if (ZOMBIES.contains(mob.getType()) || mob.getType() == EntityTypes.BLAZE) {
                addStrength(mob, tier);
            }
        }
        addHealth(mob, healthFor(tier));
        if (theme != null
                && theme.flooded
                && tier >= TRIDENT_TIER
                && mob.getType() == EntityTypes.DROWNED
                && !mob.getMainHandItem().is(Items.TRIDENT)) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
        }
    }

    /**
     * Gives a vex its summoner's floor mark: the tier's armour, its effect roll at {@link
     * #EFFECT_TIER} as a melee family's, and a longer life. Called once the evoker's spell has set
     * the vex's owner and life ({@code Evoker.java:260-262}); a vex read back from its data has no
     * owner yet at that point, and a marked one carries its tier tag, so neither is marked twice.
     */
    public static void markSummoned(final @NotNull Vex vex) {
        if (!(vex.getOwner() instanceof Mob owner) || tierTag(vex) > 0) {
            return;
        }
        final int tier = tierOf(owner);
        if (tier < 1) {
            return;
        }
        vex.addTag(TIER_TAG_PREFIX + tier);
        addArmour(vex, armourFor(tier));
        if (tier >= EFFECT_TIER && roll(vex) < effectChance(tier)) {
            addStrength(vex, tier);
        }
        addHealth(vex, healthFor(tier));
        final VexAccessMixin life = (VexAccessMixin) vex;
        life.procedural_dungeon$setLimitedLifeTicks(
                vexLifeFor(life.procedural_dungeon$limitedLifeTicks(), tier));
    }

    /** A summoned vex's life in ticks at {@code tier}, from the life vanilla gave it. */
    public static int vexLifeFor(final int life, final int tier) {
        return (int) Math.round(life * (1.0 + VEX_LIFE_PER_TIER * Math.max(0, tier - TRAIT_TIER)));
    }

    /** The floor tier {@code mob} carries in its tier tag or elite tag, or 0 for none. */
    public static int tierOf(final @NotNull Mob mob) {
        final int tier = tierTag(mob);
        if (tier > 0) {
            return tier;
        }
        final String elite = eliteTag(mob);
        final String[] parts = elite == null ? new String[0] : elite.split("\\|");
        return parts.length > 1 ? parseTier(parts[1]) : 0;
    }

    private static int tierTag(final @NotNull Mob mob) {
        for (final String tag : mob.entityTags()) {
            if (tag.startsWith(TIER_TAG_PREFIX)) {
                return parseTier(tag.substring(TIER_TAG_PREFIX.length()));
            }
        }
        return 0;
    }

    private static int parseTier(final @NotNull String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    /** The armour a family's mobs wear at {@code tier}. */
    public static double armourFor(final int tier) {
        if (tier > ProceduralDungeonApi.MAX_BUILT_TIER) {
            return ARMOUR_AT_TOP_TIER + ARMOUR_PER_DEEP_TIER * deepTiers(tier);
        }
        if (tier >= TOP_TIER) {
            return ARMOUR_AT_TOP_TIER;
        }
        return tier >= TRAIT_TIER ? ARMOUR_AT_TRAIT_TIER : 0.0;
    }

    /**
     * The share of its base speed a family's mobs gain at {@code tier}, with no top. Vanilla stops
     * movement speed at 1024 (Attributes.java:78), which a zombie (base 0.23, Zombie.java:146)
     * reaches at about tier 159,000.
     */
    public static double speedFor(final int tier) {
        if (tier > ProceduralDungeonApi.MAX_BUILT_TIER) {
            return SPEED_AT_TOP_TIER + SPEED_PER_DEEP_TIER * deepTiers(tier);
        }
        if (tier >= TOP_TIER) {
            return SPEED_AT_TOP_TIER;
        }
        return tier >= TRAIT_TIER ? SPEED_AT_TRAIT_TIER : 0.0;
    }

    /**
     * The jump strength a mob at {@code tier} gains, with no top. Vanilla stops jump strength at 32
     * (Attributes.java:59), which a zombie's 0.42 reaches at tier 1058.
     */
    public static double jumpFor(final int tier) {
        return JUMP_PER_DEEP_TIER * deepTiers(tier);
    }

    /**
     * The step height a mob at {@code tier} steps up: vanilla's default up to the built tiers, then
     * {@link #STEP_PER_DEEP_TIER} more a tier. The attribute stops at 10 (Attributes.java:99),
     * reached at tier 75; nothing takes the rest.
     */
    public static double stepHeightFor(final int tier) {
        return Attributes.STEP_HEIGHT.value().getDefaultValue()
                + STEP_PER_DEEP_TIER * deepTiers(tier);
    }

    /** What {@code mob}'s own step height lacks of {@link #stepHeightFor} at {@code tier}. */
    private static double stepHeightMark(final @NotNull Mob mob, final int tier) {
        final AttributeInstance step = mob.getAttribute(Attributes.STEP_HEIGHT);
        return step == null ? 0.0 : Math.max(0.0, stepHeightFor(tier) - step.getBaseValue());
    }

    /**
     * The speed modifier {@code mob} chases a target at, for its goal's own {@code speedModifier}:
     * {@link #CHASE_PER_DEEP_TIER} more for each tier past the built tiers.
     */
    public static double chaseModifier(final @NotNull Mob mob, final double speedModifier) {
        return speedModifier * (1.0 + CHASE_PER_DEEP_TIER * deepTiers(tierOf(mob)));
    }

    /**
     * The ticks {@code mob} waits between attacks where vanilla waits {@code ticks}: vanilla's over
     * its {@link #attackRate}, but never less than {@link #MIN_ATTACK_INTERVAL_SHARE} of it.
     */
    public static int attackInterval(final @NotNull Mob mob, final int ticks) {
        final double rate = attackRate(tierOf(mob));
        if (rate == 1.0) {
            return ticks;
        }
        return (int) Math.round(ticks / Math.min(rate, 1.0 / MIN_ATTACK_INTERVAL_SHARE));
    }

    /** How many times vanilla's attack rate a mob at {@code tier} wants, with no top. */
    public static double attackRate(final int tier) {
        return 1.0 + ATTACK_RATE_PER_DEEP_TIER * deepTiers(tier);
    }

    /**
     * The share of its attack rate a mob at {@code tier} cannot use, which multiplies its damage: 1
     * until its rate reaches {@code 1 / MIN_ATTACK_INTERVAL_SHARE}, then the rate past it.
     */
    static double rateDamage(final int tier) {
        return Math.max(1.0, attackRate(tier) * MIN_ATTACK_INTERVAL_SHARE);
    }

    /** The share of a family's mobs at {@code tier} that spawn with its effect. */
    public static float effectChance(final int tier) {
        if (tier < EFFECT_TIER) {
            return 0.0F;
        }
        return Math.min(1.0F, EFFECT_CHANCE + EFFECT_CHANCE_PER_DEEP_TIER * deepTiers(tier));
    }

    /**
     * The level of the Strength a mob at {@code tier} spawns with when it rolls it: the tier over
     * {@link #TIERS_PER_STRENGTH_LEVEL}, so none below tier 5. Vanilla clamps an amplifier to 255
     * (MobEffectInstance.java:81), level 256, which tier 1280 reaches.
     */
    public static int strengthLevel(final int tier) {
        return Math.max(0, tier / TIERS_PER_STRENGTH_LEVEL);
    }

    /**
     * The share of its vanilla health a mob at {@code tier} has, and of its vanilla hit damage it
     * deals: {@link #strengthShare} less 1 is the gain, so a tier-5 mob has 16% more of both.
     */
    public static double healthFor(final int tier) {
        return strengthShare(tier) - 1.0;
    }

    /**
     * How many times its vanilla health and hit damage a mob at {@code tier} gets, on the one curve
     * every strength number uses. The curve has no top of its own; the count curve it multiplies
     * past the budget stops where a spawner's short does ({@link EnumDungeonTier#crowdGrowth}).
     *
     * <p>Tiers 1-5 gain {@link #LOW_TIER_PER_TIER} a tier, so a tier-5 mob has 16% more health and
     * hits 16% harder than today's. Past the built tiers it gains {@link #HEALTH_PER_DEEP_TIER} a
     * tier as before, and past {@link EnumDungeonTier#MOB_BUDGET_TIER}, where the crowd stops
     * growing, that gain is multiplied by the count curve the crowd would have followed ({@link
     * EnumDungeonTier#crowdGrowth}), so a floor keeps getting harder after its crowd stops growing.
     * Tier 100 asks for 29.94 times a vanilla mob's health and damage against 10.5 before the
     * budget, and tier 150 for 66.1.
     */
    public static double strengthShare(final int tier) {
        final int built = Math.min(tier, ProceduralDungeonApi.MAX_BUILT_TIER);
        final double low = 1.0 + LOW_TIER_PER_TIER * Math.max(0, built - 1);
        return low + HEALTH_PER_DEEP_TIER * deepTiers(tier) * EnumDungeonTier.crowdGrowth(tier);
    }

    /**
     * One mob in this many at {@code tier} is an elite, from {@link #ELITE_TIER}: {@link
     * #ELITE_ONE_IN} up to the built tiers, {@link #ELITE_ONE_IN_PAST_BUILT} on the first tier past
     * them and one fewer each tier after, until every mob is one at tier 15.
     */
    public static int eliteOneIn(final int tier) {
        final int deep = deepTiers(tier);
        return deep == 0 ? ELITE_ONE_IN : Math.max(1, ELITE_ONE_IN_PAST_BUILT + 1 - deep);
    }

    /**
     * The damage a hit from {@code source} deals once its attacker's tier is counted: a mob marked
     * with a tier, directly or through its projectile, hits for {@link #strengthShare} times its
     * damage, times the attack rate it cannot use ({@link #rateDamage}) and, for a champion's
     * attack, the attacks it cannot fit ({@link DungeonChampions#strikeScale}). Everything else
     * hits as it would.
     *
     * <p>Every dungeon mob carries its tier from tier 1, so tiers 1-5 hit harder than vanilla too
     * ({@link #LOW_TIER_PER_TIER}).
     */
    public static float scaledDamage(final @NotNull DamageSource source, final float damage) {
        if (!(source.getEntity() instanceof Mob mob)) {
            return damage;
        }
        final int tier = tierOf(mob);
        if (tier < 1) {
            return damage;
        }
        return (float)
                (damage
                        * strengthShare(tier)
                        * rateDamage(tier)
                        * DungeonChampions.strikeScale(mob));
    }

    /**
     * The share of a hit's health loss {@code mob} takes: 1, or for a guardian or a mob past the
     * built tiers whose scaling asks for more health than vanilla allows, less. Vanilla stops
     * maximum health at 1024 (Attributes.java:69), clamping on every read
     * (AttributeInstance.java:165). Such a mob reads the clamped value and loses health in the
     * proportion of its maximum health to the health it asked for, so it takes as many hits as its
     * full health would, and a boss bar still shows the share it has left. It applies to every hit,
     * whatever its source.
     */
    public static float damageTakenScale(final @NotNull Mob mob) {
        // Only a guardian and a mob past the built tiers can ask for more health than vanilla
        // allows. The final value is what must stay under the cap of 1024 (Attributes.java:69), and
        // for the mobs a dungeon spawner rolls it does: the largest vanilla base is the warden's
        // 500
        // (Warden.java:187), and the multipliers on this path are the tier's 1.16 at tier 5, an
        // elite's 1.5 and vanilla's leader bonus of up to 5 (Zombie.java:521-529), which is 174.
        // Reading the modifiers costs three set copies (AttributeInstance.java:57-59), so they are
        // not read for those.
        if (!mob.entityTags().contains(EnumDungeonGuardian.TAG) && deepTiers(tierTag(mob)) == 0) {
            return 1.0F;
        }
        double scale = 1.0;
        final AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            final double asked = unclampedValue(health);
            final double max = health.getValue();
            if (asked > max) {
                scale = max / asked;
            }
        }
        return (float) scale;
    }

    /**
     * Whether {@code mob}'s armour is counted by {@link #damageAfterArmour} instead of vanilla: a
     * mob of a tier past the built tiers. Tiers 1-5 keep vanilla's armour exactly.
     */
    public static boolean deepArmour(final @NotNull Mob mob) {
        return deepTiers(tierOf(mob)) > 0;
    }

    /**
     * What is left of a {@code damage} hit of {@code source} once a deep {@code mob}'s armour has
     * had its share: vanilla's own formula (CombatRules.java:16-31), with the armour {@code mob}
     * asked for in place of the attribute's clamped value and {@link #armourShare} in place of the
     * cut-off at 20 points. Vanilla calls it only for a hit armour reduces
     * (LivingEntity.java:1907-1910), so magic, fire, a fall and the like keep their full damage.
     */
    public static float damageAfterArmour(
            final @NotNull Mob mob,
            final float damage,
            final @NotNull DamageSource source,
            final float toughness) {
        final AttributeInstance instance = mob.getAttribute(Attributes.ARMOR);
        final double armour = instance == null ? 0.0 : unclampedValue(instance);
        final double resisted =
                damage / (CombatRules.BASE_ARMOR_TOUGHNESS + toughness / ARMOUR_TOUGHNESS_DIVISOR);
        final double real = Math.max(armour - resisted, armour * CombatRules.MIN_ARMOR_RATIO);
        float fraction = (float) (1.0 - armourShare(real));
        final ItemStack weapon = source.getWeaponItem();
        if (weapon != null && mob.level() instanceof ServerLevel level) {
            fraction =
                    Mth.clamp(
                            EnchantmentHelper.modifyArmorEffectiveness(
                                    level, weapon, mob, source, fraction),
                            0.0F,
                            1.0F);
        }
        return damage * (1.0F - fraction);
    }

    /**
     * The share of a hit that {@code armour} points of armour, as vanilla counts them against the
     * hit, let through. Up to 20 points it is vanilla's 1 - armour/25 (CombatRules.java:10-11, 20,
     * 21). Past 20, where vanilla stops, it is (d - m)^2 / (d (armour - 2m + d)) with d = 25 and m
     * = 20, that is 1 / (armour - 15): the curve that meets vanilla's at 20 with the same value
     * (1/5) and the same fall per point (1/25), and keeps falling ever slower without reaching 0,
     * so more armour always buys a smaller share. Health is a float, though, and setHealth
     * subtracts the share (LivingEntity.java:1973): from about tier 160,000 a zombie's armour cuts
     * a 10-damage hit below half a float step of its 1,024 health, and the hit changes nothing.
     */
    public static double armourShare(final double armour) {
        final double divider = CombatRules.ARMOR_PROTECTION_DIVIDER;
        final double most = CombatRules.MAX_ARMOR;
        if (armour <= most) {
            return 1.0 - armour / divider;
        }
        final double left = divider - most;
        return left * left / (divider * (armour - most + left));
    }

    /**
     * {@code instance}'s value before the attribute's range clamps it: AttributeInstance's own sum
     * (AttributeInstance.java:148-165) without its last step, sanitizeValue, since vanilla offers
     * no unclamped value.
     */
    private static double unclampedValue(final @NotNull AttributeInstance instance) {
        double base = instance.getBaseValue();
        for (final AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                base += modifier.amount();
            }
        }
        double value = base;
        for (final AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                value += base * modifier.amount();
            }
        }
        for (final AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                value *= 1.0 + modifier.amount();
            }
        }
        return value;
    }

    /** How many tiers {@code tier} is past the deepest built tier. */
    private static int deepTiers(final int tier) {
        return Math.max(0, tier - ProceduralDungeonApi.MAX_BUILT_TIER);
    }

    private static void addArmour(final @NotNull Mob mob, final double armour) {
        final AttributeInstance instance = mob.getAttribute(Attributes.ARMOR);
        if (armour <= 0.0 || instance == null) {
            return;
        }
        instance.addOrReplacePermanentModifier(
                new AttributeModifier(ARMOUR_ID, armour, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void addSpeed(final @NotNull Mob mob, final double speed) {
        final AttributeInstance instance = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed <= 0.0 || instance == null) {
            return;
        }
        instance.addOrReplacePermanentModifier(
                new AttributeModifier(
                        SPEED_ID, speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private static void addFlat(
            final @NotNull Mob mob,
            final @NotNull Holder<Attribute> attribute,
            final @NotNull Identifier id,
            final double amount) {
        final AttributeInstance instance = mob.getAttribute(attribute);
        if (amount <= 0.0 || instance == null) {
            return;
        }
        instance.addOrReplacePermanentModifier(
                new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void addHealth(final @NotNull Mob mob, final double share) {
        final AttributeInstance instance = mob.getAttribute(Attributes.MAX_HEALTH);
        if (share <= 0.0 || instance == null) {
            return;
        }
        instance.addOrReplacePermanentModifier(
                new AttributeModifier(
                        HEALTH_ID, share, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        mob.setHealth(mob.getMaxHealth());
    }

    private static void addEffect(final @NotNull Mob mob, final @NotNull Holder<MobEffect> effect) {
        addEffect(mob, effect, 0);
    }

    private static void addEffect(
            final @NotNull Mob mob, final @NotNull Holder<MobEffect> effect, final int amplifier) {
        mob.addEffect(
                new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, amplifier));
    }

    /** Gives {@code mob} its tier's {@link #strengthLevel}, if it has one. */
    private static void addStrength(final @NotNull Mob mob, final int tier) {
        final int level = strengthLevel(tier);
        if (level > 0) {
            addEffect(mob, MobEffects.STRENGTH, level - 1);
        }
    }

    /** Whether {@code mob} is an elite, from the tag {@link #makeElite} gives it. */
    public static boolean elite(final @NotNull Mob mob) {
        return eliteTag(mob) != null;
    }

    /** The {@code theme|tier|spawner} an elite carries, or null for an ordinary mob. */
    public static @Nullable String eliteTag(final @NotNull Mob mob) {
        for (final String tag : mob.entityTags()) {
            if (tag.startsWith(ELITE_TAG_PREFIX)) {
                return tag.substring(ELITE_TAG_PREFIX.length());
            }
        }
        return null;
    }

    /**
     * Makes {@code mob} an elite of {@code theme} at {@code tier}: a champion of the kind its UUID
     * rolls (see {@link DungeonChampions}). Public for the tests.
     */
    public static void makeElite(
            final @NotNull Mob mob,
            final int tier,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull BlockPos spawner) {
        mob.addTag(
                ELITE_TAG_PREFIX + theme.getSerializedName() + "|" + tier + "|" + spawner.asLong());
        final DungeonChampions.EnumKind kind = eliteKind(mob);
        DungeonChampions.dress(mob, kind, tier, theme.getName());
        final AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.addOrReplacePermanentModifier(
                    new AttributeModifier(
                            ELITE_HEALTH_ID,
                            ELITE_HEALTH,
                            AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            mob.setHealth(mob.getMaxHealth());
        }
        final AttributeInstance armour = mob.getAttribute(Attributes.ARMOR);
        if (armour != null) {
            armour.addOrReplacePermanentModifier(
                    new AttributeModifier(
                            ELITE_ARMOUR_ID, ELITE_ARMOUR, AttributeModifier.Operation.ADD_VALUE));
        }
        addEffect(mob, kind.effect);
    }

    /** The champion kind {@code mob}'s own UUID rolls, the same every time. */
    public static @NotNull DungeonChampions.EnumKind eliteKind(final @NotNull Mob mob) {
        final DungeonChampions.EnumKind[] kinds = DungeonChampions.EnumKind.values();
        return kinds[eliteRoll(mob, kinds.length)];
    }

    /** A roll from the mob's own UUID, so the same mob always makes the same roll. */
    private static float roll(final @NotNull Mob mob) {
        return RandomSource.create(seed(mob)).nextFloat();
    }

    /** One of {@code sides} from the mob's own UUID. */
    private static int eliteRoll(final @NotNull Mob mob, final int sides) {
        return RandomSource.create(seed(mob) * ELITE_KIND_SEED_MULTIPLIER + ELITE_KIND_SEED_OFFSET)
                .nextInt(sides);
    }

    /** Whether the mob's own UUID makes it an elite: 0 for one mob in {@code oneIn}. */
    private static int eliteChanceRoll(final @NotNull Mob mob, final int oneIn) {
        return RandomSource.create(
                        seed(mob) * ELITE_CHANCE_SEED_MULTIPLIER + ELITE_CHANCE_SEED_OFFSET)
                .nextInt(oneIn);
    }

    private static long seed(final @NotNull Mob mob) {
        return mob.getUUID().getMostSignificantBits() ^ mob.getUUID().getLeastSignificantBits();
    }
}
