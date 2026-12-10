package com.github.brainage04.procedural_dungeon.api;

import org.jetbrains.annotations.NotNull;

/**
 * What to plan. The layout depends only on these values, never on where the dungeon is built.
 *
 * @param theme theme name as {@code /generatedungeon} accepts it, for example {@code "cobblestone"}
 *     or {@code "procedural_dungeon:sculk"}
 * @param tier loot and difficulty tier, 1 or more: a tier above {@link
 *     ProceduralDungeonApi#MAX_BUILT_TIER} builds that tier's rooms and loot tables, and its
 *     spawners, guardians and puzzle rooms fight at this tier
 * @param depth jigsaw depth, 1 to 20: how far from the start the layout may grow; larger dungeons
 *     have more rooms. A room target past {@link ProceduralDungeonApi#MAX_ROOMS} deepens it by
 *     {@link ProceduralDungeonApi#roomScale}
 * @param seed layout seed; the same request always gives the same plan. A request without a room
 *     target whose seed fits no layout tries three seeds derived from it before it plans nothing
 * @param surfaceEntrance start with the theme's surface entrance shaft instead of the start room
 * @param rooms 0 for none, or a room target from {@link ProceduralDungeonApi#MIN_ROOMS} to the
 *     tier's {@link ProceduralDungeonApi#maxRooms} (30, 50, 80, 100 and 100 for tiers 1-5, no top
 *     past them): the plan holds exactly this many {@linkplain IDungeonPlan#rooms() rooms}, boss
 *     room and key vault included, or there is no plan for this seed: about 75-87% of seeds meet a
 *     built tier's cap (measured on 20 seeds for each theme), and fewer meet a larger deep target
 *     (see {@link ProceduralDungeonApi#maxRooms}), so a caller retries with another seed or a
 *     smaller target. A targeted plan grows with tier 5's branching whatever its tier, so the
 *     target sets its size within the tier's spread, widened by {@link
 *     ProceduralDungeonApi#roomScale} past {@link ProceduralDungeonApi#MAX_ROOMS}, and the tier its
 *     loot and difficulty; {@code depth} still bounds it, so a target normally comes with {@link
 *     ProceduralDungeonApi#MAX_DEPTH}.
 */
public record DungeonRequest(
        @NotNull String theme, int tier, int depth, long seed, boolean surfaceEntrance, int rooms) {
    /** A request without a room target: the layout grows until {@code depth}. */
    public DungeonRequest(
            final @NotNull String theme,
            final int tier,
            final int depth,
            final long seed,
            final boolean surfaceEntrance) {
        this(theme, tier, depth, seed, surfaceEntrance, 0);
    }
}
