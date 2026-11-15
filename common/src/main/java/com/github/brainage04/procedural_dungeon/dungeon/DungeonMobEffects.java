package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.mixin.VexAccessor;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.monster.Vex;

/**
 * What a dungeon floor's tier does to the mobs a spawner rolls.
 *
 * <p>Vanilla already scales a spawner mob's gear with the difficulty it is finalized at, so the
 * tier's own mark is on the mob's body: its family gains armour and a little speed from {@link
 * #TRAIT_TIER}, and one mob in ten of a family that can use it spawns with a single potion effect.
 * The roll is seeded by the mob's UUID, so the same mob keeps the same effect across a reload and a
 * test can reason about a batch of them.
 */
public final class DungeonMobEffects {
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
     * Armour a family gains for each tier past {@link ProceduralDungeonApi#MAX_BUILT_TIER}, until
     * the mob's armour reaches {@link #USEFUL_ARMOUR} ({@link #armourMark}).
     */
    public static final double ARMOUR_PER_DEEP_TIER = 1.0;

    /**
     * The armour past which more armour reduces no damage: vanilla clamps the armour a hit is
     * reduced by to 20 (CombatRules.java:20), so a deep mark adds none past it.
     */
    public static final double USEFUL_ARMOUR = 20.0;

    /**
     * The speed share a family's walk approaches past the built tiers and never reaches ({@link
     * #approach}), from tier 5's {@link #SPEED_AT_TOP_TIER}.
     */
    public static final double MAX_SPEED = 0.20;

    private static final double SPEED_RATE = 0.8;

    /**
     * The share a deep mob adds to the speed it chases a target at, approached past the built
     * tiers, but never past {@link #chaseLimit}. Vanilla's hostile mobs never sprint (only cats and
     * ocelots call {@code setSprinting}), so the chase is their sprint.
     */
    public static final double MAX_CHASE = 0.25;

    private static final double CHASE_RATE = 0.85;

    /**
     * The share of a sprinting player's ground speed a chasing deep mob may reach, so a player who
     * sprints still gets away.
     */
    public static final double CHASE_SHARE_OF_SPRINT = 0.9;

    /**
     * Sprinting's speed bonus. Copied: vanilla keeps the modifier private
     * (LivingEntity.java:159-161, +0.3 ADD_MULTIPLIED_TOTAL).
     */
    private static final double SPRINT_BONUS = 0.3;

    /**
     * The jump strength a deep mob gains, approached past the built tiers: Jump Boost II's 0.2
     * (LivingEntity.java:2367). A mob with all of it jumps about 2.5 blocks high (0.62 a tick under
     * gravity 0.08 and drag 0.98), so it lands from below the 3 blocks it may fall unhurt
     * (Attributes.SAFE_FALL_DISTANCE's default).
     */
    public static final double MAX_JUMP = 0.2;

    private static final double JUMP_RATE = 0.85;

    /**
     * The step height a deep mob approaches. It stays below 2: the pathfinder plans climbs of
     * {@code floor(max(1, step height))} blocks (WalkNodeEvaluator.java:123), so from 2 a mob would
     * walk up a two-block wall or a player's pillar.
     */
    public static final double MAX_STEP_HEIGHT = 1.5;

    private static final double STEP_RATE = 0.85;

    /**
     * The share of a vanilla attack interval a deep mob's approaches: half. A 20-tick melee swing
     * then nears 10 ticks, the fastest whose hits all land in full: vanilla only deals the part of
     * a hit above the last within 10 ticks of it (LivingEntity.java:1219-1225).
     */
    public static final double MIN_ATTACK_INTERVAL_SHARE = 0.5;

    private static final double ATTACK_RATE = 0.9;

    /** The tier whose mobs may spawn with their family's effect. */
    public static final int EFFECT_TIER = 4;

    /** The share of a family's mobs that spawn with its effect, up to the built tiers. */
    public static final float EFFECT_CHANCE = 0.1F;

    /** The share the effect chance gains for each tier past the built tiers, up to every mob. */
    public static final float EFFECT_CHANCE_PER_DEEP_TIER = 0.05F;

    /**
     * Strength's level is the tier over this, and at least I (Thomas, 15 Nov 2026: I at 5, II at
     * 10, no top for now).
     */
    public static final int TIERS_PER_STRENGTH_LEVEL = 5;

    /**
     * The share of its base health and of the damage it deals a mob gains for each tier past the
     * built tiers, with no top (Thomas, 15 Nov 2026: +10% a tier, and keep scaling).
     */
    public static final double HEALTH_PER_DEEP_TIER = 0.1;

    public static final double DAMAGE_PER_DEEP_TIER = 0.1;

    /** The first tier whose mobs may spawn as an elite. */
    public static final int ELITE_TIER = 3;

    /** One mob in this many spawns is an elite, from {@link #ELITE_TIER} to the built tiers. */
    public static final int ELITE_ONE_IN = 12;

    /** One mob in this many is an elite on the first tier past the built tiers. */
    public static final int ELITE_ONE_IN_PAST_BUILT = 10;

    /** The rarest an elite gets past the built tiers: one mob in this many. */
    public static final int MIN_ELITE_ONE_IN = 4;

    /** The tag an elite carries: its theme, tier and spawner as {@code theme|tier|spawner}. */
    public static final String ELITE_TAG_PREFIX = ProceduralDungeon.MOD_ID + ".dungeon_elite=";

    /** Health an elite adds, as a share of its maximum. */
    public static final double ELITE_HEALTH = 0.5;

    /** Armour an elite adds. */
    public static final double ELITE_ARMOUR = 2.0;

    /**
     * The tag a summoner (an evoker) carries with its floor's tier, so the vexes it summons can
     * take the tier's mark, and that each such vex carries so it keeps the mark once. Every mob
     * past the built tiers carries it too, for the damage it deals ({@link #scaledDamage}).
     */
    public static final String TIER_TAG_PREFIX = ProceduralDungeon.MOD_ID + ".dungeon_tier=";

    /**
     * The share of its vanilla life a summoned vex gains per tier above {@link #TRAIT_TIER}:
     * vanilla gives it 30 to 119 seconds ({@code Evoker.java:262}), a tier-5 floor half again.
     */
    public static final double VEX_LIFE_PER_TIER = 0.25;

    private static final Identifier ELITE_HEALTH_ID = ProceduralDungeon.of("dungeon_elite_health");
    private static final Identifier ELITE_ARMOUR_ID = ProceduralDungeon.of("dungeon_elite_armour");

    private static final Identifier ARMOUR_ID = ProceduralDungeon.of("dungeon_armour");
    private static final Identifier SPEED_ID = ProceduralDungeon.of("dungeon_speed");
    private static final Identifier JUMP_ID = ProceduralDungeon.of("dungeon_jump");
    private static final Identifier STEP_ID = ProceduralDungeon.of("dungeon_step");
    private static final Identifier HEALTH_ID = ProceduralDungeon.of("dungeon_health");

    /** The undead: zombies and skeletons of every kind, which wear armour and move faster. */
    private static final Set<EntityType<?>> UNDEAD =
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

    private static final Set<EntityType<?>> SKELETONS =
            Set.of(
                    EntityTypes.SKELETON,
                    EntityTypes.STRAY,
                    EntityTypes.BOGGED,
                    EntityTypes.WITHER_SKELETON);

    private static final Set<EntityType<?>> ZOMBIES =
            Set.of(
                    EntityTypes.ZOMBIE,
                    EntityTypes.HUSK,
                    EntityTypes.DROWNED,
                    EntityTypes.ZOMBIFIED_PIGLIN,
                    EntityTypes.ZOMBIE_VILLAGER);

    private static final Set<EntityType<?>> SPIDERS =
            Set.of(EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER);

    /** Mobs that summon others, which keep their floor's tier for what they summon. */
    private static final Set<EntityType<?>> SUMMONERS = Set.of(EntityTypes.EVOKER);

    private DungeonMobEffects() {}

    /**
     * Applies {@code tier}'s mark to a mob a dungeon spawner has just finalized. A spawner that
     * names a {@code theme} also rolls elites from tier 3; one that names none (a test's, or a
     * caller's own) rolls none. A mob past the built tiers carries its tier, so the damage it deals
     * scales with it ({@link #scaledDamage}).
     */
    public static void apply(Mob mob, int tier, DungeonTheme theme, BlockPos spawner) {
        if (tier < 1) {
            return;
        }
        if (theme != null && tier >= ELITE_TIER && eliteChanceRoll(mob, eliteOneIn(tier)) == 0) {
            makeElite(mob, tier, theme, spawner);
        }
        if (SUMMONERS.contains(mob.getType()) || tier > ProceduralDungeonApi.MAX_BUILT_TIER) {
            mob.addTag(TIER_TAG_PREFIX + tier);
        }
        if (UNDEAD.contains(mob.getType())) {
            addArmour(mob, armourMark(mob, tier));
            addSpeed(mob, speedFor(tier));
        }
        addFlat(mob, Attributes.JUMP_STRENGTH, JUMP_ID, jumpFor(tier));
        addFlat(mob, Attributes.STEP_HEIGHT, STEP_ID, stepHeightMark(mob, tier));
        if (tier >= EFFECT_TIER && roll(mob) < effectChance(tier)) {
            if (SKELETONS.contains(mob.getType()) || SPIDERS.contains(mob.getType())) {
                addEffect(mob, MobEffects.SPEED, 0);
            } else if (ZOMBIES.contains(mob.getType()) || mob.getType() == EntityTypes.BLAZE) {
                addEffect(mob, MobEffects.STRENGTH, strengthAmplifier(tier));
            }
        }
        addHealth(mob, healthFor(tier));
    }

    /**
     * Gives a vex its summoner's floor mark: the tier's armour, its effect roll at {@link
     * #EFFECT_TIER} as a melee family's, and a longer life. Called once the evoker's spell has set
     * the vex's owner and life ({@code Evoker.java:260-262}); a vex read back from its data has no
     * owner yet at that point, and a marked one carries its tier tag, so neither is marked twice.
     */
    public static void markSummoned(Vex vex) {
        if (!(vex.getOwner() instanceof Mob owner) || tierTag(vex) > 0) {
            return;
        }
        int tier = tierOf(owner);
        if (tier < 1) {
            return;
        }
        vex.addTag(TIER_TAG_PREFIX + tier);
        addArmour(vex, armourMark(vex, tier));
        if (tier >= EFFECT_TIER && roll(vex) < effectChance(tier)) {
            addEffect(vex, MobEffects.STRENGTH, strengthAmplifier(tier));
        }
        addHealth(vex, healthFor(tier));
        VexAccessor life = (VexAccessor) vex;
        life.proceduralDungeon$setLimitedLifeTicks(
                vexLifeFor(life.proceduralDungeon$limitedLifeTicks(), tier));
    }

    /**
     * A summoned vex's life in ticks at {@code tier}, from the life vanilla gave it. Past the built
     * tiers it stays the deepest built tier's, so a deep evoker's vexes do not pile up.
     */
    public static int vexLifeFor(int life, int tier) {
        int scaled = Math.min(tier, ProceduralDungeonApi.MAX_BUILT_TIER);
        return (int)
                Math.round(life * (1.0 + VEX_LIFE_PER_TIER * Math.max(0, scaled - TRAIT_TIER)));
    }

    /** The floor tier {@code mob} carries in its tier tag or elite tag, or 0 for none. */
    public static int tierOf(Mob mob) {
        int tier = tierTag(mob);
        if (tier > 0) {
            return tier;
        }
        String elite = eliteTag(mob);
        String[] parts = elite == null ? new String[0] : elite.split("\\|");
        return parts.length > 1 ? parseTier(parts[1]) : 0;
    }

    private static int tierTag(Mob mob) {
        for (String tag : mob.entityTags()) {
            if (tag.startsWith(TIER_TAG_PREFIX)) {
                return parseTier(tag.substring(TIER_TAG_PREFIX.length()));
            }
        }
        return 0;
    }

    private static int parseTier(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    /** The armour a family's mobs wear at {@code tier}. */
    public static double armourFor(int tier) {
        if (tier > ProceduralDungeonApi.MAX_BUILT_TIER) {
            return ARMOUR_AT_TOP_TIER + ARMOUR_PER_DEEP_TIER * deepTiers(tier);
        }
        if (tier >= TOP_TIER) {
            return ARMOUR_AT_TOP_TIER;
        }
        return tier >= TRAIT_TIER ? ARMOUR_AT_TRAIT_TIER : 0.0;
    }

    /**
     * The armour mark {@code mob} gets at {@code tier}: {@link #armourFor} up to the built tiers,
     * and past them only what takes the mob's armour, its gear's included, to {@link
     * #USEFUL_ARMOUR}. A mob is marked before its first tick, and vanilla adds its gear's armour to
     * the attribute only on a tick (LivingEntity.java:2778), so the gear is counted from the items.
     */
    static double armourMark(Mob mob, int tier) {
        double built = armourFor(Math.min(tier, ProceduralDungeonApi.MAX_BUILT_TIER));
        double deep = armourFor(tier) - built;
        if (deep <= 0.0) {
            return built;
        }
        AttributeInstance armour = mob.getAttribute(Attributes.ARMOR);
        double worn = (armour == null ? 0.0 : armour.getValue()) + gearArmour(mob);
        return built + Math.clamp(USEFUL_ARMOUR - worn - built, 0.0, deep);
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

    /** The share of its base speed a family's mobs gain at {@code tier}. */
    public static double speedFor(int tier) {
        if (tier > ProceduralDungeonApi.MAX_BUILT_TIER) {
            return SPEED_AT_TOP_TIER + (MAX_SPEED - SPEED_AT_TOP_TIER) * approach(tier, SPEED_RATE);
        }
        if (tier >= TOP_TIER) {
            return SPEED_AT_TOP_TIER;
        }
        return tier >= TRAIT_TIER ? SPEED_AT_TRAIT_TIER : 0.0;
    }

    /** The jump strength a mob at {@code tier} gains. */
    public static double jumpFor(int tier) {
        return MAX_JUMP * approach(tier, JUMP_RATE);
    }

    /**
     * The step height a mob at {@code tier} steps up: vanilla's default up to the built tiers, then
     * on towards {@link #MAX_STEP_HEIGHT}.
     */
    public static double stepHeightFor(int tier) {
        double vanilla = Attributes.STEP_HEIGHT.value().getDefaultValue();
        return vanilla + (MAX_STEP_HEIGHT - vanilla) * approach(tier, STEP_RATE);
    }

    /** What {@code mob}'s own step height lacks of {@link #stepHeightFor} at {@code tier}. */
    private static double stepHeightMark(Mob mob, int tier) {
        AttributeInstance step = mob.getAttribute(Attributes.STEP_HEIGHT);
        return step == null ? 0.0 : Math.max(0.0, stepHeightFor(tier) - step.getBaseValue());
    }

    /**
     * The speed modifier {@code mob} chases a target at, for its goal's own {@code speedModifier}:
     * up to {@link #MAX_CHASE} more past the built tiers, but never past {@link #chaseLimit} and
     * never slower than the goal's.
     */
    public static double chaseModifier(Mob mob, double speedModifier) {
        int tier = tierOf(mob);
        if (deepTiers(tier) == 0) {
            return speedModifier;
        }
        double wanted = speedModifier * (1.0 + MAX_CHASE * approach(tier, CHASE_RATE));
        double limit = chaseLimit() / mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return Math.max(speedModifier, Math.min(wanted, limit));
    }

    /**
     * The move speed (attribute times goal modifier) a chasing deep mob stays under: {@link
     * #CHASE_SHARE_OF_SPRINT} of a sprinting player's ground speed. A mob's ground speed grows with
     * the square of its move speed, since setting its speed also sets its forward input to it
     * (Mob.java:441-444), where a player's input is 1; so the mob matches a player at the square
     * root of the player's speed.
     */
    static double chaseLimit() {
        double sprint =
                DefaultAttributes.getSupplier(EntityTypes.PLAYER)
                                .getBaseValue(Attributes.MOVEMENT_SPEED)
                        * (1.0 + SPRINT_BONUS);
        return Math.sqrt(CHASE_SHARE_OF_SPRINT * sprint);
    }

    /**
     * The ticks {@code mob} waits between attacks where vanilla waits {@code ticks}: past the built
     * tiers, from vanilla's on towards {@link #MIN_ATTACK_INTERVAL_SHARE} of it.
     */
    public static int attackInterval(Mob mob, int ticks) {
        int tier = tierOf(mob);
        if (deepTiers(tier) == 0) {
            return ticks;
        }
        double share = 1.0 - (1.0 - MIN_ATTACK_INTERVAL_SHARE) * approach(tier, ATTACK_RATE);
        return (int) Math.round(ticks * share);
    }

    /**
     * How far a deep curve has gone towards its limit at {@code tier}: 0 up to the built tiers,
     * then {@code 1 - rate^deep}, which grows every tier and never reaches 1.
     */
    private static double approach(int tier, double rate) {
        return 1.0 - Math.pow(rate, deepTiers(tier));
    }

    /** The share of a family's mobs at {@code tier} that spawn with its effect. */
    public static float effectChance(int tier) {
        if (tier < EFFECT_TIER) {
            return 0.0F;
        }
        return Math.min(1.0F, EFFECT_CHANCE + EFFECT_CHANCE_PER_DEEP_TIER * deepTiers(tier));
    }

    /**
     * The amplifier of the Strength a mob at {@code tier} spawns with: level I up to tier 9, then a
     * level for every {@link #TIERS_PER_STRENGTH_LEVEL} tiers. Vanilla clamps an amplifier to 255
     * (MobEffectInstance.java:81), level 256, which tier 1280 reaches.
     */
    public static int strengthAmplifier(int tier) {
        return Math.max(0, tier / TIERS_PER_STRENGTH_LEVEL - 1);
    }

    /** The share of its base health a mob at {@code tier} gains. */
    public static double healthFor(int tier) {
        return HEALTH_PER_DEEP_TIER * deepTiers(tier);
    }

    /**
     * One mob in this many at {@code tier} is an elite, from {@link #ELITE_TIER}: {@link
     * #ELITE_ONE_IN} up to the built tiers, {@link #ELITE_ONE_IN_PAST_BUILT} on the first tier past
     * them and one fewer each tier after, down to {@link #MIN_ELITE_ONE_IN}.
     */
    public static int eliteOneIn(int tier) {
        int deep = deepTiers(tier);
        return deep == 0
                ? ELITE_ONE_IN
                : Math.max(MIN_ELITE_ONE_IN, ELITE_ONE_IN_PAST_BUILT + 1 - deep);
    }

    /**
     * The damage a hit from {@code source} deals once its attacker's tier is counted: a mob marked
     * with a tier past the built tiers, directly or through its projectile, hits {@link
     * #DAMAGE_PER_DEEP_TIER} harder for each such tier. Everything else hits as it would.
     */
    public static float scaledDamage(DamageSource source, float damage) {
        if (!(source.getEntity() instanceof Mob mob)) {
            return damage;
        }
        int deep = deepTiers(tierOf(mob));
        return deep == 0 ? damage : (float) (damage * (1.0 + DAMAGE_PER_DEEP_TIER * deep));
    }

    /** How many tiers {@code tier} is past the deepest built tier. */
    private static int deepTiers(int tier) {
        return Math.max(0, tier - ProceduralDungeonApi.MAX_BUILT_TIER);
    }

    private static void addArmour(Mob mob, double armour) {
        AttributeInstance instance = mob.getAttribute(Attributes.ARMOR);
        if (armour <= 0.0 || instance == null) {
            return;
        }
        instance.addOrReplacePermanentModifier(
                new AttributeModifier(ARMOUR_ID, armour, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void addSpeed(Mob mob, double speed) {
        AttributeInstance instance = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed <= 0.0 || instance == null) {
            return;
        }
        instance.addOrReplacePermanentModifier(
                new AttributeModifier(
                        SPEED_ID, speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private static void addFlat(
            Mob mob, Holder<Attribute> attribute, Identifier id, double amount) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (amount <= 0.0 || instance == null) {
            return;
        }
        instance.addOrReplacePermanentModifier(
                new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void addHealth(Mob mob, double share) {
        AttributeInstance instance = mob.getAttribute(Attributes.MAX_HEALTH);
        if (share <= 0.0 || instance == null) {
            return;
        }
        instance.addOrReplacePermanentModifier(
                new AttributeModifier(
                        HEALTH_ID, share, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        mob.setHealth(mob.getMaxHealth());
    }

    private static void addEffect(Mob mob, Holder<MobEffect> effect) {
        addEffect(mob, effect, 0);
    }

    private static void addEffect(Mob mob, Holder<MobEffect> effect, int amplifier) {
        mob.addEffect(
                new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, amplifier));
    }

    /** Whether {@code mob} is an elite, from the tag {@link #makeElite} gives it. */
    public static boolean elite(Mob mob) {
        return eliteTag(mob) != null;
    }

    /** The {@code theme|tier|spawner} an elite carries, or null for an ordinary mob. */
    public static String eliteTag(Mob mob) {
        for (String tag : mob.entityTags()) {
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
    public static void makeElite(Mob mob, int tier, DungeonTheme theme, BlockPos spawner) {
        mob.addTag(
                ELITE_TAG_PREFIX + theme.getSerializedName() + "|" + tier + "|" + spawner.asLong());
        DungeonChampions.Kind kind = eliteKind(mob);
        DungeonChampions.dress(mob, kind, tier, theme.getName());
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.addOrReplacePermanentModifier(
                    new AttributeModifier(
                            ELITE_HEALTH_ID,
                            ELITE_HEALTH,
                            AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            mob.setHealth(mob.getMaxHealth());
        }
        AttributeInstance armour = mob.getAttribute(Attributes.ARMOR);
        if (armour != null) {
            armour.addOrReplacePermanentModifier(
                    new AttributeModifier(
                            ELITE_ARMOUR_ID, ELITE_ARMOUR, AttributeModifier.Operation.ADD_VALUE));
        }
        addEffect(mob, kind.effect);
    }

    /** The champion kind {@code mob}'s own UUID rolls, the same every time. */
    public static DungeonChampions.Kind eliteKind(Mob mob) {
        DungeonChampions.Kind[] kinds = DungeonChampions.Kind.values();
        return kinds[eliteRoll(mob, kinds.length)];
    }

    /** A roll from the mob's own UUID, so the same mob always makes the same roll. */
    private static float roll(Mob mob) {
        return RandomSource.create(seed(mob)).nextFloat();
    }

    /** One of {@code sides} from the mob's own UUID. */
    private static int eliteRoll(Mob mob, int sides) {
        return RandomSource.create(seed(mob) * 31L + 7L).nextInt(sides);
    }

    /** Whether the mob's own UUID makes it an elite: 0 for one mob in {@code oneIn}. */
    private static int eliteChanceRoll(Mob mob, int oneIn) {
        return RandomSource.create(seed(mob) * 17L + 3L).nextInt(oneIn);
    }

    private static long seed(Mob mob) {
        return mob.getUUID().getMostSignificantBits() ^ mob.getUUID().getLeastSignificantBits();
    }
}
