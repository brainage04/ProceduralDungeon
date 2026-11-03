package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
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
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * The cells a layout closes with its theme's rock so that no doorway opens onto nothing and no
 * corridor runs on past its last way out.
 *
 * <p>A doorway is the air a socket's jigsaw sits under, in the plane of the piece's wall that the
 * socket faces. It is open when another piece of the layout has a jigsaw facing it from the next
 * cell (the two pieces were joined there); every other horizontal doorway of a piece leads into the
 * rock or terrain around the dungeon, and is filled. A plain corridor is also filled beyond its
 * outermost open doorways along its length, at either end, so it stops at the last turn a player
 * can take instead of running on into a wall.
 */
public final class DungeonDoorways {
    private static final Identifier EMPTY_POOL = Identifier.withDefaultNamespace("empty");

    private DungeonDoorways() {}

    /**
     * For each piece of {@code pieces}, in the same order, the world cells to fill with its theme's
     * rock: its unjoined doorways and, for a plain corridor, the stretch past its last open
     * doorway. The first piece's own entrance stays open, since the layout is entered there. A
     * piece that is not one of the dungeon's own templates gets none.
     */
    public static List<List<BlockPos>> closures(
            List<StagedDungeonPieceSpec> pieces, StructureTemplateManager templates) {
        Map<BlockPos, Direction> facings = new HashMap<>();
        List<List<Socket>> sockets = new ArrayList<>(pieces.size());
        for (StagedDungeonPieceSpec piece : pieces) {
            List<Socket> pieceSockets = sockets(piece, templates);
            sockets.add(pieceSockets);
            for (Socket socket : pieceSockets) {
                facings.put(socket.world(), socket.facing());
            }
        }

        Map<StructureTemplate, Set<BlockPos>> airByTemplate = new HashMap<>();
        List<List<BlockPos>> closures = new ArrayList<>(pieces.size());
        for (int index = 0; index < pieces.size(); index++) {
            StagedDungeonPieceSpec piece = pieces.get(index);
            List<Socket> pieceSockets = sockets.get(index);
            if (pieceSockets.isEmpty()
                    || !(piece.element() instanceof VariantSinglePoolElement variant)) {
                closures.add(List.of());
                continue;
            }
            StructureTemplate template = templates.getOrCreate(variant.templateLocation());
            Set<BlockPos> air = airByTemplate.computeIfAbsent(template, DungeonDoorways::airCells);
            Vec3i size = template.getSize();

            Set<BlockPos> open = new HashSet<>();
            List<Socket> joined = new ArrayList<>();
            List<Socket> unjoined = new ArrayList<>();
            for (Socket socket : pieceSockets) {
                Direction partner = facings.get(socket.world().relative(socket.facing()));
                // The first piece is entered through its own entrance, which nothing in the layout
                // joins: a lone piece's doorway, or the root's way in from outside.
                boolean entered = index == 0 && !socket.expandable();
                if (entered || partner == socket.facing().getOpposite()) {
                    joined.add(socket);
                    open.addAll(doorway(socket, air, size));
                } else {
                    unjoined.add(socket);
                }
            }

            Set<BlockPos> closed = new HashSet<>();
            for (Socket socket : unjoined) {
                for (BlockPos cell : doorway(socket, air, size)) {
                    if (!open.contains(cell)) {
                        closed.add(cell);
                    }
                }
            }
            if (DungeonPieceKind.of(variant.templateLocation()) == DungeonPieceKind.CORRIDOR) {
                closed.addAll(stub(joined, air, size));
            }

            StructurePlaceSettings settings =
                    new StructurePlaceSettings().setRotation(piece.rotation());
            List<BlockPos> world = new ArrayList<>(closed.size());
            for (BlockPos local : closed) {
                world.add(
                        StructureTemplate.calculateRelativePosition(settings, local)
                                .offset(piece.position()));
            }
            closures.add(List.copyOf(world));
        }
        return closures;
    }

    /**
     * The block a piece's closures are made of: its theme's own rock (the theme's shape fallback),
     * or cobblestone for a template of no theme.
     */
    public static BlockState closingBlock(StagedDungeonPieceSpec piece) {
        if (piece.element() instanceof VariantSinglePoolElement variant) {
            Optional<DungeonTheme> theme =
                    DungeonTheme.find(DungeonTheme.variantTheme(variant.variant()));
            if (theme.isPresent()) {
                return BuiltInRegistries.BLOCK
                        .getValue(Identifier.parse(theme.get().shapeReplacements.fallback()))
                        .defaultBlockState();
            }
        }
        return Blocks.COBBLESTONE.defaultBlockState();
    }

    /**
     * The template cells of a corridor beyond its outermost joined doorways along its length, at
     * either end: a corridor is joined by whichever of its sockets fits, its entrance, its far end
     * or a side doorway, so either end can be the one that leads nowhere. None when fewer than two
     * doorways are joined.
     */
    private static Set<BlockPos> stub(List<Socket> joined, Set<BlockPos> air, Vec3i size) {
        if (joined.size() < 2) {
            return Set.of();
        }
        Direction.Axis length = size.getX() > size.getZ() ? Direction.Axis.X : Direction.Axis.Z;
        int from = Integer.MAX_VALUE;
        int to = Integer.MIN_VALUE;
        for (Socket socket : joined) {
            for (BlockPos cell : doorway(socket, air, size)) {
                from = Math.min(from, cell.get(length));
                to = Math.max(to, cell.get(length));
            }
        }
        if (from > to) {
            return Set.of();
        }
        Set<BlockPos> stub = new HashSet<>();
        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    BlockPos cell = new BlockPos(x, y, z);
                    int along = cell.get(length);
                    if (along < from || along > to) {
                        stub.add(cell);
                    }
                }
            }
        }
        return stub;
    }

    /**
     * The template air connected to the cell above {@code socket}'s jigsaw within the plane of the
     * wall it faces: the doorway's opening.
     */
    private static Set<BlockPos> doorway(Socket socket, Set<BlockPos> air, Vec3i size) {
        Direction.Axis normal = socket.localFacing().getAxis();
        Set<BlockPos> cells = new HashSet<>();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        BlockPos first = socket.local().above();
        if (air.contains(first)) {
            cells.add(first);
            frontier.add(first);
        }
        while (!frontier.isEmpty()) {
            BlockPos cell = frontier.poll();
            for (Direction step : Direction.values()) {
                if (step.getAxis() == normal) {
                    continue;
                }
                BlockPos next = cell.relative(step);
                if (next.getX() < 0
                        || next.getY() < 0
                        || next.getZ() < 0
                        || next.getX() >= size.getX()
                        || next.getY() >= size.getY()
                        || next.getZ() >= size.getZ()) {
                    continue;
                }
                if (air.contains(next) && cells.add(next)) {
                    frontier.add(next);
                }
            }
        }
        return cells;
    }

    private static Set<BlockPos> airCells(StructureTemplate template) {
        Set<BlockPos> air = new HashSet<>();
        StructurePlaceSettings settings = new StructurePlaceSettings();
        for (StructureTemplate.StructureBlockInfo info :
                template.filterBlocks(BlockPos.ZERO, settings, Blocks.AIR, false)) {
            air.add(info.pos());
        }
        for (StructureTemplate.StructureBlockInfo info :
                template.filterBlocks(BlockPos.ZERO, settings, Blocks.CAVE_AIR, false)) {
            air.add(info.pos());
        }
        return air;
    }

    /** The horizontal sockets of a piece, in template and in world coordinates. */
    private static List<Socket> sockets(
            StagedDungeonPieceSpec piece, StructureTemplateManager templates) {
        if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
            return List.of();
        }
        StructureTemplate template = templates.getOrCreate(variant.templateLocation());
        StructurePlaceSettings settings =
                new StructurePlaceSettings().setRotation(piece.rotation());
        Rotation rotation = piece.rotation();
        List<Socket> sockets = new ArrayList<>();
        for (StructureTemplate.JigsawBlockInfo jigsaw :
                template.getJigsaws(BlockPos.ZERO, Rotation.NONE)) {
            Direction localFacing = JigsawBlock.getFrontFacing(jigsaw.state());
            if (!localFacing.getAxis().isHorizontal()) {
                continue;
            }
            sockets.add(
                    new Socket(
                            jigsaw.pos(),
                            localFacing,
                            StructureTemplate.calculateRelativePosition(settings, jigsaw.pos())
                                    .offset(piece.position()),
                            rotation.rotate(localFacing),
                            !jigsaw.pool().identifier().equals(EMPTY_POOL)));
        }
        return sockets;
    }

    private record Socket(
            BlockPos local,
            Direction localFacing,
            BlockPos world,
            Direction facing,
            boolean expandable) {}
}
