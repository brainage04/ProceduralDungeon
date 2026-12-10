package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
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
import org.jetbrains.annotations.NotNull;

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
public enum DungeonDoorways {
    ;

    private static final @NotNull Identifier EMPTY_POOL = Identifier.withDefaultNamespace("empty");

    /**
     * For each piece of {@code pieces}, in the same order, the world cells to fill with its theme's
     * rock: its unjoined doorways and, for a plain corridor, the stretch past its last open
     * doorway. The first piece's own entrance stays open, since the layout is entered there. A
     * piece that is not one of the dungeon's own templates gets none.
     */
    public static @NotNull List<List<BlockPos>> closures(
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull StructureTemplateManager templates) {
        final Map<BlockPos, Direction> facings = new HashMap<>();
        final List<List<Socket>> sockets = new ArrayList<>(pieces.size());
        for (final StagedDungeonPieceSpec piece : pieces) {
            final List<Socket> pieceSockets = sockets(piece, templates);
            sockets.add(pieceSockets);
            for (final Socket socket : pieceSockets) {
                facings.put(socket.world(), socket.facing());
            }
        }

        final Map<StructureTemplate, Set<BlockPos>> airByTemplate = new HashMap<>();
        final List<List<BlockPos>> closures = new ArrayList<>(pieces.size());
        for (int index = 0; index < pieces.size(); index++) {
            final StagedDungeonPieceSpec piece = pieces.get(index);
            final List<Socket> pieceSockets = sockets.get(index);
            if (pieceSockets.isEmpty()
                    || !(piece.element() instanceof VariantSinglePoolElement variant)) {
                closures.add(List.of());
                continue;
            }
            final StructureTemplate template = templates.getOrCreate(variant.templateLocation());
            final Set<BlockPos> air =
                    airByTemplate.computeIfAbsent(template, DungeonDoorways::airCells);
            final Vec3i size = template.getSize();

            final Set<BlockPos> open = new HashSet<>();
            final List<Socket> joined = new ArrayList<>();
            final List<Socket> unjoined = new ArrayList<>();
            for (final Socket socket : pieceSockets) {
                final Direction partner = facings.get(socket.world().relative(socket.facing()));
                // The first piece is entered through its own entrance, which nothing in the layout
                // joins: a lone piece's doorway, or the root's way in from outside.
                final boolean entered = index == 0 && !socket.expandable();
                if (entered || partner == socket.facing().getOpposite()) {
                    joined.add(socket);
                    open.addAll(doorway(socket, air, size));
                } else {
                    unjoined.add(socket);
                }
            }

            final Set<BlockPos> closed = new HashSet<>();
            for (final Socket socket : unjoined) {
                for (final BlockPos cell : doorway(socket, air, size)) {
                    if (!open.contains(cell)) {
                        closed.add(cell);
                    }
                }
            }
            if (EnumDungeonPieceKind.of(variant.templateLocation())
                    == EnumDungeonPieceKind.CORRIDOR) {
                closed.addAll(stub(joined, air, size));
            }

            final StructurePlaceSettings settings =
                    new StructurePlaceSettings().setRotation(piece.rotation());
            final List<BlockPos> world = new ArrayList<>(closed.size());
            for (final BlockPos local : closed) {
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
    public static @NotNull BlockState closingBlock(final @NotNull StagedDungeonPieceSpec piece) {
        if (piece.element() instanceof VariantSinglePoolElement variant) {
            final Optional<EnumDungeonTheme> theme =
                    EnumDungeonTheme.find(EnumDungeonTheme.variantTheme(variant.variant()));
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
    private static @NotNull Set<BlockPos> stub(
            final @NotNull List<Socket> joined,
            final @NotNull Set<BlockPos> air,
            final @NotNull Vec3i size) {
        if (joined.size() < 2) {
            return Set.of();
        }
        final Direction.Axis length =
                size.getX() > size.getZ() ? Direction.Axis.X : Direction.Axis.Z;
        int from = Integer.MAX_VALUE;
        int to = Integer.MIN_VALUE;
        for (final Socket socket : joined) {
            for (final BlockPos cell : doorway(socket, air, size)) {
                from = Math.min(from, cell.get(length));
                to = Math.max(to, cell.get(length));
            }
        }
        if (from > to) {
            return Set.of();
        }
        final Set<BlockPos> stub = new HashSet<>();
        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    final BlockPos cell = new BlockPos(x, y, z);
                    final int along = cell.get(length);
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
    private static @NotNull Set<BlockPos> doorway(
            final @NotNull Socket socket,
            final @NotNull Set<BlockPos> air,
            final @NotNull Vec3i size) {
        final Direction.Axis normal = socket.localFacing().getAxis();
        final Set<BlockPos> cells = new HashSet<>();
        final ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        final BlockPos first = socket.local().above();
        if (air.contains(first)) {
            cells.add(first);
            frontier.add(first);
        }
        while (!frontier.isEmpty()) {
            final BlockPos cell = frontier.poll();
            for (final Direction step : Direction.values()) {
                if (step.getAxis() == normal) {
                    continue;
                }
                final BlockPos next = cell.relative(step);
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

    private static @NotNull Set<BlockPos> airCells(final @NotNull StructureTemplate template) {
        final Set<BlockPos> air = new HashSet<>();
        final StructurePlaceSettings settings = new StructurePlaceSettings();
        for (final StructureTemplate.StructureBlockInfo info :
                template.filterBlocks(BlockPos.ZERO, settings, Blocks.AIR, false)) {
            air.add(info.pos());
        }
        for (final StructureTemplate.StructureBlockInfo info :
                template.filterBlocks(BlockPos.ZERO, settings, Blocks.CAVE_AIR, false)) {
            air.add(info.pos());
        }
        return air;
    }

    /** The horizontal sockets of a piece, in template and in world coordinates. */
    private static @NotNull List<Socket> sockets(
            final @NotNull StagedDungeonPieceSpec piece,
            final @NotNull StructureTemplateManager templates) {
        if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
            return List.of();
        }
        final StructureTemplate template = templates.getOrCreate(variant.templateLocation());
        final StructurePlaceSettings settings =
                new StructurePlaceSettings().setRotation(piece.rotation());
        final Rotation rotation = piece.rotation();
        final List<Socket> sockets = new ArrayList<>();
        for (final StructureTemplate.JigsawBlockInfo jigsaw :
                template.getJigsaws(BlockPos.ZERO, Rotation.NONE)) {
            final Direction localFacing = JigsawBlock.getFrontFacing(jigsaw.state());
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
            @NotNull BlockPos local,
            @NotNull Direction localFacing,
            @NotNull BlockPos world,
            @NotNull Direction facing,
            boolean expandable) {}
}
