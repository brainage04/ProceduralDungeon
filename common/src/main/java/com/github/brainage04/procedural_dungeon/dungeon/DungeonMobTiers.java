package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The mob pool a dungeon spawner rolls from at a given tier.
 *
 * <p>A theme's own pool (its {@code spawner_mobs} in themes.json) is what every tier rolls from.
 * Each theme adds a <em>veteran</em> from tier 3 and a <em>heavyweight</em> from tier 4, which is
 * the cheapest way to make a deep floor read as a different fight: the base pool stays, and one or
 * two mobs of the theme's own family join it with a low weight. A theme may also list {@code
 * tier_mobs} in themes.json, each with its own {@code min_tier}: mob types its shallow floors never
 * show, such as a stronghold's vindicators and evokers. A mob that is already in the pool has its
 * weight raised instead of being listed twice.
 */
public final class DungeonMobTiers {
    /** The first tier whose pool holds the theme's veteran. */
    public static final int VETERAN_TIER = 3;

    /** The weight a veteran joins its theme's pool with. */
    public static final int VETERAN_WEIGHT = 2;

    /** The first tier whose pool holds the theme's heavyweight. */
    public static final int HEAVYWEIGHT_TIER = 4;

    /** The weight a heavyweight joins its theme's pool with. */
    public static final int HEAVYWEIGHT_WEIGHT = 1;

    /**
     * The weight a veteran gains past the built tiers: 3 at tiers 6-8, then one more every two
     * tiers, with no top.
     */
    public static int veteranWeight(final int tier) {
        final int deep = tier - ProceduralDungeonApi.MAX_BUILT_TIER;
        return deep <= 0 ? VETERAN_WEIGHT : VETERAN_WEIGHT + 1 + Math.max(0, deep - 2) / 2;
    }

    /**
     * The weight a heavyweight gains past the built tiers: 2 at tiers 6-7, 3 at 8-9, and one more
     * every two tiers, with no top.
     */
    public static int heavyweightWeight(final int tier) {
        final int deep = tier - ProceduralDungeonApi.MAX_BUILT_TIER;
        return deep <= 0 ? HEAVYWEIGHT_WEIGHT : HEAVYWEIGHT_WEIGHT + (deep + 1) / 2;
    }

    /** The mob each theme's pool gains from {@link #VETERAN_TIER}, without its namespace. */
    private static final Map<EnumDungeonTheme, String> VETERANS = new LinkedHashMap<>();

    /** The mob each theme's pool gains from {@link #HEAVYWEIGHT_TIER}, without its namespace. */
    private static final Map<EnumDungeonTheme, String> HEAVYWEIGHTS = new LinkedHashMap<>();

    static {
        veteran(EnumDungeonTheme.COBBLESTONE, "husk");
        veteran(EnumDungeonTheme.DEEPSLATE, "silverfish");
        veteran(EnumDungeonTheme.SCULK, "cave_spider");
        veteran(EnumDungeonTheme.DESERT_TOMB, "wither_skeleton");
        veteran(EnumDungeonTheme.LUSH, "slime");
        veteran(EnumDungeonTheme.DRIPSTONE, "silverfish");
        veteran(EnumDungeonTheme.FROZEN, "bogged");
        veteran(EnumDungeonTheme.OCEAN_RUIN, "drowned");
        veteran(EnumDungeonTheme.AMETHYST_GEODE, "cave_spider");
        veteran(EnumDungeonTheme.COPPER, "silverfish");
        veteran(EnumDungeonTheme.STRONGHOLD, "witch");
        veteran(EnumDungeonTheme.NETHER_WASTES, "blaze");
        veteran(EnumDungeonTheme.CRIMSON_FOREST, "piglin_brute");
        veteran(EnumDungeonTheme.WARPED_FOREST, "endermite");
        veteran(EnumDungeonTheme.BASALT_DELTAS, "blaze");
        veteran(EnumDungeonTheme.SOUL_SAND_VALLEY, "blaze");
        veteran(EnumDungeonTheme.NETHER_FORTRESS, "piglin_brute");
        veteran(EnumDungeonTheme.BASTION, "zombified_piglin");
        veteran(EnumDungeonTheme.END_STONE, "enderman");
        veteran(EnumDungeonTheme.END_CITY, "enderman");
        veteran(EnumDungeonTheme.DROWNED_DEPTHS, "drowned");

        heavyweight(EnumDungeonTheme.COBBLESTONE, "witch");
        heavyweight(EnumDungeonTheme.DEEPSLATE, "witch");
        heavyweight(EnumDungeonTheme.SCULK, "witch");
        heavyweight(EnumDungeonTheme.DESERT_TOMB, "husk");
        heavyweight(EnumDungeonTheme.LUSH, "witch");
        heavyweight(EnumDungeonTheme.DRIPSTONE, "cave_spider");
        heavyweight(EnumDungeonTheme.FROZEN, "stray");
        heavyweight(EnumDungeonTheme.OCEAN_RUIN, "guardian");
        heavyweight(EnumDungeonTheme.AMETHYST_GEODE, "silverfish");
        heavyweight(EnumDungeonTheme.COPPER, "cave_spider");
        heavyweight(EnumDungeonTheme.STRONGHOLD, "silverfish");
        heavyweight(EnumDungeonTheme.NETHER_WASTES, "wither_skeleton");
        heavyweight(EnumDungeonTheme.CRIMSON_FOREST, "blaze");
        heavyweight(EnumDungeonTheme.WARPED_FOREST, "enderman");
        heavyweight(EnumDungeonTheme.BASALT_DELTAS, "magma_cube");
        heavyweight(EnumDungeonTheme.SOUL_SAND_VALLEY, "wither_skeleton");
        heavyweight(EnumDungeonTheme.NETHER_FORTRESS, "blaze");
        heavyweight(EnumDungeonTheme.BASTION, "piglin_brute");
        heavyweight(EnumDungeonTheme.END_STONE, "endermite");
        heavyweight(EnumDungeonTheme.END_CITY, "endermite");
        heavyweight(EnumDungeonTheme.DROWNED_DEPTHS, "guardian");
    }

    private DungeonMobTiers() {}

    /**
     * The weighted pool a spawner of {@code theme} rolls from at {@code tier}: the theme's own
     * pool, plus its veteran from {@link #VETERAN_TIER}, its heavyweight from {@link
     * #HEAVYWEIGHT_TIER} and each of its tier mobs from that mob's own tier. Past the built tiers
     * the veteran and the heavyweight weigh more, so deep floors roll them more often.
     */
    public static List<EnumDungeonTheme.WeightedEntitySpec> pool(
            final EnumDungeonTheme theme, final int tier) {
        final List<EnumDungeonTheme.WeightedEntitySpec> pool =
                new ArrayList<>(theme.profile.spawnerMobs());
        if (tier >= VETERAN_TIER) {
            add(pool, VETERANS.get(theme), veteranWeight(tier));
        }
        if (tier >= HEAVYWEIGHT_TIER) {
            add(pool, HEAVYWEIGHTS.get(theme), heavyweightWeight(tier));
        }
        for (EnumDungeonTheme.TieredEntitySpec mob : theme.profile.tierMobs()) {
            if (tier >= mob.minTier()) {
                addEntity(pool, mob.mob());
            }
        }
        return List.copyOf(pool);
    }

    /** The theme's veteran, or null for a theme without one. */
    public static String veteran(final EnumDungeonTheme theme) {
        return VETERANS.get(theme);
    }

    /** The theme's heavyweight, or null for a theme without one. */
    public static String heavyweight(final EnumDungeonTheme theme) {
        return HEAVYWEIGHTS.get(theme);
    }

    private static void add(
            final List<EnumDungeonTheme.WeightedEntitySpec> pool,
            final String mob,
            final int weight) {
        if (mob == null) {
            return;
        }
        addEntity(pool, new EnumDungeonTheme.WeightedEntitySpec("minecraft:" + mob, weight));
    }

    private static void addEntity(
            final List<EnumDungeonTheme.WeightedEntitySpec> pool,
            final EnumDungeonTheme.WeightedEntitySpec mob) {
        for (int index = 0; index < pool.size(); index++) {
            final EnumDungeonTheme.WeightedEntitySpec spec = pool.get(index);
            if (spec.sameMob(mob)) {
                pool.set(index, spec.withWeight(spec.weight() + mob.weight()));
                return;
            }
        }
        pool.add(mob);
    }

    private static void veteran(final EnumDungeonTheme theme, final String mob) {
        VETERANS.put(theme, mob);
    }

    private static void heavyweight(final EnumDungeonTheme theme, final String mob) {
        HEAVYWEIGHTS.put(theme, mob);
    }
}
