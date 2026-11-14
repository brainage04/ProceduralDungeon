package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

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

    /** The tier whose mobs may spawn with their family's effect. */
    public static final int EFFECT_TIER = 4;

    /** The share of a family's mobs that spawn with its effect. */
    public static final float EFFECT_CHANCE = 0.1F;

    /** The first tier whose mobs may spawn as an elite. */
    public static final int ELITE_TIER = 3;

    /** One mob in this many spawns is an elite, from {@link #ELITE_TIER}. */
    public static final int ELITE_ONE_IN = 12;

    /** The tag an elite carries: its theme, tier and spawner as {@code theme|tier|spawner}. */
    public static final String ELITE_TAG_PREFIX = ProceduralDungeon.MOD_ID + ".dungeon_elite=";

    /** Health an elite adds, as a share of its maximum. */
    public static final double ELITE_HEALTH = 0.5;

    /** Armour an elite adds. */
    public static final double ELITE_ARMOUR = 2.0;

    private static final Identifier ELITE_HEALTH_ID = ProceduralDungeon.of("dungeon_elite_health");
    private static final Identifier ELITE_ARMOUR_ID = ProceduralDungeon.of("dungeon_elite_armour");

    private static final Identifier ARMOUR_ID = ProceduralDungeon.of("dungeon_armour");
    private static final Identifier SPEED_ID = ProceduralDungeon.of("dungeon_speed");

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

    private DungeonMobEffects() {}

    /**
     * Applies {@code tier}'s mark to a mob a dungeon spawner has just finalized. A spawner that
     * names a {@code theme} also rolls elites from tier 3; one that names none (a test's, or a
     * caller's own) rolls none.
     */
    public static void apply(Mob mob, int tier, DungeonTheme theme, BlockPos spawner) {
        if (tier < 1) {
            return;
        }
        if (theme != null && tier >= ELITE_TIER && eliteRoll(mob) == 0) {
            makeElite(mob, tier, theme, spawner);
        }
        if (UNDEAD.contains(mob.getType())) {
            addArmour(mob, armourFor(tier));
            addSpeed(mob, speedFor(tier));
        }
        if (tier >= EFFECT_TIER && roll(mob) < EFFECT_CHANCE) {
            if (SKELETONS.contains(mob.getType()) || SPIDERS.contains(mob.getType())) {
                addEffect(mob, MobEffects.SPEED);
            } else if (ZOMBIES.contains(mob.getType()) || mob.getType() == EntityTypes.BLAZE) {
                addEffect(mob, MobEffects.STRENGTH);
            }
        }
    }

    /** The armour a family's mobs wear at {@code tier}. */
    public static double armourFor(int tier) {
        if (tier >= TOP_TIER) {
            return ARMOUR_AT_TOP_TIER;
        }
        return tier >= TRAIT_TIER ? ARMOUR_AT_TRAIT_TIER : 0.0;
    }

    /** The share of its base speed a family's mobs gain at {@code tier}. */
    public static double speedFor(int tier) {
        if (tier >= TOP_TIER) {
            return SPEED_AT_TOP_TIER;
        }
        return tier >= TRAIT_TIER ? SPEED_AT_TRAIT_TIER : 0.0;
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

    private static void addEffect(Mob mob, Holder<MobEffect> effect) {
        mob.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0));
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

    /** Whether the mob's own UUID makes it an elite. */
    private static int eliteRoll(Mob mob) {
        return RandomSource.create(seed(mob) * 17L + 3L).nextInt(ELITE_ONE_IN);
    }

    private static long seed(Mob mob) {
        return mob.getUUID().getMostSignificantBits() ^ mob.getUUID().getLeastSignificantBits();
    }
}
