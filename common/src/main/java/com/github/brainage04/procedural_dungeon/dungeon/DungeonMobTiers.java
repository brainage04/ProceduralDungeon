package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
public enum DungeonMobTiers {
    ;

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
    private static final @NotNull Map<EnumDungeonTheme, String> VETERANS =
            Map.ofEntries(
                    Map.entry(EnumDungeonTheme.COBBLESTONE, "husk"),
                    Map.entry(EnumDungeonTheme.DEEPSLATE, "silverfish"),
                    Map.entry(EnumDungeonTheme.SCULK, "cave_spider"),
                    Map.entry(EnumDungeonTheme.DESERT_TOMB, "wither_skeleton"),
                    Map.entry(EnumDungeonTheme.LUSH, "slime"),
                    Map.entry(EnumDungeonTheme.DRIPSTONE, "silverfish"),
                    Map.entry(EnumDungeonTheme.FROZEN, "bogged"),
                    Map.entry(EnumDungeonTheme.OCEAN_RUIN, "drowned"),
                    Map.entry(EnumDungeonTheme.AMETHYST_GEODE, "cave_spider"),
                    Map.entry(EnumDungeonTheme.COPPER, "silverfish"),
                    Map.entry(EnumDungeonTheme.STRONGHOLD, "witch"),
                    Map.entry(EnumDungeonTheme.NETHER_WASTES, "blaze"),
                    Map.entry(EnumDungeonTheme.CRIMSON_FOREST, "piglin_brute"),
                    Map.entry(EnumDungeonTheme.WARPED_FOREST, "endermite"),
                    Map.entry(EnumDungeonTheme.BASALT_DELTAS, "blaze"),
                    Map.entry(EnumDungeonTheme.SOUL_SAND_VALLEY, "blaze"),
                    Map.entry(EnumDungeonTheme.NETHER_FORTRESS, "piglin_brute"),
                    Map.entry(EnumDungeonTheme.BASTION, "zombified_piglin"),
                    Map.entry(EnumDungeonTheme.END_STONE, "enderman"),
                    Map.entry(EnumDungeonTheme.END_CITY, "enderman"),
                    Map.entry(EnumDungeonTheme.DROWNED_DEPTHS, "drowned"));

    /** The mob each theme's pool gains from {@link #HEAVYWEIGHT_TIER}, without its namespace. */
    private static final @NotNull Map<EnumDungeonTheme, String> HEAVYWEIGHTS =
            Map.ofEntries(
                    Map.entry(EnumDungeonTheme.COBBLESTONE, "witch"),
                    Map.entry(EnumDungeonTheme.DEEPSLATE, "witch"),
                    Map.entry(EnumDungeonTheme.SCULK, "witch"),
                    Map.entry(EnumDungeonTheme.DESERT_TOMB, "husk"),
                    Map.entry(EnumDungeonTheme.LUSH, "witch"),
                    Map.entry(EnumDungeonTheme.DRIPSTONE, "cave_spider"),
                    Map.entry(EnumDungeonTheme.FROZEN, "stray"),
                    Map.entry(EnumDungeonTheme.OCEAN_RUIN, "guardian"),
                    Map.entry(EnumDungeonTheme.AMETHYST_GEODE, "silverfish"),
                    Map.entry(EnumDungeonTheme.COPPER, "cave_spider"),
                    Map.entry(EnumDungeonTheme.STRONGHOLD, "silverfish"),
                    Map.entry(EnumDungeonTheme.NETHER_WASTES, "wither_skeleton"),
                    Map.entry(EnumDungeonTheme.CRIMSON_FOREST, "blaze"),
                    Map.entry(EnumDungeonTheme.WARPED_FOREST, "enderman"),
                    Map.entry(EnumDungeonTheme.BASALT_DELTAS, "magma_cube"),
                    Map.entry(EnumDungeonTheme.SOUL_SAND_VALLEY, "wither_skeleton"),
                    Map.entry(EnumDungeonTheme.NETHER_FORTRESS, "blaze"),
                    Map.entry(EnumDungeonTheme.BASTION, "piglin_brute"),
                    Map.entry(EnumDungeonTheme.END_STONE, "endermite"),
                    Map.entry(EnumDungeonTheme.END_CITY, "endermite"),
                    Map.entry(EnumDungeonTheme.DROWNED_DEPTHS, "guardian"));

    /**
     * The weighted pool a spawner of {@code theme} rolls from at {@code tier}: the theme's own
     * pool, plus its veteran from {@link #VETERAN_TIER}, its heavyweight from {@link
     * #HEAVYWEIGHT_TIER} and each of its tier mobs from that mob's own tier. Past the built tiers
     * the veteran and the heavyweight weigh more, so deep floors roll them more often.
     */
    public static @NotNull List<EnumDungeonTheme.WeightedEntitySpec> pool(
            final @NotNull EnumDungeonTheme theme, final int tier) {
        final List<EnumDungeonTheme.WeightedEntitySpec> pool =
                new ArrayList<>(theme.profile.spawnerMobs());
        if (tier >= VETERAN_TIER) {
            add(pool, VETERANS.get(theme), veteranWeight(tier));
        }
        if (tier >= HEAVYWEIGHT_TIER) {
            add(pool, HEAVYWEIGHTS.get(theme), heavyweightWeight(tier));
        }
        for (final EnumDungeonTheme.TieredEntitySpec mob : theme.profile.tierMobs()) {
            if (tier >= mob.minTier()) {
                addEntity(pool, mob.mob());
            }
        }
        return List.copyOf(pool);
    }

    /** The theme's veteran, or null for a theme without one. */
    public static @Nullable String veteran(final @NotNull EnumDungeonTheme theme) {
        return VETERANS.get(theme);
    }

    /** The theme's heavyweight, or null for a theme without one. */
    public static @Nullable String heavyweight(final @NotNull EnumDungeonTheme theme) {
        return HEAVYWEIGHTS.get(theme);
    }

    private static void add(
            final @NotNull List<EnumDungeonTheme.WeightedEntitySpec> pool,
            final @Nullable String mob,
            final int weight) {
        if (mob == null) {
            return;
        }
        addEntity(pool, new EnumDungeonTheme.WeightedEntitySpec("minecraft:" + mob, weight));
    }

    private static void addEntity(
            final @NotNull List<EnumDungeonTheme.WeightedEntitySpec> pool,
            final @NotNull EnumDungeonTheme.WeightedEntitySpec mob) {
        for (int index = 0; index < pool.size(); index++) {
            final EnumDungeonTheme.WeightedEntitySpec spec = pool.get(index);
            if (spec.sameMob(mob)) {
                pool.set(index, spec.withWeight(spec.weight() + mob.weight()));
                return;
            }
        }
        pool.add(mob);
    }
}
