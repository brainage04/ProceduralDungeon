package com.github.brainage04.procedural_dungeon.api;

import com.github.brainage04.procedural_dungeon.api.impl.ApiDungeons;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.NotNull;

/**
 * The entry point for other mods: plan a dungeon, build it, follow and control the build, and keep
 * Procedural Dungeon's world-wide behaviour out of places that should not have it. Everything is
 * server-side and runs on the server thread unless a method says otherwise.
 *
 * <p>Compatible changes keep {@link #VERSION}; a change that breaks callers raises it. Procedural
 * Dungeon alone implements {@link IDungeonPlan} and {@link IDungeonHandle}: they may gain methods
 * in a compatible change, so callers must not implement them ({@link IDungeonListener} is the
 * caller's to implement and keeps default methods).
 */
public enum ProceduralDungeonApi {
    ;

    /** The API version this jar implements. */
    public static final int VERSION = 1;

    /**
     * The lowest tier {@link DungeonRequest#tier()} accepts. There is no highest: a tier above
     * {@link #MAX_BUILT_TIER} builds that tier's rooms, loot tables and branching, and its
     * spawners, guardians and puzzle rooms fight at the requested tier.
     */
    public static final int MIN_TIER = 1;

    /** The deepest tier with rooms, loot tables and branch limits of its own. */
    public static final int MAX_BUILT_TIER = 5;

    /** The jigsaw depths {@link DungeonRequest#depth()} accepts, inclusive. */
    public static final int MIN_DEPTH = 1;

    public static final int MAX_DEPTH = 20;

    /**
     * The room targets {@link DungeonRequest#rooms()} accepts besides 0, inclusive, at the built
     * tier that reaches furthest; {@link #maxRooms} gives each tier's own top, and a tier past
     * {@link #MAX_BUILT_TIER} has none. At {@link #MAX_DEPTH} about 90% of tier-5 seeds meet 100
     * (716 of 800 fresh seeds over all themes) and the rest leave the plan empty, so a caller
     * retries another seed; larger targets no longer fit the tier spread. A deep tier's target past
     * this widens the spread and deepens the jigsaw to fit ({@link #roomScale}).
     */
    public static final int MIN_ROOMS = 3;

    public static final int MAX_ROOMS = 100;

    /**
     * The largest room target each built tier accepts, tier 1 first. A tier's spread bounds how far
     * a dungeon can grow, so a narrow tier stops short of {@link #MAX_ROOMS}. Tiers 1-4: the
     * largest measured target (5-30 in steps of 5, then of 10 up to 100) that every theme met
     * within seeds 0-3 at {@link #MAX_DEPTH}; the next one was missed by some theme (tier 1 at 40:
     * 4 of 20 themes, tier 2 at 60: 4, tier 3 at 90: 1). Tier 5 met 100 on all 20 themes within
     * seeds 0-3 and on about 90% of fresh seeds; on fresh seeds every tier meets its cap 83-90% of
     * the time.
     */
    private static final int @NotNull [] MAX_ROOMS_BY_TIER = {30, 50, 80, 100, 100};

    private static final @NotNull List<String> THEMES =
            Arrays.stream(EnumDungeonTheme.values())
                    .filter(theme -> !theme.hidden)
                    .map(EnumDungeonTheme::getSerializedName)
                    .toList();

    /**
     * The largest room target a tier accepts: a built tier's own, and none past {@link
     * #MAX_BUILT_TIER} (Thomas, 16 Nov 2026: no caps on floors). A larger deep target is met by
     * fewer seeds: measured 16 Nov 2026 at tier 30 and {@link #MAX_DEPTH}, 16 seeds each on
     * cobblestone, sculk and nether_fortress, 150 rooms were met by 36 of 48 seeds, 200 by 30, 300
     * by 19, 500 by 10, 1,000 by 6, 2,000 by 3 and 3,000 by 1, every plan in at most 0.6 s. A seed
     * that misses logs the rooms its layout reached within its depth and spread, both widened by
     * {@link #roomScale} (median 865 rooms for a 2,000-room target), and plans nothing, so a caller
     * that needs a floor asks for a smaller target next.
     *
     * @throws IllegalArgumentException for a tier below {@link #MIN_TIER}
     */
    public static int maxRooms(final int tier) {
        return tier > MAX_BUILT_TIER ? Integer.MAX_VALUE : MAX_ROOMS_BY_TIER[builtTier(tier) - 1];
    }

    /**
     * How many times its tier's spread and its requested depth a plan of {@code rooms} rooms grows
     * by: 1 up to {@link #MAX_ROOMS}, which tier 5's spread and {@link #MAX_DEPTH} hold, and past
     * it the square root of the target over {@link #MAX_ROOMS}, so the area a layout may cover
     * grows with its rooms.
     */
    public static double roomScale(final int rooms) {
        return rooms <= MAX_ROOMS ? 1.0 : Math.sqrt(rooms / (double) MAX_ROOMS);
    }

    /**
     * The tier whose rooms, loot tables and branching a dungeon of {@code tier} is built from: the
     * tier itself up to {@link #MAX_BUILT_TIER}, and that tier above it.
     *
     * @throws IllegalArgumentException for a tier below {@link #MIN_TIER}
     */
    public static int builtTier(final int tier) {
        if (tier < MIN_TIER) {
            throw new IllegalArgumentException(
                    "Dungeon tier must be %d or more: %d".formatted(MIN_TIER, tier));
        }
        return Math.min(tier, MAX_BUILT_TIER);
    }

    /**
     * Every released theme name {@link #plan} accepts in {@link DungeonRequest#theme()}, such as
     * {@code "cobblestone"}, in a stable order. Each theme belongs to the Overworld, the Nether or
     * the End and is styled for it, but any theme can be built in any level. An unfinished theme
     * ({@code drowned_depths}) is left out, though {@link #plan} builds it when a request names it.
     */
    public static @NotNull List<String> themes() {
        return THEMES;
    }

    /**
     * The block a theme's own rock is made of, such as {@code minecraft:netherrack} for {@code
     * "nether_wastes"}: the theme's shape fallback, which a dungeon carved into a world of another
     * rock keeps its floors in. Empty for an unknown theme or one that declares no shapes.
     */
    public static @NotNull Optional<BlockState> themeGround(final @NotNull String theme) {
        return EnumDungeonTheme.find(theme)
                .map(found -> found.shapeReplacements)
                .map(EnumDungeonTheme.ShapeReplacementSpec::fallback)
                .flatMap(ProceduralDungeonApi::block);
    }

    private static @NotNull Optional<BlockState> block(final @NotNull String id) {
        final Identifier identifier = Identifier.tryParse(id);
        return identifier == null
                ? Optional.empty()
                : BuiltInRegistries.BLOCK.getOptional(identifier).map(Block::defaultBlockState);
    }

    /**
     * Compiles {@code request} off the server thread. The future completes on the server thread
     * with the plan, or empty when no layout fits the request's constraints (try another seed). The
     * plan depends only on the request, not on any world or position.
     *
     * @throws IllegalArgumentException for an unknown theme or an out-of-range tier, depth or room
     *     target
     */
    public static @NotNull CompletableFuture<Optional<IDungeonPlan>> plan(
            final @NotNull MinecraftServer server, final @NotNull DungeonRequest request) {
        return DungeonPlanner.plan(server, request);
    }

    /**
     * Starts placing {@code plan} in {@code level} with its start at {@code origin}: the start
     * room's entrance socket, or with {@link DungeonRequest#surfaceEntrance()} the foot of the
     * entrance shaft, which belongs at the surface. The build has its own id, chunk tickets and
     * lock records. It is placed over several ticks; a build that waits for chunks to load holds
     * them with its own tickets.
     *
     * @throws IllegalArgumentException when the moved plan does not fit the level's height
     */
    public static @NotNull IDungeonHandle build(
            final @NotNull ServerLevel level,
            final @NotNull IDungeonPlan plan,
            final @NotNull BlockPos origin,
            final @NotNull BuildOptions options) {
        return ApiDungeons.build(level, plan, origin, options);
    }

    /**
     * The build with this id, also after a restart for {@link BuildOptions#persistent()} builds,
     * until {@link #forget} drops it.
     */
    public static @NotNull Optional<IDungeonHandle> handle(
            final @NotNull ServerLevel level, final @NotNull UUID id) {
        return ApiDungeons.handle(level, id);
    }

    /**
     * Drops everything Procedural Dungeon keeps inside {@code box}: builds (running ones stop and
     * release their tickets), placement markers, lock, puzzle and key records, and its entities in
     * loaded chunks. That is every guardian, puzzle frame and mob one of its spawners made, at any
     * tier, since each mob carries its tier tag ({@code DungeonMobEffects#apply}). Placed blocks
     * stay, so call this before clearing or reusing the area.
     */
    public static void forget(final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        ApiDungeons.forget(level, box);
    }

    /**
     * Builds the same plan in the same place again: forgets the old build's bounds, then places
     * every piece afresh under a new id with the same options. Costs a full placement, not a
     * compile. The old handle is forgotten.
     */
    public static @NotNull IDungeonHandle reset(final @NotNull IDungeonHandle handle) {
        return ApiDungeons.reset(handle);
    }

    /** Adds a listener for the events of every API build. Listeners cannot be removed. */
    public static void listen(final @NotNull IDungeonListener listener) {
        ApiDungeons.listen(listener);
    }

    /**
     * Limits natural dungeon generation to the dimensions {@code enabled} accepts, on top of the
     * {@code procedural_dungeon:natural_generation} game rule. The default accepts every dimension;
     * the last call wins, and it may come before or after the server starts. The predicate runs on
     * worldgen threads, so it must be thread-safe. Chunks that already hold a dungeon start keep
     * it.
     */
    public static void naturalGeneration(final @NotNull Predicate<ResourceKey<Level>> enabled) {
        DungeonSwitches.setNaturalGeneration(enabled);
    }

    /**
     * Limits the mechanics that act outside dungeons (grindstone salvage, anvil over-max levels and
     * relic essence, Soulbound) to the levels {@code enabled} accepts. Grindstone salvage also
     * needs the {@code procedural_dungeon:grindstone_salvage} game rule. The default accepts every
     * level; the last call wins.
     */
    public static void globalMechanics(final @NotNull Predicate<ServerLevel> enabled) {
        DungeonSwitches.setGlobalMechanics(enabled);
    }

    /**
     * Chooses the loot table an elite mob rolls for its extra drop. An elite is one spawner mob in
     * twelve from tier 3; a player's kill of one pays out one roll of the table ProceduralDungeon
     * proposes ({@code procedural_dungeon:hallway_loot/<theme>/tier_<n>}) and at most {@code
     * DungeonElites.LOOT_KILLS_PER_SPAWNER} such rolls per spawner. The redirect receives the level
     * and the proposed table and returns the table to roll; one that does not exist rolls nothing.
     * The default rolls the proposal; the last call wins.
     */
    public static void eliteLoot(
            final @NotNull BiFunction<ServerLevel, ResourceKey<LootTable>, ResourceKey<LootTable>>
                            redirect) {
        DungeonSwitches.setEliteLoot(redirect);
    }
}
