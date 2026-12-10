package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.BuildOptions;
import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.IDungeonHandle;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.api.impl.CompiledPlan;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.worldgen.structure.EnumDungeonPieceKind;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

/**
 * No dungeon floor has a dead end (owner, 29 Oct and 3 Nov 2026): every corridor and staircase
 * leads on to a room, a hallway-end nook or a spawner corridor, no doorway opens onto the rock
 * around the dungeon, and no corridor runs on past its last way out. Rooms, nooks and spawner
 * corridors are destinations and may have one way in.
 */
public final class DeadEndGameTests {
    private static final int SEEDS = 3;

    private DeadEndGameTests() {}

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "dead_ends_every_passage_leads_to_a_destination",
                        DeadEndGameTests::everyPassageLeadsToADestination),
                new DungeonGameTestSuite.TestCase(
                        "dead_ends_lock_plan_points_at_kept_pieces",
                        DeadEndGameTests::lockPlanPointsAtKeptPieces),
                new DungeonGameTestSuite.TestCase(
                        "dead_ends_placed_floors_have_no_blind_doorway_or_stub",
                        DeadEndGameTests::placedFloorsHaveNoBlindDoorwayOrStub),
                new DungeonGameTestSuite.TestCase(
                        "dead_ends_staged_builds_have_no_blind_doorway_or_stub",
                        DeadEndGameTests::stagedBuildsHaveNoBlindDoorwayOrStub));
    }

    /**
     * Over every theme, tier and three seeds, with and without a room target: no plain corridor or
     * staircase of a compiled layout is without a child that is not a trap, so following any
     * passage reaches a destination; a trap sits on a corridor the layout keeps. A seed with no
     * layout for its target is skipped.
     */
    public static void everyPassageLeadsToADestination(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        int plans = 0;
        final List<String> faults = new ArrayList<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (int tier = ProceduralDungeonApi.MIN_TIER;
                    tier <= ProceduralDungeonApi.MAX_BUILT_TIER;
                    tier++) {
                final int[][] requests = {
                    {8, 0},
                    {
                        ProceduralDungeonApi.MAX_DEPTH,
                        Math.min(20, ProceduralDungeonApi.maxRooms(tier))
                    }
                };
                for (final int[] request : requests) {
                    for (long seed = 0; seed < SEEDS; seed++) {
                        final Optional<IDungeonPlan> plan =
                                DungeonPlanner.planNow(
                                        level.getServer(),
                                        new DungeonRequest(
                                                theme.getSerializedName(),
                                                tier,
                                                request[0],
                                                seed,
                                                false,
                                                request[1]));
                        if (plan.isEmpty()) {
                            continue;
                        }
                        plans++;
                        final StagedDungeonLayout layout = ((CompiledPlan) plan.get()).layout();
                        final List<StagedDungeonPieceSpec> pieces = layout.pieces();
                        final List<Integer> parents = layout.parents();
                        final boolean[] leadsOn = new boolean[pieces.size()];
                        for (int piece = 0; piece < pieces.size(); piece++) {
                            final int parent = parents.get(piece);
                            final EnumDungeonPieceKind kind =
                                    EnumDungeonPieceKind.of(pieces.get(piece).element());
                            if (parent >= 0 && kind != EnumDungeonPieceKind.TRAP) {
                                leadsOn[parent] = true;
                            }
                            if (kind == EnumDungeonPieceKind.TRAP
                                    && (parent < 0
                                            || EnumDungeonPieceKind.of(pieces.get(parent).element())
                                                    != EnumDungeonPieceKind.CORRIDOR)) {
                                faults.add(
                                        "%s tier %d seed %d: trap %s is not on a corridor"
                                                .formatted(
                                                        theme.getSerializedName(),
                                                        tier,
                                                        seed,
                                                        name(pieces.get(piece))));
                            }
                        }
                        for (int piece = 0; piece < pieces.size(); piece++) {
                            final EnumDungeonPieceKind kind =
                                    EnumDungeonPieceKind.of(pieces.get(piece).element());
                            if ((kind == EnumDungeonPieceKind.CORRIDOR
                                            || kind == EnumDungeonPieceKind.STAIRS)
                                    && !leadsOn[piece]) {
                                faults.add(
                                        "%s tier %d depth %d rooms %d seed %d: %s at %s leads nowhere"
                                                .formatted(
                                                        theme.getSerializedName(),
                                                        tier,
                                                        request[0],
                                                        request[1],
                                                        seed,
                                                        name(pieces.get(piece)),
                                                        pieces.get(piece).boundingBox()));
                            }
                        }
                        if (request[1] > 0 && plan.get().rooms() != request[1]) {
                            faults.add(
                                    "%s tier %d seed %d asked for %d rooms and got %d"
                                            .formatted(
                                                    theme.getSerializedName(),
                                                    tier,
                                                    seed,
                                                    request[1],
                                                    plan.get().rooms()));
                        }
                    }
                }
            }
        }
        helper.assertTrue(
                faults.isEmpty(),
                faults.size() + " dead ends: " + faults.subList(0, Math.min(10, faults.size())));
        helper.assertTrue(plans > 400, "Too few plans compiled to test every theme: " + plans);
        helper.succeed();
    }

    /**
     * Every lock record names a block inside a piece the layout still holds: the passages are cut
     * before the lock plan is made, so no chest, key source, door or guarded room can point at a
     * removed piece. A plan always has its boss key vault, so the check is not empty.
     */
    public static void lockPlanPointsAtKeptPieces(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        int plans = 0;
        for (int tier = ProceduralDungeonApi.MIN_TIER;
                tier <= ProceduralDungeonApi.MAX_BUILT_TIER;
                tier++) {
            for (long seed = 0; seed < SEEDS; seed++) {
                final Optional<IDungeonPlan> plan =
                        DungeonPlanner.planNow(
                                level.getServer(),
                                new DungeonRequest(
                                        "cobblestone",
                                        tier,
                                        ProceduralDungeonApi.MAX_DEPTH,
                                        seed,
                                        false,
                                        Math.min(20, ProceduralDungeonApi.maxRooms(tier))));
                if (plan.isEmpty()) {
                    continue;
                }
                plans++;
                final StagedDungeonLayout layout = ((CompiledPlan) plan.get()).layout();
                final List<BoundingBox> kept =
                        layout.pieces().stream().map(StagedDungeonPieceSpec::boundingBox).toList();
                final String where = "tier %d seed %d".formatted(tier, seed);
                final DungeonLockPlan locks = layout.lockPlan();
                helper.assertTrue(
                        !locks.keySources().isEmpty(),
                        where + " has no key source: the boss key vault must be kept");
                for (final long lockedChest : locks.lockedChests()) {
                    inside(helper, kept, lockedChest, where + " locked chest");
                }
                for (final DungeonLockPlan.KeySource source : locks.keySources()) {
                    inside(helper, kept, source.pos(), where + " key source");
                }
                for (final DungeonLockPlan.Door door : locks.doors()) {
                    inside(helper, kept, door.pos(), where + " door");
                }
                for (final DungeonLockPlan.GuardedRoom room : locks.rooms()) {
                    inside(helper, kept, room.door(), where + " guarded room door");
                    for (final long chest : room.rewardChests()) {
                        inside(helper, kept, chest, where + " guarded room chest");
                    }
                    helper.assertTrue(
                            kept.stream().anyMatch(box -> contains(box, room.box())),
                            "%s guarded room box %s is not a kept piece"
                                    .formatted(where, room.box()));
                }
            }
        }
        helper.assertTrue(plans > 5, "Too few plans compiled to test lock records: " + plans);
        helper.succeed();
    }

    /**
     * A floor of every theme at tiers 3, 4 and 5 is carved into stone and placed, then read back by
     * {@link #checkPieces}. Tiers 1 and 2 build from the same pieces, and the larger floors are
     * where a rotted cell in the corner of a corridor's doorway would keep the stone and cut that
     * corner off the opening.
     */
    public static void placedFloorsHaveNoBlindDoorwayOrStub(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        int passages = 0;
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (final EnumDungeonTier tier :
                    new EnumDungeonTier[] {
                        EnumDungeonTier.TIER_3, EnumDungeonTier.TIER_4, EnumDungeonTier.TIER_5
                    }) {
                final StagedDungeonLayout layout = PlacedFloors.placeFloor(level, theme, tier);
                passages += checkPieces(level, theme, layout.pieces(), faults);
            }
        }
        helper.assertTrue(
                faults.isEmpty(),
                faults.size() + " dead ends: " + faults.subList(0, Math.min(12, faults.size())));
        helper.assertTrue(passages > 40, "Too few corridors and staircases placed: " + passages);
        helper.succeed();
    }

    /**
     * Dungeons built the way Dungeon Crawl and natural generation build them, planned through the
     * API and placed by the staged job a part at a time, into stone carved round every piece: the
     * job must close the same doorways and stubs as a whole-floor placement, read back by {@link
     * #checkPieces}.
     */
    public static void stagedBuildsHaveNoBlindDoorwayOrStub(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final String[] themes = {"nether_wastes", "deepslate", "frozen"};
        final IDungeonHandle[] built = new IDungeonHandle[themes.length];
        final List<List<StagedDungeonPieceSpec>> placed = new ArrayList<>();
        for (int i = 0; i < themes.length; i++) {
            final IDungeonPlan plan =
                    DungeonPlanner.planNow(
                                    level.getServer(),
                                    new DungeonRequest(themes[i], 2, 12, 7L + i, false))
                            .orElseThrow();
            final BlockPos origin = new BlockPos(-20480 - i * 4096, 40, 20480);
            final BlockPos offset = origin.subtract(DungeonPlanner.CANONICAL_ORIGIN);
            final List<StagedDungeonPieceSpec> pieces = new ArrayList<>();
            for (final StagedDungeonPieceSpec piece : ((CompiledPlan) plan).layout().pieces()) {
                pieces.add(piece.moved(offset.getX(), offset.getY(), offset.getZ()));
            }
            placed.add(pieces);
            StagedJobGameTests.holdChunks(
                    level,
                    plan.bounds().moved(origin.getX(), origin.getY(), origin.getZ()).inflatedBy(2));
            for (final StagedDungeonPieceSpec piece : pieces) {
                final BoundingBox box = piece.boundingBox().inflatedBy(1);
                for (final BlockPos pos :
                        BlockPos.betweenClosed(
                                box.minX(),
                                box.minY(),
                                box.minZ(),
                                box.maxX(),
                                box.maxY(),
                                box.maxZ())) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            built[i] =
                    ProceduralDungeonApi.build(
                            level, plan, origin, new BuildOptions(true, 1.0, false));
        }
        helper.startSequence()
                .thenWaitUntil(
                        () -> {
                            boolean complete = true;
                            for (final IDungeonHandle handle : built) {
                                if (!handle.complete()) {
                                    handle.advance(30_000_000L);
                                }
                                complete &= handle.complete();
                            }
                            helper.assertTrue(complete, "The staged builds are still running");
                        })
                .thenExecute(
                        () -> {
                            final List<String> faults = new ArrayList<>();
                            int passages = 0;
                            for (int i = 0; i < themes.length; i++) {
                                passages +=
                                        checkPieces(
                                                level,
                                                EnumDungeonTheme.valueOf(themes[i].toUpperCase()),
                                                placed.get(i),
                                                faults);
                                StagedJobGameTests.releaseChunks(level, built[i].bounds());
                                ProceduralDungeonApi.forget(level, built[i].bounds());
                            }
                            helper.assertTrue(
                                    faults.isEmpty(),
                                    faults.size()
                                            + " dead ends: "
                                            + faults.subList(0, Math.min(12, faults.size())));
                            helper.assertTrue(
                                    passages > 10,
                                    "Too few corridors and staircases built: " + passages);
                        })
                .thenSucceed();
    }

    /**
     * Reads {@code pieces}, placed into stone, back block by block, without asking the generator
     * which doorways it joined, and adds a fault for each of these that does not hold:
     *
     * <ol>
     *   <li>an open cell on a side of a piece's box is a doorway, and some cell beyond each doorway
     *       must be open or a door (another piece's doorway, or a guarded room's door in its
     *       frame), never only the stone around the floor;
     *   <li>a corridor or staircase has at least two doorways, so it leads somewhere;
     *   <li>a corridor holds no air past its outermost doorways along its length, so it does not
     *       run on past its last way out.
     * </ol>
     *
     * Traps are overlays inside their corridor and are read as part of it. A cell is open when it
     * is air or a cobweb, which the theme rules hang in a doorway as in the rest of the passage, or
     * water in a flooded theme, which fills its pieces.
     *
     * @return how many corridors and staircases were read
     */
    private static int checkPieces(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull List<String> faults) {
        int passages = 0;
        for (final StagedDungeonPieceSpec piece : pieces) {
            final EnumDungeonPieceKind kind = EnumDungeonPieceKind.of(piece.element());
            if (kind == EnumDungeonPieceKind.TRAP) {
                continue;
            }
            final String label =
                    "%s %s at %s"
                            .formatted(theme.getSerializedName(), name(piece), piece.boundingBox());
            final BoundingBox box = piece.boundingBox();

            // Step 1: every doorway on the box's sides opens into another piece.
            final Map<BlockPos, BlockPos> beyond = new HashMap<>();
            for (final Direction side : Direction.Plane.HORIZONTAL) {
                for (final BlockPos cell : sideCells(box, side)) {
                    if (open(level.getBlockState(cell), theme)) {
                        beyond.put(cell.immutable(), cell.relative(side));
                    }
                }
            }
            final List<BlockPos> exits = new ArrayList<>();
            int doorways = 0;
            for (final List<BlockPos> doorway : groups(beyond.keySet())) {
                boolean leadsOn = false;
                for (final BlockPos cell : doorway) {
                    final BlockState next = level.getBlockState(beyond.get(cell));
                    if (open(next, theme) || next.getBlock() instanceof DoorBlock) {
                        leadsOn = true;
                        break;
                    }
                }
                if (leadsOn) {
                    doorways++;
                    exits.addAll(doorway);
                } else {
                    final BlockPos sample = doorway.getFirst();
                    faults.add(
                            label
                                    + " has a doorway onto "
                                    + level.getBlockState(beyond.get(sample)).getBlock()
                                    + " at "
                                    + sample);
                }
            }
            if (kind != EnumDungeonPieceKind.CORRIDOR && kind != EnumDungeonPieceKind.STAIRS) {
                continue;
            }
            passages++;

            // Step 2: a passage has two separate doorways.
            if (doorways < 2) {
                faults.add(label + " has " + doorways + " doorway(s) and leads nowhere");
            }
            if (kind != EnumDungeonPieceKind.CORRIDOR || exits.isEmpty()) {
                continue;
            }

            // Step 3: no air past the outermost doorways along the corridor.
            final Direction.Axis axis =
                    box.getXSpan() > box.getZSpan() ? Direction.Axis.X : Direction.Axis.Z;
            int first = Integer.MAX_VALUE;
            int last = Integer.MIN_VALUE;
            for (final BlockPos exit : exits) {
                first = Math.min(first, exit.get(axis));
                last = Math.max(last, exit.get(axis));
            }
            int stub = 0;
            int stubFrom = Integer.MAX_VALUE;
            int stubTo = Integer.MIN_VALUE;
            for (final BlockPos cell :
                    BlockPos.betweenClosed(
                            box.minX(),
                            box.minY(),
                            box.minZ(),
                            box.maxX(),
                            box.maxY(),
                            box.maxZ())) {
                final int along = cell.get(axis);
                final BlockState state = level.getBlockState(cell);
                if ((along < first || along > last) && open(state, theme)) {
                    stub++;
                    stubFrom = Math.min(stubFrom, along);
                    stubTo = Math.max(stubTo, along);
                }
            }
            if (stub > 0) {
                faults.add(
                        "%s (%s) runs on past its last doorway: %d air cells at %s %d-%d, doorways %d-%d"
                                .formatted(
                                        label,
                                        piece.rotation(),
                                        stub,
                                        axis,
                                        stubFrom,
                                        stubTo,
                                        first,
                                        last));
            }
        }
        return passages;
    }

    /** The cells of the side of {@code box} that faces {@code side}. */
    private static @NotNull Iterable<BlockPos> sideCells(
            final @NotNull BoundingBox box, final @NotNull Direction side) {
        final int x0 = side == Direction.EAST ? box.maxX() : box.minX();
        final int x1 = side == Direction.WEST ? box.minX() : box.maxX();
        final int z0 = side == Direction.SOUTH ? box.maxZ() : box.minZ();
        final int z1 = side == Direction.NORTH ? box.minZ() : box.maxZ();
        return BlockPos.betweenClosed(x0, box.minY(), z0, x1, box.maxY(), z1);
    }

    /**
     * Whether a player can see or swim through {@code state}: air, a cobweb hung in the air, or, in
     * a flooded theme only, the water it fills its pieces with. A released theme's floor holds no
     * water, so counting water as open there would let a doorway onto a neighbour's water pass as a
     * way on.
     */
    private static boolean open(
            final @NotNull BlockState state, final @NotNull EnumDungeonTheme theme) {
        return state.isAir()
                || state.is(Blocks.COBWEB)
                || (theme.flooded && state.is(Blocks.WATER));
    }

    /** {@code cells} split into groups of face-adjacent cells. */
    private static @NotNull List<List<BlockPos>> groups(final @NotNull Set<BlockPos> cells) {
        final Set<BlockPos> left = new HashSet<>(cells);
        final List<List<BlockPos>> groups = new ArrayList<>();
        while (!left.isEmpty()) {
            final BlockPos seed = left.iterator().next();
            left.remove(seed);
            final List<BlockPos> group = new ArrayList<>(List.of(seed));
            final ArrayDeque<BlockPos> frontier = new ArrayDeque<>(group);
            while (!frontier.isEmpty()) {
                final BlockPos cell = frontier.poll();
                for (final Direction step : Direction.values()) {
                    final BlockPos next = cell.relative(step);
                    if (left.remove(next)) {
                        frontier.add(next);
                        group.add(next);
                    }
                }
            }
            groups.add(group);
        }
        return groups;
    }

    private static void inside(
            final @NotNull GameTestHelper helper,
            final @NotNull List<BoundingBox> kept,
            final long position,
            final @NotNull String what) {
        final BlockPos pos = BlockPos.of(position);
        helper.assertTrue(
                kept.stream().anyMatch(box -> box.isInside(pos)),
                "%s at %s is not inside any kept piece".formatted(what, pos));
    }

    private static boolean contains(
            final @NotNull BoundingBox outer, final @NotNull BoundingBox inner) {
        return outer.minX() <= inner.minX()
                && outer.minY() <= inner.minY()
                && outer.minZ() <= inner.minZ()
                && outer.maxX() >= inner.maxX()
                && outer.maxY() >= inner.maxY()
                && outer.maxZ() >= inner.maxZ();
    }

    static @NotNull String name(final @NotNull StagedDungeonPieceSpec piece) {
        return piece.element() instanceof VariantSinglePoolElement variant
                ? variant.templateLocation().getPath()
                : piece.element().toString();
    }
}
