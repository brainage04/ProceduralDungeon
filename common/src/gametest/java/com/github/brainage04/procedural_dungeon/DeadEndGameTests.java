package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.DungeonPlan;
import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.api.impl.CompiledPlan;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlanner;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPieceKind;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * The layout compiler cuts a branch that ends with nothing to reach ({@link
 * StagedDungeonLayout#pieces()} holds no plain corridor or staircase as a leaf) before it plans
 * locks or places anything, and every lock record it then plans names a block inside a piece the
 * layout still holds.
 */
public final class DeadEndGameTests {
    private static final String THEME = "cobblestone";
    private static final int SEEDS = 3;
    private static final String EMPTY_POOL = "minecraft:empty";

    private DeadEndGameTests() {}

    public static List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "dead_ends_branches_end_in_something_to_reach",
                        DeadEndGameTests::layoutsEndEveryBranchInSomething),
                new DungeonGameTestSuite.TestCase(
                        "dead_ends_lock_plan_points_at_kept_pieces",
                        DeadEndGameTests::lockPlanPointsAtKeptPieces),
                new DungeonGameTestSuite.TestCase(
                        "dead_ends_pruned_sockets_close_with_solid_blocks",
                        DeadEndGameTests::prunedSocketsCloseWithSolidBlocks));
    }

    /**
     * No compiled layout ends a branch in a plain corridor or a staircase: every leaf is a room or
     * a piece worth reaching (a hallway-end nook, a spawner corridor), so a player never walks a
     * corridor or descends a staircase to a wall. Targeted requests still hold exactly their room
     * target; a seed with no layout for its target is skipped.
     */
    public static void layoutsEndEveryBranchInSomething(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int plans = 0;
        for (int tier = ProceduralDungeonApi.MIN_TIER;
                tier <= ProceduralDungeonApi.MAX_TIER;
                tier++) {
            for (int depth : new int[] {4, ProceduralDungeonApi.MAX_DEPTH}) {
                for (int rooms : new int[] {0, Math.min(20, ProceduralDungeonApi.maxRooms(tier))}) {
                    for (long seed = 0; seed < SEEDS; seed++) {
                        Optional<DungeonPlan> plan =
                                DungeonPlanner.planNow(
                                        level.getServer(),
                                        new DungeonRequest(THEME, tier, depth, seed, false, rooms));
                        if (plan.isEmpty()) {
                            continue;
                        }
                        plans++;
                        StagedDungeonLayout layout = ((CompiledPlan) plan.get()).layout();
                        List<StagedDungeonPieceSpec> pieces = layout.pieces();
                        boolean[] hasChild = hasChild(layout);
                        List<String> dangling = new ArrayList<>();
                        for (int piece = 0; piece < pieces.size(); piece++) {
                            if (hasChild[piece]) {
                                continue;
                            }
                            DungeonPieceKind kind =
                                    DungeonPieceKind.of(pieces.get(piece).element());
                            if (kind == DungeonPieceKind.CORRIDOR
                                    || kind == DungeonPieceKind.STAIRS) {
                                dangling.add(
                                        "%s at %s"
                                                .formatted(
                                                        name(pieces.get(piece)),
                                                        pieces.get(piece).boundingBox()));
                            }
                        }
                        helper.assertTrue(
                                dangling.isEmpty(),
                                "tier %d depth %d rooms %d seed %d ends branches with nothing to"
                                                .formatted(tier, depth, rooms, seed)
                                        + " reach: "
                                        + dangling);
                        helper.assertTrue(
                                rooms == 0 || plan.get().rooms() == rooms,
                                "tier %d depth %d seed %d asked for %d rooms and got %d"
                                        .formatted(tier, depth, seed, rooms, plan.get().rooms()));
                    }
                }
            }
        }
        helper.assertTrue(plans > 40, "Too few plans compiled to test the invariant: " + plans);
        helper.succeed();
    }

    /**
     * Every lock record names a block inside a piece the layout still holds: the branches are cut
     * before {@link DungeonLockPlanner#create}, so no chest, key source, door or guarded room can
     * point at a removed piece. A plan always has its boss key vault, so the check is not empty.
     */
    public static void lockPlanPointsAtKeptPieces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int plans = 0;
        for (int tier = ProceduralDungeonApi.MIN_TIER;
                tier <= ProceduralDungeonApi.MAX_TIER;
                tier++) {
            for (long seed = 0; seed < SEEDS; seed++) {
                Optional<DungeonPlan> plan =
                        DungeonPlanner.planNow(
                                level.getServer(),
                                new DungeonRequest(
                                        THEME,
                                        tier,
                                        ProceduralDungeonApi.MAX_DEPTH,
                                        seed,
                                        false,
                                        Math.min(20, ProceduralDungeonApi.maxRooms(tier))));
                if (plan.isEmpty()) {
                    continue;
                }
                plans++;
                StagedDungeonLayout layout = ((CompiledPlan) plan.get()).layout();
                List<BoundingBox> kept =
                        layout.pieces().stream().map(StagedDungeonPieceSpec::boundingBox).toList();
                String where = "tier %d seed %d".formatted(tier, seed);
                DungeonLockPlan locks = layout.lockPlan();
                helper.assertTrue(
                        !locks.keySources().isEmpty(),
                        where + " has no key source: the boss key vault must be kept");
                for (long lockedChest : locks.lockedChests()) {
                    inside(helper, kept, lockedChest, where + " locked chest");
                }
                for (DungeonLockPlan.KeySource source : locks.keySources()) {
                    inside(helper, kept, source.pos(), where + " key source");
                }
                for (DungeonLockPlan.Door door : locks.doors()) {
                    inside(helper, kept, door.pos(), where + " door");
                }
                for (DungeonLockPlan.GuardedRoom room : locks.rooms()) {
                    inside(helper, kept, room.door(), where + " guarded room door");
                    for (long chest : room.rewardChests()) {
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
     * A socket that nothing attached to closes with solid stone, never with a hole: placement runs
     * with {@code keepJigsaws=false}, so vanilla's {@code JigsawReplacementProcessor} turns each
     * jigsaw block into its {@code final_state}. Every socket a cut can leave free is checked at
     * that source in a sample of pruned plans: the template's jigsaw carries a solid final state,
     * never air, structure void or another jigsaw block.
     */
    public static void prunedSocketsCloseWithSolidBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplateManager templates = level.getServer().getStructureTemplateManager();
        HolderLookup<Block> blocks = level.holderLookup(Registries.BLOCK);
        int checked = 0;
        int plans = 0;
        for (int tier = ProceduralDungeonApi.MIN_TIER;
                tier <= ProceduralDungeonApi.MAX_TIER;
                tier++) {
            for (long seed = 0; seed < 2; seed++) {
                Optional<DungeonPlan> plan =
                        DungeonPlanner.planNow(
                                level.getServer(),
                                new DungeonRequest(
                                        THEME,
                                        tier,
                                        ProceduralDungeonApi.MAX_DEPTH,
                                        seed,
                                        false,
                                        Math.min(20, ProceduralDungeonApi.maxRooms(tier))));
                if (plan.isEmpty()) {
                    continue;
                }
                plans++;
                StagedDungeonLayout layout = ((CompiledPlan) plan.get()).layout();
                Set<BlockPos> jigsawBlocks = new HashSet<>();
                for (StagedDungeonPieceSpec piece : layout.pieces()) {
                    for (StructureTemplate.JigsawBlockInfo socket : sockets(piece, templates)) {
                        jigsawBlocks.add(socket.pos());
                    }
                }
                for (StagedDungeonPieceSpec piece : layout.pieces()) {
                    List<BlockPos> free = new ArrayList<>();
                    for (StructureTemplate.JigsawBlockInfo socket : sockets(piece, templates)) {
                        if (socket.pool().identifier().toString().equals(EMPTY_POOL)) {
                            continue;
                        }
                        BlockPos attach =
                                socket.pos().relative(JigsawBlock.getFrontFacing(socket.state()));
                        if (!jigsawBlocks.contains(attach)) {
                            free.add(socket.pos());
                        }
                    }
                    if (free.isEmpty()) {
                        continue;
                    }
                    for (StructureTemplate.StructureBlockInfo jigsaw :
                            jigsawBlocksOf(piece, templates)) {
                        if (!free.contains(jigsaw.pos())) {
                            continue;
                        }
                        checked++;
                        String text =
                                jigsaw.nbt() == null
                                        ? "minecraft:air"
                                        : jigsaw.nbt().getStringOr("final_state", "minecraft:air");
                        BlockState state;
                        try {
                            state = BlockStateParser.parseForBlock(blocks, text, true).blockState();
                        } catch (CommandSyntaxException unreadable) {
                            throw new AssertionError(
                                    "Unreadable final state %s at %s".formatted(text, jigsaw.pos()),
                                    unreadable);
                        }
                        helper.assertFalse(
                                state.isAir() || state.is(Blocks.STRUCTURE_VOID),
                                "tier %d seed %d leaves a hole at the free socket %s of %s: %s"
                                        .formatted(tier, seed, jigsaw.pos(), name(piece), text));
                        helper.assertFalse(
                                state.is(Blocks.JIGSAW),
                                "tier %d seed %d leaves a jigsaw block at the free socket %s of %s"
                                        .formatted(tier, seed, jigsaw.pos(), name(piece)));
                    }
                }
            }
        }
        helper.assertTrue(plans > 5, "Too few plans compiled to check sockets: " + plans);
        helper.assertTrue(checked > 10, "Too few free sockets checked: " + checked);
        helper.succeed();
    }

    /** The template's own jigsaw blocks of a placed piece, nbt included. */
    private static List<StructureTemplate.StructureBlockInfo> jigsawBlocksOf(
            StagedDungeonPieceSpec piece, StructureTemplateManager templates) {
        if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
            return List.of();
        }
        StructureTemplate template = templates.getOrCreate(variant.templateLocation());
        StructurePlaceSettings settings =
                new StructurePlaceSettings()
                        .setRotation(piece.rotation())
                        .setRotationPivot(BlockPos.ZERO)
                        .setBoundingBox(piece.boundingBox());
        return template.filterBlocks(piece.position(), settings, Blocks.JIGSAW);
    }

    private static void inside(
            GameTestHelper helper, List<BoundingBox> kept, long position, String what) {
        BlockPos pos = BlockPos.of(position);
        helper.assertTrue(
                kept.stream().anyMatch(box -> box.isInside(pos)),
                "%s at %s is not inside any kept piece".formatted(what, pos));
    }

    private static boolean contains(BoundingBox outer, BoundingBox inner) {
        return outer.minX() <= inner.minX()
                && outer.minY() <= inner.minY()
                && outer.minZ() <= inner.minZ()
                && outer.maxX() >= inner.maxX()
                && outer.maxY() >= inner.maxY()
                && outer.maxZ() >= inner.maxZ();
    }

    private static boolean[] hasChild(StagedDungeonLayout layout) {
        boolean[] hasChild = new boolean[layout.pieces().size()];
        for (int parent : layout.parents()) {
            if (parent >= 0) {
                hasChild[parent] = true;
            }
        }
        return hasChild;
    }

    private static List<StructureTemplate.JigsawBlockInfo> sockets(
            StagedDungeonPieceSpec piece, StructureTemplateManager templates) {
        if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
            return List.of();
        }
        StructureTemplate template = templates.getOrCreate(variant.templateLocation());
        return template.getJigsaws(piece.position(), piece.rotation());
    }

    private static String name(StagedDungeonPieceSpec piece) {
        return piece.element() instanceof VariantSinglePoolElement variant
                ? variant.templateLocation().getPath()
                : piece.element().toString();
    }
}
