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

public enum DungeonMobEffects {
    ;

    public static final int TRAIT_TIER = 3;

    public static final int TOP_TIER = 4;

    public static final double ARMOUR_AT_TRAIT_TIER = 1.0;

    public static final double ARMOUR_AT_TOP_TIER = 2.0;

    public static final double SPEED_AT_TRAIT_TIER = 0.03;

    public static final double SPEED_AT_TOP_TIER = 0.06;

    public static final double ARMOUR_PER_DEEP_TIER = 1.0;

    public static final double SPEED_PER_DEEP_TIER = 0.028;

    public static final double CHASE_PER_DEEP_TIER = 0.0375;

    public static final double JUMP_PER_DEEP_TIER = 0.03;

    public static final double STEP_PER_DEEP_TIER = 0.135;

    public static final double ATTACK_RATE_PER_DEEP_TIER = 0.05;

    public static final double MIN_ATTACK_INTERVAL_SHARE = 0.5;

    public static final int EFFECT_TIER = 4;

    public static final float EFFECT_CHANCE = 0.1F;

    public static final float EFFECT_CHANCE_PER_DEEP_TIER = 0.05F;

    public static final int TIERS_PER_STRENGTH_LEVEL = 5;

    public static final double LOW_TIER_PER_TIER = 0.04;

    public static final double HEALTH_PER_DEEP_TIER = 0.1;

    public static final int ELITE_TIER = 3;

    public static final int TRIDENT_TIER = 3;

    public static final int ELITE_ONE_IN = 12;

    public static final int ELITE_ONE_IN_PAST_BUILT = 10;

    public static final @NotNull String ELITE_TAG_PREFIX =
            ProceduralDungeon.MOD_ID + ".dungeon_elite=";

    public static final double ELITE_HEALTH = 0.5;

    public static final double ELITE_ARMOUR = 2.0;

    public static final @NotNull String TIER_TAG_PREFIX =
            ProceduralDungeon.MOD_ID + ".dungeon_tier=";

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

    public static int vexLifeFor(final int life, final int tier) {
        final int extra = tier > TRAIT_TIER ? tier - TRAIT_TIER : 0;
        return (int) Math.round(life * (1.0 + VEX_LIFE_PER_TIER * extra));
    }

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

    public static double armourFor(final int tier) {
        if (tier > ProceduralDungeonApi.MAX_BUILT_TIER) {
            return ARMOUR_AT_TOP_TIER + ARMOUR_PER_DEEP_TIER * deepTiers(tier);
        }
        if (tier >= TOP_TIER) {
            return ARMOUR_AT_TOP_TIER;
        }
        return tier >= TRAIT_TIER ? ARMOUR_AT_TRAIT_TIER : 0.0;
    }

    public static double speedFor(final int tier) {
        if (tier > ProceduralDungeonApi.MAX_BUILT_TIER) {
            return SPEED_AT_TOP_TIER + SPEED_PER_DEEP_TIER * deepTiers(tier);
        }
        if (tier >= TOP_TIER) {
            return SPEED_AT_TOP_TIER;
        }
        return tier >= TRAIT_TIER ? SPEED_AT_TRAIT_TIER : 0.0;
    }

    public static double jumpFor(final int tier) {
        return JUMP_PER_DEEP_TIER * deepTiers(tier);
    }

    public static double stepHeightFor(final int tier) {
        return Attributes.STEP_HEIGHT.value().getDefaultValue()
                + STEP_PER_DEEP_TIER * deepTiers(tier);
    }

    private static double stepHeightMark(final @NotNull Mob mob, final int tier) {
        final AttributeInstance step = mob.getAttribute(Attributes.STEP_HEIGHT);
        return step == null ? 0.0 : Math.max(0.0, stepHeightFor(tier) - step.getBaseValue());
    }

    public static double chaseModifier(final @NotNull Mob mob, final double speedModifier) {
        return speedModifier * (1.0 + CHASE_PER_DEEP_TIER * deepTiers(tierOf(mob)));
    }

    public static int attackInterval(final @NotNull Mob mob, final int ticks) {
        final double rate = attackRate(tierOf(mob));
        if (rate == 1.0) {
            return ticks;
        }
        return (int) Math.round(ticks / Math.min(rate, 1.0 / MIN_ATTACK_INTERVAL_SHARE));
    }

    public static double attackRate(final int tier) {
        return 1.0 + ATTACK_RATE_PER_DEEP_TIER * deepTiers(tier);
    }

    static double rateDamage(final int tier) {
        return Math.max(1.0, attackRate(tier) * MIN_ATTACK_INTERVAL_SHARE);
    }

    public static float effectChance(final int tier) {
        if (tier < EFFECT_TIER) {
            return 0.0F;
        }
        return Math.min(1.0F, EFFECT_CHANCE + EFFECT_CHANCE_PER_DEEP_TIER * deepTiers(tier));
    }

    public static int strengthLevel(final int tier) {
        return Math.max(0, tier / TIERS_PER_STRENGTH_LEVEL);
    }

    public static double healthFor(final int tier) {
        return strengthShare(tier) - 1.0;
    }

    public static double strengthShare(final int tier) {
        final int built = Math.clamp(tier, 1, ProceduralDungeonApi.MAX_BUILT_TIER);
        final double low = 1.0 + LOW_TIER_PER_TIER * Math.max(0, built - 1);
        return low + HEALTH_PER_DEEP_TIER * deepTiers(tier) * EnumDungeonTier.crowdGrowth(tier);
    }

    public static int eliteOneIn(final int tier) {
        final int deep = deepTiers(tier);
        return deep == 0 ? ELITE_ONE_IN : Math.max(1, ELITE_ONE_IN_PAST_BUILT + 1 - deep);
    }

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

    public static float damageTakenScale(final @NotNull Mob mob) {
        if (!mob.entityTags().contains(EnumDungeonGuardian.TAG) && deepTiers(tierOf(mob)) == 0) {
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

    public static boolean deepArmour(final @NotNull Mob mob) {
        return deepTiers(tierOf(mob)) > 0;
    }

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

    public static double armourShare(final double armour) {
        final double divider = CombatRules.ARMOR_PROTECTION_DIVIDER;
        final double most = CombatRules.MAX_ARMOR;
        if (armour <= most) {
            return 1.0 - armour / divider;
        }
        final double left = divider - most;
        return left * left / (divider * (armour - most + left));
    }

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

    private static int deepTiers(final int tier) {
        return tier > ProceduralDungeonApi.MAX_BUILT_TIER
                ? tier - ProceduralDungeonApi.MAX_BUILT_TIER
                : 0;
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

    private static void addStrength(final @NotNull Mob mob, final int tier) {
        final int level = strengthLevel(tier);
        if (level > 0) {
            addEffect(mob, MobEffects.STRENGTH, level - 1);
        }
    }

    public static boolean elite(final @NotNull Mob mob) {
        return eliteTag(mob) != null;
    }

    public static @Nullable String eliteTag(final @NotNull Mob mob) {
        for (final String tag : mob.entityTags()) {
            if (tag.startsWith(ELITE_TAG_PREFIX)) {
                return tag.substring(ELITE_TAG_PREFIX.length());
            }
        }
        return null;
    }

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

    public static @NotNull DungeonChampions.EnumKind eliteKind(final @NotNull Mob mob) {
        final DungeonChampions.EnumKind[] kinds = DungeonChampions.EnumKind.values();
        return kinds[eliteRoll(mob, kinds.length)];
    }

    private static float roll(final @NotNull Mob mob) {
        return RandomSource.create(seed(mob)).nextFloat();
    }

    private static int eliteRoll(final @NotNull Mob mob, final int sides) {
        return RandomSource.create(seed(mob) * ELITE_KIND_SEED_MULTIPLIER + ELITE_KIND_SEED_OFFSET)
                .nextInt(sides);
    }

    private static int eliteChanceRoll(final @NotNull Mob mob, final int oneIn) {
        return RandomSource.create(
                        seed(mob) * ELITE_CHANCE_SEED_MULTIPLIER + ELITE_CHANCE_SEED_OFFSET)
                .nextInt(oneIn);
    }

    private static long seed(final @NotNull Mob mob) {
        return mob.getUUID().getMostSignificantBits() ^ mob.getUUID().getLeastSignificantBits();
    }
}
