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
    private static final Map<DungeonTheme, String> VETERANS = new LinkedHashMap<>();

    /** The mob each theme's pool gains from {@link #HEAVYWEIGHT_TIER}, without its namespace. */
    private static final Map<DungeonTheme, String> HEAVYWEIGHTS = new LinkedHashMap<>();

    static {
        veteran(DungeonTheme.COBBLESTONE, "husk");
        veteran(DungeonTheme.DEEPSLATE, "silverfish");
        veteran(DungeonTheme.SCULK, "cave_spider");
        veteran(DungeonTheme.DESERT_TOMB, "wither_skeleton");
        veteran(DungeonTheme.LUSH, "slime");
        veteran(DungeonTheme.DRIPSTONE, "silverfish");
        veteran(DungeonTheme.FROZEN, "bogged");
        veteran(DungeonTheme.OCEAN_RUIN, "drowned");
        veteran(DungeonTheme.AMETHYST_GEODE, "cave_spider");
        veteran(DungeonTheme.COPPER, "silverfish");
        veteran(DungeonTheme.STRONGHOLD, "witch");
        veteran(DungeonTheme.NETHER_WASTES, "blaze");
        veteran(DungeonTheme.CRIMSON_FOREST, "piglin_brute");
        veteran(DungeonTheme.WARPED_FOREST, "endermite");
        veteran(DungeonTheme.BASALT_DELTAS, "blaze");
        veteran(DungeonTheme.SOUL_SAND_VALLEY, "blaze");
        veteran(DungeonTheme.NETHER_FORTRESS, "piglin_brute");
        veteran(DungeonTheme.BASTION, "zombified_piglin");
        veteran(DungeonTheme.END_STONE, "enderman");
        veteran(DungeonTheme.END_CITY, "enderman");
        veteran(DungeonTheme.DROWNED_DEPTHS, "drowned");

        heavyweight(DungeonTheme.COBBLESTONE, "witch");
        heavyweight(DungeonTheme.DEEPSLATE, "witch");
        heavyweight(DungeonTheme.SCULK, "witch");
        heavyweight(DungeonTheme.DESERT_TOMB, "husk");
        heavyweight(DungeonTheme.LUSH, "witch");
        heavyweight(DungeonTheme.DRIPSTONE, "cave_spider");
        heavyweight(DungeonTheme.FROZEN, "stray");
        heavyweight(DungeonTheme.OCEAN_RUIN, "guardian");
        heavyweight(DungeonTheme.AMETHYST_GEODE, "silverfish");
        heavyweight(DungeonTheme.COPPER, "cave_spider");
        heavyweight(DungeonTheme.STRONGHOLD, "silverfish");
        heavyweight(DungeonTheme.NETHER_WASTES, "wither_skeleton");
        heavyweight(DungeonTheme.CRIMSON_FOREST, "blaze");
        heavyweight(DungeonTheme.WARPED_FOREST, "enderman");
        heavyweight(DungeonTheme.BASALT_DELTAS, "magma_cube");
        heavyweight(DungeonTheme.SOUL_SAND_VALLEY, "wither_skeleton");
        heavyweight(DungeonTheme.NETHER_FORTRESS, "blaze");
        heavyweight(DungeonTheme.BASTION, "piglin_brute");
        heavyweight(DungeonTheme.END_STONE, "endermite");
        heavyweight(DungeonTheme.END_CITY, "endermite");
        heavyweight(DungeonTheme.DROWNED_DEPTHS, "guardian");
    }

    private DungeonMobTiers() {}

    /**
     * The weighted pool a spawner of {@code theme} rolls from at {@code tier}: the theme's own
     * pool, plus its veteran from {@link #VETERAN_TIER}, its heavyweight from {@link
     * #HEAVYWEIGHT_TIER} and each of its tier mobs from that mob's own tier. Past the built tiers
     * the veteran and the heavyweight weigh more, so deep floors roll them more often.
     */
    public static List<DungeonTheme.WeightedEntitySpec> pool(
            final DungeonTheme theme, final int tier) {
        final List<DungeonTheme.WeightedEntitySpec> pool =
                new ArrayList<>(theme.profile.spawnerMobs());
        if (tier >= VETERAN_TIER) {
            add(pool, VETERANS.get(theme), veteranWeight(tier));
        }
        if (tier >= HEAVYWEIGHT_TIER) {
            add(pool, HEAVYWEIGHTS.get(theme), heavyweightWeight(tier));
        }
        for (DungeonTheme.TieredEntitySpec mob : theme.profile.tierMobs()) {
            if (tier >= mob.minTier()) {
                addEntity(pool, mob.mob());
            }
        }
        return List.copyOf(pool);
    }

    /** The theme's veteran, or null for a theme without one. */
    public static String veteran(final DungeonTheme theme) {
        return VETERANS.get(theme);
    }

    /** The theme's heavyweight, or null for a theme without one. */
    public static String heavyweight(final DungeonTheme theme) {
        return HEAVYWEIGHTS.get(theme);
    }

    private static void add(
            final List<DungeonTheme.WeightedEntitySpec> pool, final String mob, final int weight) {
        if (mob == null) {
            return;
        }
        addEntity(pool, new DungeonTheme.WeightedEntitySpec("minecraft:" + mob, weight));
    }

    private static void addEntity(
            final List<DungeonTheme.WeightedEntitySpec> pool,
            final DungeonTheme.WeightedEntitySpec mob) {
        for (int index = 0; index < pool.size(); index++) {
            final DungeonTheme.WeightedEntitySpec spec = pool.get(index);
            if (spec.sameMob(mob)) {
                pool.set(index, spec.withWeight(spec.weight() + mob.weight()));
                return;
            }
        }
        pool.add(mob);
    }

    private static void veteran(final DungeonTheme theme, final String mob) {
        VETERANS.put(theme, mob);
    }

    private static void heavyweight(final DungeonTheme theme, final String mob) {
        HEAVYWEIGHTS.put(theme, mob);
    }
}
