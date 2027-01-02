package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlanner;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.SequencedPriorityIterator;
import net.minecraft.util.Util;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum StagedDungeonLayoutCompiler {
    ;

    private static final int OCCUPANCY_BUCKET_SIZE = 32;
    private static final @NotNull String TRAP_POOL_SUFFIX = "/hallway/trap";
    private static final @NotNull String TRAP_TEMPLATE_PREFIX = "dungeon/hallway/trap/";

    private static final @NotNull Set<Identifier> PROGRESSION_SOCKET_TARGETS =
            Set.of(Identifier.withDefaultNamespace("room"), Identifier.withDefaultNamespace("end"));

    private static final @NotNull Identifier HALLWAY_SOCKET_TARGET =
            Identifier.withDefaultNamespace("start");
    private static final int MAX_HALLWAY_EXTENSIONS = 4;
    private static final long MIN_KEY_VAULT_DISTANCE_SQR = 32L * 32L;

    private static final double BOX_DEFLATE_INSET = 0.25;

    private static final double BOX_DEFLATE_UPPER_OFFSET = 1.0 - BOX_DEFLATE_INSET;
    private static final long PACK_LOW_WORD_MASK = 0xffffffffL;
    private static final int ENTRANCE_SURFACE_INSET = 2;
    // Natural generation GameTests stop finding starts at one-block drop and three-block burial.
    private static final int MAX_ENTRANCE_SURFACE_DROP = 2;
    private static final int MAX_ENTRANCE_SURFACE_BURIAL = 4;

    public static @NotNull Optional<StagedDungeonLayout> compile(
            final Structure.@NotNull GenerationContext context,
            final @NotNull Holder<StructureTemplatePool> startPool,
            final @NotNull Optional<Identifier> startJigsawName,
            final int maxDepth,
            final @NotNull BlockPos startPos,
            final @NotNull Optional<Heightmap.Types> projectStartToHeightmap,
            final JigsawStructure.@NotNull MaxDistance maxDistanceFromCenter,
            final @NotNull LiquidSettings liquidSettings) {
        return compile(
                context,
                startPool,
                startJigsawName,
                maxDepth,
                startPos,
                projectStartToHeightmap,
                maxDistanceFromCenter,
                liquidSettings,
                0);
    }

    public static @NotNull Optional<StagedDungeonLayout> compile(
            final Structure.@NotNull GenerationContext context,
            final @NotNull Holder<StructureTemplatePool> startPool,
            final @NotNull Optional<Identifier> startJigsawName,
            final int maxDepth,
            final @NotNull BlockPos startPos,
            final @NotNull Optional<Heightmap.Types> projectStartToHeightmap,
            final JigsawStructure.@NotNull MaxDistance maxDistanceFromCenter,
            final @NotNull LiquidSettings liquidSettings,
            final int rooms) {
        return chooseStart(context, startPool, startJigsawName, startPos)
                .flatMap(
                        start ->
                                startCentre(context, start, startPos, projectStartToHeightmap)
                                        .flatMap(
                                                centre ->
                                                        compile(
                                                                context,
                                                                start,
                                                                centre,
                                                                maxDepth,
                                                                startPos,
                                                                maxDistanceFromCenter,
                                                                rooms,
                                                                projectStartToHeightmap
                                                                        .isPresent())));
    }

    public static @NotNull Optional<StagedDungeonLayout> compile(
            final Structure.@NotNull GenerationContext context,
            final @NotNull StartChoice start,
            final @NotNull BlockPos centre,
            final int maxDepth,
            final @NotNull BlockPos startPos,
            final JigsawStructure.@NotNull MaxDistance maxDistanceFromCenter,
            final int rooms) {
        return compile(
                context, start, centre, maxDepth, startPos, maxDistanceFromCenter, rooms, false);
    }

    public static @NotNull Optional<StagedDungeonLayout> compile(
            final Structure.@NotNull GenerationContext context,
            final @NotNull StartChoice start,
            final @NotNull BlockPos centre,
            final int maxDepth,
            final @NotNull BlockPos startPos,
            final JigsawStructure.@NotNull MaxDistance maxDistanceFromCenter,
            final int rooms,
            final boolean heightmapProjected) {
        final long compileStart = DungeonGenerationProfiler.start();
        final Optional<StagedDungeonLayout> layout =
                compileWithBoundingBoxes(
                        context,
                        start,
                        centre,
                        maxDepth,
                        startPos,
                        maxDistanceFromCenter,
                        rooms,
                        heightmapProjected);
        if (compileStart != 0L) {
            DungeonGenerationProfiler.recordGraphExpansion(System.nanoTime() - compileStart);
        }
        return layout;
    }

    public record StartChoice(
            @NotNull StructurePoolElement element,
            @NotNull Rotation rotation,
            @NotNull BlockPos offset) {}

    public static @NotNull Optional<StartChoice> chooseStart(
            final Structure.@NotNull GenerationContext context,
            final @NotNull Holder<StructureTemplatePool> startPool,
            final @NotNull Optional<Identifier> startJigsawName,
            final @NotNull BlockPos startPos) {
        final RandomSource random = context.random();
        final Rotation startRotation = Rotation.getRandom(random);
        final StructurePoolElement startElement = startPool.value().getRandomTemplate(random);
        if (startElement == EmptyPoolElement.INSTANCE) {
            return Optional.empty();
        }

        final Optional<BlockPos> namedStartJigsawPos =
                startJigsawName.flatMap(
                        name ->
                                findNamedJigsaw(
                                        startElement,
                                        name,
                                        startPos,
                                        startRotation,
                                        context.structureTemplateManager(),
                                        random));
        if (startJigsawName.isPresent() && namedStartJigsawPos.isEmpty()) {
            return Optional.empty();
        }
        final BlockPos startJigsawPos = namedStartJigsawPos.orElse(startPos);
        return Optional.of(
                new StartChoice(startElement, startRotation, startJigsawPos.subtract(startPos)));
    }

    public static @NotNull BoundingBox startBox(
            final Structure.@NotNull GenerationContext context,
            final @NotNull StartChoice start,
            final @NotNull BlockPos startPos) {
        return start.element()
                .getBoundingBox(
                        context.structureTemplateManager(),
                        startPos.subtract(start.offset()),
                        start.rotation());
    }

    public static @NotNull Optional<BlockPos> startCentre(
            final Structure.@NotNull GenerationContext context,
            final @NotNull StartChoice start,
            final @NotNull BlockPos startPos,
            final @NotNull Optional<Heightmap.Types> projectStartToHeightmap) {
        final BoundingBox startBox = startBox(context, start, startPos);
        final int centreX = (startBox.maxX() + startBox.minX()) / 2;
        final int centreZ = (startBox.maxZ() + startBox.minZ()) / 2;
        if (projectStartToHeightmap.isEmpty()) {
            return Optional.of(
                    new BlockPos(centreX, startPos.getY() - start.offset().getY(), centreZ));
        }
        final Heightmap.Types type = projectStartToHeightmap.get();
        final int baseY = startPos.getY();
        final int centreHeight = firstFreeHeight(context, type, centreX, centreZ, baseY);
        final int centreGround =
                type == Heightmap.Types.OCEAN_FLOOR_WG
                        ? centreHeight
                        : firstFreeHeight(
                                context, Heightmap.Types.OCEAN_FLOOR_WG, centreX, centreZ, baseY);
        if (!fitsEntranceGround(centreHeight, centreGround)) {
            return Optional.empty();
        }
        final int inset =
                Math.min(
                        ENTRANCE_SURFACE_INSET,
                        Math.min(
                                        startBox.maxX() - startBox.minX(),
                                        startBox.maxZ() - startBox.minZ())
                                / 2);
        final int minX = startBox.minX() + inset;
        final int maxX = startBox.maxX() - inset;
        final int minZ = startBox.minZ() + inset;
        final int maxZ = startBox.maxZ() - inset;
        int lowest = centreHeight;
        int highest = centreHeight;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (x == centreX && z == centreZ) {
                    continue;
                }
                final int height = firstFreeHeight(context, type, x, z, baseY);
                final int ground =
                        type == Heightmap.Types.OCEAN_FLOOR_WG
                                ? height
                                : firstFreeHeight(
                                        context, Heightmap.Types.OCEAN_FLOOR_WG, x, z, baseY);
                lowest = Math.min(lowest, height);
                highest = Math.max(highest, height);
                if (!fitsEntranceSurface(centreHeight, lowest, highest)
                        || !fitsEntranceGround(centreHeight, ground)) {
                    return Optional.empty();
                }
            }
        }
        return Optional.of(new BlockPos(centreX, centreHeight, centreZ));
    }

    public static boolean fitsEntranceSurface(
            final int centreHeight, final int lowest, final int highest) {
        return centreHeight - lowest <= MAX_ENTRANCE_SURFACE_DROP
                && highest - centreHeight <= MAX_ENTRANCE_SURFACE_BURIAL;
    }

    public static boolean fitsEntranceGround(final int centreHeight, final int groundHeight) {
        return centreHeight - groundHeight <= MAX_ENTRANCE_SURFACE_DROP;
    }

    private static int firstFreeHeight(
            final Structure.@NotNull GenerationContext context,
            final Heightmap.@NotNull Types type,
            final int x,
            final int z,
            final int baseY) {
        return baseY
                + context.chunkGenerator()
                        .getFirstFreeHeight(
                                x, z, type, context.heightAccessor(), context.randomState());
    }

    public static int countRooms(final @NotNull List<StagedDungeonPieceSpec> pieces) {
        int rooms = 0;
        for (final StagedDungeonPieceSpec piece : pieces) {
            if (EnumDungeonPieceKind.of(piece.element()).isRoom()) {
                rooms++;
            }
        }
        return rooms;
    }

    private static @NotNull Optional<StagedDungeonLayout> compileWithBoundingBoxes(
            final Structure.@NotNull GenerationContext context,
            final @NotNull StartChoice start,
            final @NotNull BlockPos centre,
            final int maxDepth,
            final @NotNull BlockPos startPos,
            final JigsawStructure.@NotNull MaxDistance maxDistanceFromCenter,
            final int rooms,
            final boolean heightmapProjected) {
        final HolderGetter<StructureTemplatePool> pools =
                context.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        final StructureTemplateManager templateManager = context.structureTemplateManager();
        final RandomSource random = context.random();
        final StructurePoolElement startElement = start.element();
        final Rotation startRotation = start.rotation();
        final BlockPos startOffset = start.offset();
        BlockPos piecePos = startPos.subtract(startOffset);
        BoundingBox startBox = startBox(context, start, startPos);
        final int locatorX = centre.getX();
        final int locatorZ = centre.getZ();
        final int locatorY = centre.getY();
        final boolean elevatedStartJigsaw = heightmapProjected && startOffset.getY() > 0;
        final int anchorDelta =
                elevatedStartJigsaw ? startOffset.getY() : startElement.getGroundLevelDelta();
        final int startGroundY = startBox.minY() + anchorDelta;
        final int startMoveY = locatorY - startGroundY;
        if (startMoveY != 0) {
            piecePos = piecePos.offset(0, startMoveY, 0);
            startBox = startBox.moved(0, startMoveY, 0);
        }

        if (!fitsWorldHeight(context.heightAccessor(), startBox)) {
            return Optional.empty();
        }

        final BlockPos locator =
                elevatedStartJigsaw
                        ? new BlockPos(locatorX, locatorY, locatorZ)
                        : new BlockPos(locatorX, locatorY + startOffset.getY(), locatorZ);
        final AllowedBounds allowedBounds =
                AllowedBounds.create(locator, maxDistanceFromCenter, context.heightAccessor());
        final BoxOccupancy occupancy = new BoxOccupancy();
        final ArrayList<StagedDungeonPieceSpec> pieces = new ArrayList<>();
        final Map<StagedDungeonPieceSpec, PieceNode> nodes = new IdentityHashMap<>();
        final int startGroundLevelDelta =
                elevatedStartJigsaw ? startOffset.getY() - 1 : startElement.getGroundLevelDelta();
        final StagedDungeonPieceSpec startPiece =
                new StagedDungeonPieceSpec(
                        startElement,
                        piecePos,
                        startRotation,
                        startBox,
                        startGroundLevelDelta,
                        true);
        pieces.add(startPiece);
        nodes.put(startPiece, new PieceNode(null, 0));
        occupancy.add(startBox);

        final RoomGrowth growth = new RoomGrowth(rooms);
        final SequencedPriorityIterator<PendingPiece> queue = new SequencedPriorityIterator<>();
        expandChildren(
                context,
                pools,
                templateManager,
                random,
                pieces,
                nodes,
                occupancy,
                queue,
                startPiece,
                0,
                maxDepth,
                allowedBounds,
                growth);
        while (queue.hasNext()) {
            final PendingPiece pending = queue.next();
            expandChildren(
                    context,
                    pools,
                    templateManager,
                    random,
                    pieces,
                    nodes,
                    occupancy,
                    queue,
                    pending.piece(),
                    pending.depth(),
                    maxDepth,
                    allowedBounds,
                    growth);
        }

        if (!attachProgressionRooms(
                context, pools, templateManager, random, pieces, nodes, occupancy, allowedBounds)) {
            return Optional.empty();
        }
        if (!growth.met(pieces)) {
            ProceduralDungeon.LOGGER.info(
                    "Room target {} not met: the layout stopped at {} rooms within depth {} and"
                            + " its tier's spread",
                    rooms,
                    countRooms(pieces),
                    maxDepth);
            return Optional.empty();
        }

        cutDeadEnds(pieces, nodes, templateManager);
        final BoundingBox boundingBox =
                pieces.stream()
                        .map(StagedDungeonPieceSpec::boundingBox)
                        .reduce(BoundingBox::encapsulating)
                        .orElseThrow();
        final List<Integer> parents = parentIndices(pieces, nodes);
        final StagedDungeonLayout baseLayout =
                new StagedDungeonLayout(
                        context.chunkPos(), locator, boundingBox, List.copyOf(pieces));
        final DungeonLockPlan lockPlan =
                DungeonLockPlanner.create(baseLayout, templateManager, random);
        return Optional.of(
                new StagedDungeonLayout(
                        context.chunkPos(),
                        locator,
                        boundingBox,
                        baseLayout.pieces(),
                        lockPlan,
                        parents));
    }

    private static void cutDeadEnds(
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes,
            final @NotNull StructureTemplateManager templateManager) {
        final int count = pieces.size();
        final Map<StagedDungeonPieceSpec, Integer> indices = new IdentityHashMap<>(count);
        final EnumDungeonPieceKind[] kinds = new EnumDungeonPieceKind[count];
        for (int i = 0; i < count; i++) {
            indices.put(pieces.get(i), i);
            kinds[i] = EnumDungeonPieceKind.of(pieces.get(i).element());
        }
        final int[] parents = new int[count];
        final List<List<Integer>> children = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            children.add(new ArrayList<>());
        }
        for (int i = 0; i < count; i++) {
            final StagedDungeonPieceSpec parent = nodes.get(pieces.get(i)).parent();
            parents[i] = parent == null ? -1 : indices.get(parent);
            if (parent != null) {
                children.get(parents[i]).add(i);
            }
        }

        final boolean[] kept = new boolean[count];
        for (int i = count - 1; i >= 0; i--) {
            if (kinds[i] != EnumDungeonPieceKind.CORRIDOR
                    && kinds[i] != EnumDungeonPieceKind.STAIRS) {
                kept[i] = true;
                continue;
            }
            for (final int child : children.get(i)) {
                if (kept[child] && kinds[child] != EnumDungeonPieceKind.TRAP) {
                    kept[i] = true;
                    break;
                }
            }
        }
        for (int i = 0; i < count; i++) {
            if (kinds[i] == EnumDungeonPieceKind.TRAP && parents[i] >= 0 && !kept[parents[i]]) {
                kept[i] = false;
            }
        }
        removeCut(pieces, nodes, kept);

        final List<List<BlockPos>> closures = DungeonDoorways.closures(pieces, templateManager);
        final Map<StagedDungeonPieceSpec, Integer> keptIndices =
                new IdentityHashMap<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            keptIndices.put(pieces.get(i), i);
        }
        final boolean[] keptTraps = new boolean[pieces.size()];
        for (int i = 0; i < pieces.size(); i++) {
            final StagedDungeonPieceSpec piece = pieces.get(i);
            keptTraps[i] = true;
            final StagedDungeonPieceSpec parent = nodes.get(piece).parent();
            if (EnumDungeonPieceKind.of(piece.element()) != EnumDungeonPieceKind.TRAP
                    || parent == null) {
                continue;
            }
            for (final BlockPos cell : closures.get(keptIndices.get(parent))) {
                if (piece.boundingBox().isInside(cell)) {
                    keptTraps[i] = false;
                    break;
                }
            }
        }
        removeCut(pieces, nodes, keptTraps);
    }

    private static void removeCut(
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes,
            final boolean @NotNull [] kept) {
        final Set<StagedDungeonPieceSpec> cut = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < pieces.size(); i++) {
            if (!kept[i]) {
                cut.add(pieces.get(i));
            }
        }
        if (cut.isEmpty()) {
            return;
        }
        pieces.removeIf(cut::contains);
        nodes.keySet().removeIf(cut::contains);
    }

    private static @NotNull List<Integer> parentIndices(
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes) {
        final Map<StagedDungeonPieceSpec, Integer> indices = new IdentityHashMap<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            indices.put(pieces.get(i), i);
        }
        final ArrayList<Integer> parents = new ArrayList<>(pieces.size());
        for (final StagedDungeonPieceSpec piece : pieces) {
            final StagedDungeonPieceSpec parent = nodes.get(piece).parent();
            parents.add(parent == null ? -1 : indices.get(parent));
        }
        return List.copyOf(parents);
    }

    private static boolean attachProgressionRooms(
            final Structure.@NotNull GenerationContext context,
            final @NotNull HolderGetter<StructureTemplatePool> pools,
            final @NotNull StructureTemplateManager templateManager,
            final @NotNull RandomSource random,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes,
            final @NotNull BoxOccupancy occupancy,
            final @NotNull AllowedBounds allowedBounds) {
        if (!(pieces.getFirst().element() instanceof VariantSinglePoolElement start)) {
            return true;
        }

        final Optional<Holder.Reference<StructureTemplatePool>> bossPool =
                pools.get(
                        DungeonProgressionRooms.pool(
                                start.variant(), DungeonProgressionRooms.BOSS_ROOM_POOL));
        final Optional<Holder.Reference<StructureTemplatePool>> vaultPool =
                pools.get(
                        DungeonProgressionRooms.pool(
                                start.variant(), DungeonProgressionRooms.BOSS_KEY_VAULT_POOL));
        if (bossPool.isEmpty() || vaultPool.isEmpty()) {
            ProceduralDungeon.LOGGER.warn(
                    "Dungeon variant {} has no boss room or boss key vault pool", start.variant());
            return false;
        }

        final LayoutGrowth growth =
                new LayoutGrowth(
                        context,
                        pools,
                        templateManager,
                        random,
                        pieces,
                        nodes,
                        occupancy,
                        allowedBounds);
        final Optional<StagedDungeonPieceSpec> bossRoom =
                growth.attachProgressionRoom(bossPool.get(), sockets -> sockets);
        if (bossRoom.isEmpty()) {
            return false;
        }

        final StagedDungeonPieceSpec boss = bossRoom.get();
        final BlockPos bossCenter = boss.boundingBox().getCenter();
        return growth.attachProgressionRoom(
                        vaultPool.get(),
                        sockets -> {
                            final StagedDungeonPieceSpec hub = hub(pieces, nodes);
                            final StagedDungeonPieceSpec bossBranch = branch(boss, hub, nodes);
                            final ArrayList<RoomSocket> farFirst = new ArrayList<>(sockets.size());
                            final ArrayList<RoomSocket> near = new ArrayList<>();
                            for (final RoomSocket socket : sockets) {
                                final StagedDungeonPieceSpec socketBranch =
                                        branch(socket.parent(), hub, nodes);
                                if (socketBranch != null && socketBranch == bossBranch) {
                                    continue;
                                }
                                if (horizontalDistanceSqr(socket.attachmentPos(), bossCenter)
                                        >= MIN_KEY_VAULT_DISTANCE_SQR) {
                                    farFirst.add(socket);
                                } else {
                                    near.add(socket);
                                }
                            }
                            farFirst.addAll(near);
                            return farFirst;
                        })
                .isPresent();
    }

    private static @NotNull StagedDungeonPieceSpec hub(
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes) {
        StagedDungeonPieceSpec hub = pieces.getFirst();
        while (true) {
            StagedDungeonPieceSpec onlyChild = null;
            int children = 0;
            for (final StagedDungeonPieceSpec piece : pieces) {
                if (nodes.get(piece).parent() == hub) {
                    onlyChild = piece;
                    children++;
                }
            }
            if (children != 1) {
                return hub;
            }
            hub = onlyChild;
        }
    }

    private static @Nullable StagedDungeonPieceSpec branch(
            final @NotNull StagedDungeonPieceSpec piece,
            final @NotNull StagedDungeonPieceSpec hub,
            final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes) {
        StagedDungeonPieceSpec current = piece;
        while (current != null) {
            final StagedDungeonPieceSpec parent = nodes.get(current).parent();
            if (parent == hub) {
                return current;
            }
            current = parent;
        }
        return null;
    }

    private static long horizontalDistanceSqr(
            final @NotNull BlockPos first, final @NotNull BlockPos second) {
        final long dx = first.getX() - second.getX();
        final long dz = first.getZ() - second.getZ();
        return dx * dx + dz * dz;
    }

    private record LayoutGrowth(
            Structure.@NotNull GenerationContext context,
            @NotNull HolderGetter<StructureTemplatePool> pools,
            @NotNull StructureTemplateManager templateManager,
            @NotNull RandomSource random,
            @NotNull List<StagedDungeonPieceSpec> pieces,
            @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes,
            @NotNull BoxOccupancy occupancy,
            @NotNull AllowedBounds allowedBounds) {
        private @NotNull Optional<StagedDungeonPieceSpec> attachProgressionRoom(
                final @NotNull Holder<StructureTemplatePool> pool,
                final @NotNull UnaryOperator<List<RoomSocket>> socketOrder) {
            final List<StructurePoolElement> rooms =
                    distinct(pool.value().getShuffledTemplates(this.random));
            for (int extensions = 0; ; extensions++) {
                final Optional<StagedDungeonPieceSpec> room =
                        this.attachToFirstSocket(
                                socketOrder.apply(this.sockets(PROGRESSION_SOCKET_TARGETS)),
                                socket -> rooms,
                                false);
                if (room.isPresent() || extensions == MAX_HALLWAY_EXTENSIONS) {
                    return room;
                }
                if (this.attachToFirstSocket(
                                this.sockets(Set.of(HALLWAY_SOCKET_TARGET)),
                                this::socketPoolTemplates,
                                true)
                        .isEmpty()) {
                    return Optional.empty();
                }
            }
        }

        private @NotNull List<StructurePoolElement> socketPoolTemplates(
                final @NotNull RoomSocket socket) {
            return this.pools
                    .get(PoolAliasLookup.EMPTY.lookup(socket.jigsaw().pool()))
                    .map(pool -> distinct(pool.value().getShuffledTemplates(this.random)))
                    .orElse(List.of());
        }

        private @NotNull List<RoomSocket> sockets(final @NotNull Set<Identifier> targets) {
            final ArrayList<RoomSocket> sockets = new ArrayList<>();
            for (final StagedDungeonPieceSpec piece : this.pieces) {
                for (final StructureTemplate.JigsawBlockInfo jigsaw :
                        piece.element()
                                .getShuffledJigsawBlocks(
                                        this.templateManager,
                                        BlockPos.ZERO,
                                        piece.rotation(),
                                        this.random)) {
                    if (!targets.contains(jigsaw.target())
                            || !JigsawBlock.getFrontFacing(jigsaw.state())
                                    .getAxis()
                                    .isHorizontal()) {
                        continue;
                    }
                    final StructureTemplate.JigsawBlockInfo placed =
                            jigsaw.withInfo(jigsaw.pos().offset(piece.position()), jigsaw.state());
                    sockets.add(new RoomSocket(piece, placed, this.nodes.get(piece).depth()));
                }
            }
            Util.shuffle(sockets, this.random);
            sockets.sort(Comparator.comparingInt(RoomSocket::depth).reversed());
            return sockets;
        }

        private @NotNull Optional<StagedDungeonPieceSpec> attachToFirstSocket(
                final @NotNull List<RoomSocket> sockets,
                final @NotNull Function<RoomSocket, List<StructurePoolElement>> candidatesForSocket,
                final boolean matchJigsawNames) {
            for (final RoomSocket socket : sockets) {
                final StagedDungeonPieceSpec parent = socket.parent();
                final BlockPos sourcePos = socket.jigsaw().pos();
                final Direction sourceFacing = JigsawBlock.getFrontFacing(socket.jigsaw().state());
                final int sourceDeltaY = sourcePos.getY() - parent.boundingBox().minY();
                final boolean parentRigid =
                        parent.element().getProjection() == StructureTemplatePool.Projection.RIGID;

                for (final StructurePoolElement candidate : candidatesForSocket.apply(socket)) {
                    for (final Rotation rotation : Rotation.getShuffled(this.random)) {
                        final List<StructureTemplate.JigsawBlockInfo> targetJigsaws =
                                candidate.getShuffledJigsawBlocks(
                                        this.templateManager, BlockPos.ZERO, rotation, this.random);
                        for (final StructureTemplate.JigsawBlockInfo targetJigsaw : targetJigsaws) {
                            final boolean attaches =
                                    matchJigsawNames
                                            ? JigsawBlock.canAttach(socket.jigsaw(), targetJigsaw)
                                            : JigsawBlock.getFrontFacing(targetJigsaw.state())
                                                    == sourceFacing.getOpposite();
                            if (!attaches) {
                                continue;
                            }

                            final CandidatePlacement placement =
                                    createCandidatePlacement(
                                            this.context,
                                            parent,
                                            parentRigid,
                                            sourcePos,
                                            sourceFacing,
                                            sourceDeltaY,
                                            socket.attachmentPos(),
                                            candidate,
                                            rotation,
                                            targetJigsaw,
                                            this.templateManager);
                            if (!this.allowedBounds.containsDeflated(placement.boundingBox())
                                    || this.occupancy.intersectsDeflated(
                                            placement.boundingBox(), null, this.nodes)) {
                                continue;
                            }

                            final StagedDungeonPieceSpec piece =
                                    new StagedDungeonPieceSpec(
                                            candidate,
                                            placement.position(),
                                            rotation,
                                            placement.boundingBox(),
                                            placement.groundLevelDelta());
                            this.pieces.add(piece);
                            this.nodes.put(piece, new PieceNode(parent, socket.depth() + 1));
                            this.occupancy.add(placement.boundingBox());
                            return Optional.of(piece);
                        }
                    }
                }
            }
            return Optional.empty();
        }
    }

    private static @NotNull Optional<BlockPos> findNamedJigsaw(
            final @NotNull StructurePoolElement element,
            final @NotNull Identifier name,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull StructureTemplateManager templateManager,
            final @NotNull RandomSource random) {
        for (final StructureTemplate.JigsawBlockInfo jigsaw :
                element.getShuffledJigsawBlocks(templateManager, pos, rotation, random)) {
            if (name.equals(jigsaw.name())) {
                return Optional.of(jigsaw.pos());
            }
        }
        return Optional.empty();
    }

    private static void expandChildren(
            final Structure.@NotNull GenerationContext context,
            final @NotNull HolderGetter<StructureTemplatePool> pools,
            final @NotNull StructureTemplateManager templateManager,
            final @NotNull RandomSource random,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes,
            final @NotNull BoxOccupancy occupancy,
            final @NotNull SequencedPriorityIterator<PendingPiece> queue,
            final @NotNull StagedDungeonPieceSpec parent,
            final int depth,
            final int maxDepth,
            final @NotNull AllowedBounds allowedBounds,
            final @NotNull RoomGrowth growth) {
        final StructurePoolElement parentElement = parent.element();
        final BlockPos parentPos = parent.position();
        final Rotation parentRotation = parent.rotation();
        final boolean parentRigid =
                parentElement.getProjection() == StructureTemplatePool.Projection.RIGID;
        final int parentMinY = parent.boundingBox().minY();

        for (final StructureTemplate.JigsawBlockInfo sourceJigsaw :
                growth.jigsaws(parentElement, templateManager, parentPos, parentRotation, random)) {
            DungeonGenerationProfiler.recordGraphSourceJigsaw();
            final BlockPos sourcePos = sourceJigsaw.pos();
            final Direction sourceFacing = JigsawBlock.getFrontFacing(sourceJigsaw.state());
            final BlockPos attachmentPos = sourcePos.relative(sourceFacing);
            final int sourceDeltaY = sourcePos.getY() - parentMinY;
            final Optional<Holder.Reference<StructureTemplatePool>> poolHolder =
                    pools.get(PoolAliasLookup.EMPTY.lookup(sourceJigsaw.pool()));
            if (poolHolder.isEmpty() || isUnexpectedEmptyPool(poolHolder.get())) {
                DungeonGenerationProfiler.recordGraphRejectedEmptyPool();
                continue;
            }

            final Holder<StructureTemplatePool> fallback = poolHolder.get().value().getFallback();
            if (isUnexpectedEmptyPool(fallback)) {
                DungeonGenerationProfiler.recordGraphRejectedEmptyFallback();
                continue;
            }

            final ArrayList<StructurePoolElement> candidates = new ArrayList<>();
            if (depth != maxDepth && !growth.full()) {
                candidates.addAll(poolHolder.get().value().getShuffledTemplates(random));
            }
            candidates.addAll(fallback.value().getShuffledTemplates(random));
            distinct(candidates);
            candidates.sort(StagedDungeonLayoutCompiler::compareVerticalPreference);

            final int placementPriority = sourceJigsaw.placementPriority();
            boolean acceptedForSource = false;
            boolean sawCandidate = false;
            boolean sawAttachMatch = false;
            boolean rejectedByOutOfBounds = false;
            boolean rejectedByCollision = false;
            for (final StructurePoolElement candidate : candidates) {
                if (candidate == EmptyPoolElement.INSTANCE) {
                    break;
                }
                sawCandidate = true;
                DungeonGenerationProfiler.recordGraphCandidateElement();
                final String candidateTemplate =
                        DungeonGenerationProfiler.isActive() ? candidateTemplate(candidate) : null;
                DungeonGenerationProfiler.recordGraphCandidateTemplate(candidateTemplate);

                for (final Rotation rotation : Rotation.getShuffled(random)) {
                    final List<StructureTemplate.JigsawBlockInfo> targetJigsaws =
                            candidate.getShuffledJigsawBlocks(
                                    templateManager, BlockPos.ZERO, rotation, random);

                    for (final StructureTemplate.JigsawBlockInfo targetJigsaw : targetJigsaws) {
                        if (!JigsawBlock.canAttach(sourceJigsaw, targetJigsaw)) {
                            continue;
                        }
                        sawAttachMatch = true;
                        DungeonGenerationProfiler.recordGraphAttachMatch();
                        DungeonGenerationProfiler.recordGraphCandidateTemplateAttachMatch(
                                candidateTemplate);

                        final CandidatePlacement placement =
                                createCandidatePlacement(
                                        context,
                                        parent,
                                        parentRigid,
                                        sourcePos,
                                        sourceFacing,
                                        sourceDeltaY,
                                        attachmentPos,
                                        candidate,
                                        rotation,
                                        targetJigsaw,
                                        templateManager);
                        if (!allowedBounds.containsDeflated(placement.boundingBox())) {
                            rejectedByOutOfBounds = true;
                            DungeonGenerationProfiler.recordGraphRejectedOutOfBounds();
                            DungeonGenerationProfiler
                                    .recordGraphCandidateTemplateRejectedOutOfBounds(
                                            candidateTemplate);
                            continue;
                        }
                        final @Nullable StagedDungeonPieceSpec exemptChain =
                                allowsContainedOverlap(sourceJigsaw, parent.element())
                                        ? parent
                                        : null;
                        if (occupancy.intersectsDeflated(
                                placement.boundingBox(), exemptChain, nodes)) {
                            rejectedByCollision = true;
                            DungeonGenerationProfiler.recordGraphRejectedCollision();
                            DungeonGenerationProfiler.recordGraphCandidateTemplateRejectedCollision(
                                    candidateTemplate);
                            continue;
                        }

                        final StagedDungeonPieceSpec piece =
                                new StagedDungeonPieceSpec(
                                        candidate,
                                        placement.position(),
                                        rotation,
                                        placement.boundingBox(),
                                        placement.groundLevelDelta());
                        pieces.add(piece);
                        nodes.put(piece, new PieceNode(parent, depth + 1));
                        occupancy.add(placement.boundingBox());
                        DungeonGenerationProfiler.recordGraphAcceptedPiece();
                        DungeonGenerationProfiler.recordGraphCandidateTemplateAccepted(
                                candidateTemplate);

                        growth.placed(piece);
                        if (depth + 1 <= maxDepth) {
                            queue.add(new PendingPiece(piece, depth + 1), placementPriority);
                        }
                        acceptedForSource = true;
                        break;
                    }

                    if (acceptedForSource) {
                        break;
                    }
                }

                if (acceptedForSource) {
                    break;
                }
            }

            if (!acceptedForSource) {
                if (!sawCandidate) {
                    DungeonGenerationProfiler.recordGraphRejectedNoCandidate();
                } else if (!sawAttachMatch) {
                    DungeonGenerationProfiler.recordGraphRejectedNoAttach();
                } else if (rejectedByCollision) {
                    DungeonGenerationProfiler.recordGraphSourceTerminalCollision();
                } else if (rejectedByOutOfBounds) {
                    DungeonGenerationProfiler.recordGraphSourceTerminalOutOfBounds();
                }
            }
        }
    }

    private static boolean allowsContainedOverlap(
            final StructureTemplate.@NotNull JigsawBlockInfo sourceJigsaw,
            final @NotNull StructurePoolElement parentElement) {
        return isTrapPool(sourceJigsaw.pool().identifier()) || isTrapTemplate(parentElement);
    }

    private static boolean isTrapPool(final @NotNull Identifier pool) {
        final String path = pool.getPath();
        return path.equals("dungeon/hallway/trap") || path.endsWith(TRAP_POOL_SUFFIX);
    }

    private static boolean isTrapTemplate(final @NotNull StructurePoolElement element) {
        return element instanceof VariantSinglePoolElement variantElement
                && isTrapTemplate(variantElement.templateLocation());
    }

    private static boolean isTrapTemplate(final @NotNull Identifier template) {
        return template.getNamespace().equals(ProceduralDungeon.MOD_ID)
                && template.getPath().startsWith(TRAP_TEMPLATE_PREFIX);
    }

    private static @NotNull List<StructurePoolElement> distinct(
            final @NotNull List<StructurePoolElement> elements) {
        int kept = 0;
        for (int i = 0; i < elements.size(); i++) {
            final StructurePoolElement element = elements.get(i);
            boolean seen = false;
            for (int previous = 0; previous < kept; previous++) {
                if (elements.get(previous) == element) {
                    seen = true;
                    break;
                }
            }
            if (!seen) {
                elements.set(kept++, element);
            }
        }
        elements.subList(kept, elements.size()).clear();
        return elements;
    }

    private static @NotNull String candidateTemplate(final @NotNull StructurePoolElement element) {
        if (element instanceof VariantSinglePoolElement variantElement) {
            return variantElement.templateLocation().toString();
        }
        return element.toString();
    }

    private static int compareVerticalPreference(
            final @NotNull StructurePoolElement first, final @NotNull StructurePoolElement second) {
        return Integer.compare(verticalPreference(first), verticalPreference(second));
    }

    private static int verticalPreference(final @NotNull StructurePoolElement element) {
        if (element == EmptyPoolElement.INSTANCE) {
            return 2;
        }
        return isUpStairTemplate(element) ? 1 : 0;
    }

    private static boolean isUpStairTemplate(final @NotNull StructurePoolElement element) {
        return element instanceof VariantSinglePoolElement variantElement
                && variantElement
                        .templateLocation()
                        .getPath()
                        .startsWith("dungeon/hallway/room/staircase_")
                && variantElement.templateLocation().getPath().endsWith("_up");
    }

    private static boolean isUnexpectedEmptyPool(
            final @NotNull Holder<StructureTemplatePool> pool) {
        return pool.value().size() == 0
                && !pool.unwrapKey()
                        .map(
                                key ->
                                        key.identifier()
                                                .equals(Identifier.withDefaultNamespace("empty")))
                        .orElse(false);
    }

    private static @NotNull CandidatePlacement createCandidatePlacement(
            final Structure.@NotNull GenerationContext context,
            final @NotNull StagedDungeonPieceSpec parent,
            final boolean parentRigid,
            final @NotNull BlockPos sourcePos,
            final @NotNull Direction sourceFacing,
            final int sourceDeltaY,
            final @NotNull BlockPos attachmentPos,
            final @NotNull StructurePoolElement candidate,
            final @NotNull Rotation rotation,
            final StructureTemplate.@NotNull JigsawBlockInfo targetJigsaw,
            final @NotNull StructureTemplateManager templateManager) {
        final BlockPos targetPos = targetJigsaw.pos();
        final BlockPos candidatePos = attachmentPos.subtract(targetPos);
        final BoundingBox candidateBox =
                candidate.getBoundingBox(templateManager, candidatePos, rotation);
        final boolean candidateRigid =
                candidate.getProjection() == StructureTemplatePool.Projection.RIGID;
        final int targetDeltaY = targetPos.getY();
        final int connectionOffsetY = sourceDeltaY - targetDeltaY + sourceFacing.getStepY();
        final int targetY;
        if (parentRigid && candidateRigid) {
            targetY = parent.boundingBox().minY() + connectionOffsetY;
        } else {
            targetY =
                    context.chunkGenerator()
                                    .getFirstFreeHeight(
                                            sourcePos.getX(),
                                            sourcePos.getZ(),
                                            Heightmap.Types.WORLD_SURFACE_WG,
                                            context.heightAccessor(),
                                            context.randomState())
                            - targetDeltaY;
        }

        final int moveY = targetY - candidateBox.minY();
        final BoundingBox movedBox = candidateBox.moved(0, moveY, 0);
        final BlockPos movedPos = candidatePos.offset(0, moveY, 0);

        final int groundLevelDelta =
                candidateRigid
                        ? parent.groundLevelDelta() - connectionOffsetY
                        : candidate.getGroundLevelDelta();
        return new CandidatePlacement(movedPos, movedBox, groundLevelDelta);
    }

    private static boolean fitsWorldHeight(
            final @NotNull LevelHeightAccessor heightAccessor, final @NotNull BoundingBox box) {
        return box.minY() >= heightAccessor.getMinY() && box.maxY() <= heightAccessor.getMaxY();
    }

    private record PendingPiece(@NotNull StagedDungeonPieceSpec piece, int depth) {}

    private static final class RoomGrowth {
        private static final int WIDEST_TIER = 5;
        private static final int PROGRESSION_ROOMS = 2;

        private final int rooms;
        private int grown;

        private RoomGrowth(final int rooms) {
            this.rooms = rooms;
        }

        private boolean targeted() {
            return this.rooms > 0;
        }

        private boolean full() {
            return this.targeted() && this.grown >= this.rooms - PROGRESSION_ROOMS;
        }

        private void placed(final @NotNull StagedDungeonPieceSpec piece) {
            if (EnumDungeonPieceKind.of(piece.element()).isRoom()) {
                this.grown++;
            }
        }

        private @NotNull List<StructureTemplate.JigsawBlockInfo> jigsaws(
                final @NotNull StructurePoolElement element,
                final @NotNull StructureTemplateManager templateManager,
                final @NotNull BlockPos pos,
                final @NotNull Rotation rotation,
                final @NotNull RandomSource random) {
            return this.targeted() && element instanceof VariantSinglePoolElement variant
                    ? variant.getShuffledJigsawBlocksAtTier(
                            templateManager, pos, rotation, random, WIDEST_TIER)
                    : element.getShuffledJigsawBlocks(templateManager, pos, rotation, random);
        }

        private boolean met(final @NotNull List<StagedDungeonPieceSpec> pieces) {
            return !this.targeted() || countRooms(pieces) == this.rooms;
        }
    }

    private record PieceNode(@Nullable StagedDungeonPieceSpec parent, int depth) {}

    private record RoomSocket(
            @NotNull StagedDungeonPieceSpec parent,
            StructureTemplate.@NotNull JigsawBlockInfo jigsaw,
            int depth) {
        private @NotNull BlockPos attachmentPos() {
            return this.jigsaw.pos().relative(JigsawBlock.getFrontFacing(this.jigsaw.state()));
        }
    }

    private record CandidatePlacement(
            @NotNull BlockPos position, @NotNull BoundingBox boundingBox, int groundLevelDelta) {}

    private record AllowedBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        private static @NotNull AllowedBounds create(
                final @NotNull BlockPos center,
                final JigsawStructure.@NotNull MaxDistance maxDistance,
                final @NotNull LevelHeightAccessor heightAccessor) {
            return new AllowedBounds(
                    center.getX() - maxDistance.horizontal(),
                    Math.max(center.getY() - maxDistance.vertical(), heightAccessor.getMinY()),
                    center.getZ() - maxDistance.horizontal(),
                    center.getX() + maxDistance.horizontal(),
                    Math.min(center.getY() + maxDistance.vertical(), heightAccessor.getMaxY()),
                    center.getZ() + maxDistance.horizontal());
        }

        private boolean containsDeflated(final @NotNull BoundingBox box) {
            return box.minX() + BOX_DEFLATE_INSET >= this.minX
                    && box.minY() + BOX_DEFLATE_INSET >= this.minY
                    && box.minZ() + BOX_DEFLATE_INSET >= this.minZ
                    && box.maxX() + BOX_DEFLATE_UPPER_OFFSET <= this.maxX + 1.0
                    && box.maxY() + BOX_DEFLATE_UPPER_OFFSET <= this.maxY + 1.0
                    && box.maxZ() + BOX_DEFLATE_UPPER_OFFSET <= this.maxZ + 1.0;
        }
    }

    private static final class BoxOccupancy {
        private final @NotNull Map<Long, List<BoundingBox>> buckets = new HashMap<>();

        private void add(final @NotNull BoundingBox box) {
            for (int bucketX = bucket(box.minX()); bucketX <= bucket(box.maxX()); bucketX++) {
                for (int bucketZ = bucket(box.minZ()); bucketZ <= bucket(box.maxZ()); bucketZ++) {
                    this.buckets
                            .computeIfAbsent(pack(bucketX, bucketZ), ignored -> new ArrayList<>())
                            .add(box);
                }
            }
        }

        private boolean intersectsDeflated(
                final @NotNull BoundingBox candidate,
                final @Nullable StagedDungeonPieceSpec exemptChain,
                final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes) {
            for (int bucketX = bucket(candidate.minX());
                    bucketX <= bucket(candidate.maxX());
                    bucketX++) {
                for (int bucketZ = bucket(candidate.minZ());
                        bucketZ <= bucket(candidate.maxZ());
                        bucketZ++) {
                    final List<BoundingBox> nearby = this.buckets.get(pack(bucketX, bucketZ));
                    if (nearby == null) {
                        continue;
                    }
                    for (final BoundingBox box : nearby) {
                        if (contains(box, candidate) && inChain(box, exemptChain, nodes)) {
                            continue;
                        }
                        if (overlapsDeflated(box, candidate)) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        private static boolean inChain(
                final @NotNull BoundingBox box,
                final @Nullable StagedDungeonPieceSpec start,
                final @NotNull Map<StagedDungeonPieceSpec, PieceNode> nodes) {
            for (StagedDungeonPieceSpec piece = start;
                    piece != null;
                    piece = nodes.get(piece).parent()) {
                if (piece.boundingBox() == box) {
                    return true;
                }
            }
            return false;
        }

        private static boolean overlapsDeflated(
                final @NotNull BoundingBox occupied, final @NotNull BoundingBox candidate) {
            return occupied.minX() < candidate.maxX() + BOX_DEFLATE_UPPER_OFFSET
                    && occupied.maxX() + 1.0 > candidate.minX() + BOX_DEFLATE_INSET
                    && occupied.minY() < candidate.maxY() + BOX_DEFLATE_UPPER_OFFSET
                    && occupied.maxY() + 1.0 > candidate.minY() + BOX_DEFLATE_INSET
                    && occupied.minZ() < candidate.maxZ() + BOX_DEFLATE_UPPER_OFFSET
                    && occupied.maxZ() + 1.0 > candidate.minZ() + BOX_DEFLATE_INSET;
        }

        private static boolean contains(
                final @NotNull BoundingBox occupied, final @NotNull BoundingBox candidate) {
            return occupied.minX() <= candidate.minX()
                    && occupied.minY() <= candidate.minY()
                    && occupied.minZ() <= candidate.minZ()
                    && occupied.maxX() >= candidate.maxX()
                    && occupied.maxY() >= candidate.maxY()
                    && occupied.maxZ() >= candidate.maxZ();
        }

        private static int bucket(final int coordinate) {
            return Math.floorDiv(coordinate, OCCUPANCY_BUCKET_SIZE);
        }

        private static long pack(final int x, final int z) {
            return ((long) x << Integer.SIZE) ^ (z & PACK_LOW_WORD_MASK);
        }
    }
}
