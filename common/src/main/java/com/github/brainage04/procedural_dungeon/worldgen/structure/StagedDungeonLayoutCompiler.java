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
import net.minecraft.core.Registry;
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
import org.jetbrains.annotations.Nullable;

public final class StagedDungeonLayoutCompiler {
    private static final int OCCUPANCY_BUCKET_SIZE = 32;
    private static final String TRAP_POOL_SUFFIX = "/hallway/trap";
    private static final String TRAP_TEMPLATE_PREFIX = "dungeon/hallway/trap/";

    /**
     * Progression rooms attach to free room sockets and to free hallway ends, never to the start
     * room.
     */
    private static final Set<Identifier> PROGRESSION_SOCKET_TARGETS =
            Set.of(Identifier.withDefaultNamespace("room"), Identifier.withDefaultNamespace("end"));

    private static final Identifier HALLWAY_SOCKET_TARGET =
            Identifier.withDefaultNamespace("start");
    private static final int MAX_HALLWAY_EXTENSIONS = 4;
    private static final long MIN_KEY_VAULT_DISTANCE_SQR = 32L * 32L;

    private StagedDungeonLayoutCompiler() {}

    public static Optional<StagedDungeonLayout> compile(
            Structure.GenerationContext context,
            Holder<StructureTemplatePool> startPool,
            Optional<Identifier> startJigsawName,
            int maxDepth,
            BlockPos startPos,
            Optional<Heightmap.Types> projectStartToHeightmap,
            JigsawStructure.MaxDistance maxDistanceFromCenter,
            LiquidSettings liquidSettings) {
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

    /**
     * As above, with a room target: {@code rooms} above 0 grows the layout, at tier 5's branch
     * limits, until it holds exactly that many {@linkplain DungeonPieceKind#isRoom() rooms} with
     * the boss room and key vault, and gives no layout when it cannot. {@code maxDepth} still
     * bounds it.
     */
    public static Optional<StagedDungeonLayout> compile(
            Structure.GenerationContext context,
            Holder<StructureTemplatePool> startPool,
            Optional<Identifier> startJigsawName,
            int maxDepth,
            BlockPos startPos,
            Optional<Heightmap.Types> projectStartToHeightmap,
            JigsawStructure.MaxDistance maxDistanceFromCenter,
            LiquidSettings liquidSettings,
            int rooms) {
        return chooseStart(context, startPool, startJigsawName, startPos)
                .flatMap(
                        start ->
                                compile(
                                        context,
                                        start,
                                        startCentre(
                                                context, start, startPos, projectStartToHeightmap),
                                        maxDepth,
                                        startPos,
                                        maxDistanceFromCenter,
                                        rooms));
    }

    /**
     * Grows the layout from a start piece {@link #chooseStart} picked with the same {@code
     * context}, whose random it continues, standing at {@code centre} from {@link #startCentre}.
     */
    public static Optional<StagedDungeonLayout> compile(
            Structure.GenerationContext context,
            StartChoice start,
            BlockPos centre,
            int maxDepth,
            BlockPos startPos,
            JigsawStructure.MaxDistance maxDistanceFromCenter,
            int rooms) {
        long compileStart = DungeonGenerationProfiler.start();
        Optional<StagedDungeonLayout> layout =
                compileWithBoundingBoxes(
                        context, start, centre, maxDepth, startPos, maxDistanceFromCenter, rooms);
        if (compileStart != 0L) {
            DungeonGenerationProfiler.recordGraphExpansion(System.nanoTime() - compileStart);
        }
        return layout;
    }

    /**
     * The start piece of a layout: its element, rotation and the offset of its start jigsaw from
     * {@code startPos}. Picked before the layout is grown, as vanilla's {@code JigsawPlacement}
     * picks its start piece before it returns a generation stub, so the structure can name the
     * start piece's position for the biome check without compiling the whole layout.
     */
    public record StartChoice(StructurePoolElement element, Rotation rotation, BlockPos offset) {}

    /** Picks the start piece for a layout whose start jigsaw sits at {@code startPos}. */
    public static Optional<StartChoice> chooseStart(
            Structure.GenerationContext context,
            Holder<StructureTemplatePool> startPool,
            Optional<Identifier> startJigsawName,
            BlockPos startPos) {
        RandomSource random = context.random();
        Rotation startRotation = Rotation.getRandom(random);
        StructurePoolElement startElement = startPool.value().getRandomTemplate(random);
        if (startElement == EmptyPoolElement.INSTANCE) {
            return Optional.empty();
        }

        Optional<BlockPos> namedStartJigsawPos =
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
        BlockPos startJigsawPos = namedStartJigsawPos.orElse(startPos);
        return Optional.of(
                new StartChoice(startElement, startRotation, startJigsawPos.subtract(startPos)));
    }

    /**
     * The start piece's box before it is moved to the ground, with its start jigsaw at {@code
     * startPos}.
     */
    public static BoundingBox startBox(
            Structure.GenerationContext context, StartChoice start, BlockPos startPos) {
        return start.element()
                .getBoundingBox(
                        context.structureTemplateManager(),
                        startPos.subtract(start.offset()),
                        start.rotation());
    }

    /**
     * Where the start piece stands: the centre of its box, at the ground it is projected to (or at
     * its own floor without a heightmap), as in vanilla's {@code JigsawPlacement.addPieces}.
     */
    public static BlockPos startCentre(
            Structure.GenerationContext context,
            StartChoice start,
            BlockPos startPos,
            Optional<Heightmap.Types> projectStartToHeightmap) {
        BoundingBox startBox = startBox(context, start, startPos);
        int centreX = (startBox.maxX() + startBox.minX()) / 2;
        int centreZ = (startBox.maxZ() + startBox.minZ()) / 2;
        int groundY =
                projectStartToHeightmap
                        .map(
                                type ->
                                        startPos.getY()
                                                + context.chunkGenerator()
                                                        .getFirstFreeHeight(
                                                                centreX,
                                                                centreZ,
                                                                type,
                                                                context.heightAccessor(),
                                                                context.randomState()))
                        .orElse(startPos.getY() - start.offset().getY());
        return new BlockPos(centreX, groundY, centreZ);
    }

    /** The {@linkplain DungeonPieceKind#isRoom() rooms} among {@code pieces}. */
    public static int countRooms(List<StagedDungeonPieceSpec> pieces) {
        int rooms = 0;
        for (StagedDungeonPieceSpec piece : pieces) {
            if (DungeonPieceKind.of(piece.element()).isRoom()) rooms++;
        }
        return rooms;
    }

    private static Optional<StagedDungeonLayout> compileWithBoundingBoxes(
            Structure.GenerationContext context,
            StartChoice start,
            BlockPos centre,
            int maxDepth,
            BlockPos startPos,
            JigsawStructure.MaxDistance maxDistanceFromCenter,
            int rooms) {
        Registry<StructureTemplatePool> pools =
                context.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        StructureTemplateManager templateManager = context.structureTemplateManager();
        RandomSource random = context.random();
        StructurePoolElement startElement = start.element();
        Rotation startRotation = start.rotation();
        BlockPos startOffset = start.offset();
        BlockPos piecePos = startPos.subtract(startOffset);
        BoundingBox startBox = startBox(context, start, startPos);
        int locatorX = centre.getX();
        int locatorZ = centre.getZ();
        int locatorY = centre.getY();
        int startGroundY = startBox.minY() + startElement.getGroundLevelDelta();
        int startMoveY = locatorY - startGroundY;
        if (startMoveY != 0) {
            piecePos = piecePos.offset(0, startMoveY, 0);
            startBox = startBox.moved(0, startMoveY, 0);
        }

        if (!fitsWorldHeight(context.heightAccessor(), startBox)) {
            return Optional.empty();
        }

        BlockPos locator = new BlockPos(locatorX, locatorY + startOffset.getY(), locatorZ);
        AllowedBounds allowedBounds =
                AllowedBounds.create(locator, maxDistanceFromCenter, context.heightAccessor());
        BoxOccupancy occupancy = new BoxOccupancy();
        ArrayList<StagedDungeonPieceSpec> pieces = new ArrayList<>();
        Map<StagedDungeonPieceSpec, PieceNode> nodes = new IdentityHashMap<>();
        StagedDungeonPieceSpec startPiece =
                new StagedDungeonPieceSpec(
                        startElement,
                        piecePos,
                        startRotation,
                        startBox,
                        startElement.getGroundLevelDelta(),
                        true);
        pieces.add(startPiece);
        nodes.put(startPiece, new PieceNode(null, 0));
        occupancy.add(startBox);

        RoomGrowth growth = new RoomGrowth(rooms);
        SequencedPriorityIterator<PendingPiece> queue = new SequencedPriorityIterator<>();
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
            PendingPiece pending = queue.next();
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
        BoundingBox boundingBox =
                pieces.stream()
                        .map(StagedDungeonPieceSpec::boundingBox)
                        .reduce(BoundingBox::encapsulating)
                        .orElseThrow();
        List<Integer> parents = parentIndices(pieces, nodes);
        StagedDungeonLayout baseLayout =
                new StagedDungeonLayout(
                        context.chunkPos(), locator, boundingBox, List.copyOf(pieces));
        DungeonLockPlan lockPlan = DungeonLockPlanner.create(baseLayout, templateManager, random);
        return Optional.of(
                new StagedDungeonLayout(
                        context.chunkPos(),
                        locator,
                        boundingBox,
                        baseLayout.pieces(),
                        lockPlan,
                        parents));
    }

    /**
     * Cuts every passage that leads nowhere. A plain corridor or a staircase stays only when one of
     * its children that is not a trap stays, so every kept one leads, directly or through more
     * passages, to a room, a hallway-end nook, a spawner corridor or the start: one reverse walk
     * settles it, since children are always added after their parent. A trap is an overlay on its
     * corridor's floor and is never a reason to keep it; it goes with its corridor, and also when
     * it lies in the stretch of a kept corridor beyond its outermost open doorways, which placement
     * fills with rock ({@link DungeonDoorways}).
     *
     * <p>Runs before {@link DungeonLockPlanner#create}, so no lock entry can name a removed piece:
     * no lock target is in a corridor, staircase or trap. Piece positions, rotations and heights
     * never change, and a kept piece never loses a child that stays in the layout, so the parent
     * indices of the kept pieces are still valid.
     */
    private static void cutDeadEnds(
            List<StagedDungeonPieceSpec> pieces,
            Map<StagedDungeonPieceSpec, PieceNode> nodes,
            StructureTemplateManager templateManager) {
        int count = pieces.size();
        Map<StagedDungeonPieceSpec, Integer> indices = new IdentityHashMap<>(count);
        DungeonPieceKind[] kinds = new DungeonPieceKind[count];
        for (int i = 0; i < count; i++) {
            indices.put(pieces.get(i), i);
            kinds[i] = DungeonPieceKind.of(pieces.get(i).element());
        }
        int[] parents = new int[count];
        List<List<Integer>> children = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            children.add(new ArrayList<>());
        }
        for (int i = 0; i < count; i++) {
            StagedDungeonPieceSpec parent = nodes.get(pieces.get(i)).parent();
            parents[i] = parent == null ? -1 : indices.get(parent);
            if (parent != null) {
                children.get(parents[i]).add(i);
            }
        }

        boolean[] kept = new boolean[count];
        for (int i = count - 1; i >= 0; i--) {
            if (kinds[i] != DungeonPieceKind.CORRIDOR && kinds[i] != DungeonPieceKind.STAIRS) {
                kept[i] = true;
                continue;
            }
            for (int child : children.get(i)) {
                if (kept[child] && kinds[child] != DungeonPieceKind.TRAP) {
                    kept[i] = true;
                    break;
                }
            }
        }
        for (int i = 0; i < count; i++) {
            if (kinds[i] == DungeonPieceKind.TRAP && parents[i] >= 0 && !kept[parents[i]]) {
                kept[i] = false;
            }
        }
        removeCut(pieces, nodes, kept);

        List<List<BlockPos>> closures = DungeonDoorways.closures(pieces, templateManager);
        Map<StagedDungeonPieceSpec, Integer> keptIndices = new IdentityHashMap<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            keptIndices.put(pieces.get(i), i);
        }
        boolean[] keptTraps = new boolean[pieces.size()];
        for (int i = 0; i < pieces.size(); i++) {
            StagedDungeonPieceSpec piece = pieces.get(i);
            keptTraps[i] = true;
            StagedDungeonPieceSpec parent = nodes.get(piece).parent();
            if (DungeonPieceKind.of(piece.element()) != DungeonPieceKind.TRAP || parent == null) {
                continue;
            }
            for (BlockPos cell : closures.get(keptIndices.get(parent))) {
                if (piece.boundingBox().isInside(cell)) {
                    keptTraps[i] = false;
                    break;
                }
            }
        }
        removeCut(pieces, nodes, keptTraps);
    }

    private static void removeCut(
            List<StagedDungeonPieceSpec> pieces,
            Map<StagedDungeonPieceSpec, PieceNode> nodes,
            boolean[] kept) {
        Set<StagedDungeonPieceSpec> cut = Collections.newSetFromMap(new IdentityHashMap<>());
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

    private static List<Integer> parentIndices(
            List<StagedDungeonPieceSpec> pieces, Map<StagedDungeonPieceSpec, PieceNode> nodes) {
        Map<StagedDungeonPieceSpec, Integer> indices = new IdentityHashMap<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            indices.put(pieces.get(i), i);
        }
        ArrayList<Integer> parents = new ArrayList<>(pieces.size());
        for (StagedDungeonPieceSpec piece : pieces) {
            StagedDungeonPieceSpec parent = nodes.get(piece).parent();
            parents.add(parent == null ? -1 : indices.get(parent));
        }
        return List.copyOf(parents);
    }

    /**
     * Attaches the boss room to the deepest free room or hallway-end socket and the boss key vault
     * to the deepest free socket on a different branch, preferring sockets away from the boss room.
     * A branch is a subtree hanging off the hub, the first piece where the layout splits (the start
     * room, or the start room below a surface entrance). Both rooms are dead ends reached through
     * ordinary hallways, so every compiled layout has a walkable route to the key and to the boss
     * door. When a small layout has no free socket that fits, spare hallway sockets of the start
     * room grow extra hallways first, each a new branch; a layout that still has no room is
     * rejected.
     */
    private static boolean attachProgressionRooms(
            Structure.GenerationContext context,
            Registry<StructureTemplatePool> pools,
            StructureTemplateManager templateManager,
            RandomSource random,
            List<StagedDungeonPieceSpec> pieces,
            Map<StagedDungeonPieceSpec, PieceNode> nodes,
            BoxOccupancy occupancy,
            AllowedBounds allowedBounds) {
        if (!(pieces.getFirst().element() instanceof VariantSinglePoolElement start)) {
            return true;
        }

        Optional<Holder.Reference<StructureTemplatePool>> bossPool =
                pools.get(
                        DungeonProgressionRooms.pool(
                                start.variant(), DungeonProgressionRooms.BOSS_ROOM_POOL));
        Optional<Holder.Reference<StructureTemplatePool>> vaultPool =
                pools.get(
                        DungeonProgressionRooms.pool(
                                start.variant(), DungeonProgressionRooms.BOSS_KEY_VAULT_POOL));
        if (bossPool.isEmpty() || vaultPool.isEmpty()) {
            ProceduralDungeon.LOGGER.warn(
                    "Dungeon variant {} has no boss room or boss key vault pool", start.variant());
            return false;
        }

        LayoutGrowth growth =
                new LayoutGrowth(
                        context,
                        pools,
                        templateManager,
                        random,
                        pieces,
                        nodes,
                        occupancy,
                        allowedBounds);
        Optional<StagedDungeonPieceSpec> bossRoom =
                growth.attachProgressionRoom(bossPool.get(), sockets -> sockets);
        if (bossRoom.isEmpty()) {
            return false;
        }

        StagedDungeonPieceSpec boss = bossRoom.get();
        BlockPos bossCenter = boss.boundingBox().getCenter();
        return growth.attachProgressionRoom(
                        vaultPool.get(),
                        sockets -> {
                            // Extension hallways can split a single-child piece above the hub, so
                            // the hub is found again each attempt.
                            StagedDungeonPieceSpec hub = hub(pieces, nodes);
                            StagedDungeonPieceSpec bossBranch = branch(boss, hub, nodes);
                            ArrayList<RoomSocket> farFirst = new ArrayList<>(sockets.size());
                            ArrayList<RoomSocket> near = new ArrayList<>();
                            for (RoomSocket socket : sockets) {
                                StagedDungeonPieceSpec socketBranch =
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

    /** The first piece, going down from the root, that has more than one child. */
    private static StagedDungeonPieceSpec hub(
            List<StagedDungeonPieceSpec> pieces, Map<StagedDungeonPieceSpec, PieceNode> nodes) {
        StagedDungeonPieceSpec hub = pieces.getFirst();
        while (true) {
            StagedDungeonPieceSpec onlyChild = null;
            int children = 0;
            for (StagedDungeonPieceSpec piece : pieces) {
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

    /**
     * The child of {@code hub} whose subtree holds {@code piece}, or null for the hub and the
     * pieces above it.
     */
    private static StagedDungeonPieceSpec branch(
            StagedDungeonPieceSpec piece,
            StagedDungeonPieceSpec hub,
            Map<StagedDungeonPieceSpec, PieceNode> nodes) {
        StagedDungeonPieceSpec current = piece;
        while (current != null) {
            StagedDungeonPieceSpec parent = nodes.get(current).parent();
            if (parent == hub) {
                return current;
            }
            current = parent;
        }
        return null;
    }

    private static long horizontalDistanceSqr(BlockPos first, BlockPos second) {
        long dx = first.getX() - second.getX();
        long dz = first.getZ() - second.getZ();
        return dx * dx + dz * dz;
    }

    private record LayoutGrowth(
            Structure.GenerationContext context,
            Registry<StructureTemplatePool> pools,
            StructureTemplateManager templateManager,
            RandomSource random,
            List<StagedDungeonPieceSpec> pieces,
            Map<StagedDungeonPieceSpec, PieceNode> nodes,
            BoxOccupancy occupancy,
            AllowedBounds allowedBounds) {
        private Optional<StagedDungeonPieceSpec> attachProgressionRoom(
                Holder<StructureTemplatePool> pool, UnaryOperator<List<RoomSocket>> socketOrder) {
            List<StructurePoolElement> rooms = distinct(pool.value().getShuffledTemplates(random));
            for (int extensions = 0; ; extensions++) {
                Optional<StagedDungeonPieceSpec> room =
                        attachToFirstSocket(
                                socketOrder.apply(sockets(PROGRESSION_SOCKET_TARGETS)),
                                socket -> rooms,
                                false);
                if (room.isPresent() || extensions == MAX_HALLWAY_EXTENSIONS) {
                    return room;
                }
                if (attachToFirstSocket(
                                sockets(Set.of(HALLWAY_SOCKET_TARGET)),
                                this::socketPoolTemplates,
                                true)
                        .isEmpty()) {
                    return Optional.empty();
                }
            }
        }

        private List<StructurePoolElement> socketPoolTemplates(RoomSocket socket) {
            return pools.get(PoolAliasLookup.EMPTY.lookup(socket.jigsaw().pool()))
                    .map(pool -> distinct(pool.value().getShuffledTemplates(random)))
                    .orElse(List.of());
        }

        /**
         * Every horizontal socket with one of {@code targets}, deepest first; sockets at the same
         * depth are in random order. Jigsaws at BlockPos.ZERO bypass the branch limit, so sockets
         * skipped during expansion are offered too; occupied sockets are rejected later by the
         * collision check.
         */
        private List<RoomSocket> sockets(Set<Identifier> targets) {
            ArrayList<RoomSocket> sockets = new ArrayList<>();
            for (StagedDungeonPieceSpec piece : pieces) {
                for (StructureTemplate.JigsawBlockInfo jigsaw :
                        piece.element()
                                .getShuffledJigsawBlocks(
                                        templateManager, BlockPos.ZERO, piece.rotation(), random)) {
                    if (!targets.contains(jigsaw.target())
                            || !JigsawBlock.getFrontFacing(jigsaw.state())
                                    .getAxis()
                                    .isHorizontal()) {
                        continue;
                    }
                    StructureTemplate.JigsawBlockInfo placed =
                            jigsaw.withInfo(jigsaw.pos().offset(piece.position()), jigsaw.state());
                    sockets.add(new RoomSocket(piece, placed, nodes.get(piece).depth()));
                }
            }
            Util.shuffle(sockets, random);
            sockets.sort(Comparator.comparingInt(RoomSocket::depth).reversed());
            return sockets;
        }

        /**
         * Places the first candidate that fits any socket, in socket order. Progression rooms only
         * need an opposite facing entrance; hallway extensions must also match the socket's jigsaw
         * names.
         */
        private Optional<StagedDungeonPieceSpec> attachToFirstSocket(
                List<RoomSocket> sockets,
                Function<RoomSocket, List<StructurePoolElement>> candidatesForSocket,
                boolean matchJigsawNames) {
            for (RoomSocket socket : sockets) {
                StagedDungeonPieceSpec parent = socket.parent();
                BlockPos sourcePos = socket.jigsaw().pos();
                Direction sourceFacing = JigsawBlock.getFrontFacing(socket.jigsaw().state());
                int sourceDeltaY = sourcePos.getY() - parent.boundingBox().minY();
                boolean parentRigid =
                        parent.element().getProjection() == StructureTemplatePool.Projection.RIGID;

                for (StructurePoolElement candidate : candidatesForSocket.apply(socket)) {
                    for (Rotation rotation : Rotation.getShuffled(random)) {
                        List<StructureTemplate.JigsawBlockInfo> targetJigsaws =
                                candidate.getShuffledJigsawBlocks(
                                        templateManager, BlockPos.ZERO, rotation, random);
                        for (StructureTemplate.JigsawBlockInfo targetJigsaw : targetJigsaws) {
                            boolean attaches =
                                    matchJigsawNames
                                            ? JigsawBlock.canAttach(socket.jigsaw(), targetJigsaw)
                                            : JigsawBlock.getFrontFacing(targetJigsaw.state())
                                                    == sourceFacing.getOpposite();
                            if (!attaches) {
                                continue;
                            }

                            CandidatePlacement placement =
                                    createCandidatePlacement(
                                            context,
                                            parent,
                                            parentRigid,
                                            sourcePos,
                                            sourceFacing,
                                            sourceDeltaY,
                                            socket.attachmentPos(),
                                            candidate,
                                            rotation,
                                            targetJigsaw,
                                            templateManager);
                            if (!allowedBounds.containsDeflated(placement.boundingBox())
                                    || occupancy.intersectsDeflated(
                                            placement.boundingBox(), null, nodes)) {
                                continue;
                            }

                            StagedDungeonPieceSpec piece =
                                    new StagedDungeonPieceSpec(
                                            candidate,
                                            placement.position(),
                                            rotation,
                                            placement.boundingBox(),
                                            placement.groundLevelDelta());
                            pieces.add(piece);
                            nodes.put(piece, new PieceNode(parent, socket.depth() + 1));
                            occupancy.add(placement.boundingBox());
                            return Optional.of(piece);
                        }
                    }
                }
            }
            return Optional.empty();
        }
    }

    private static Optional<BlockPos> findNamedJigsaw(
            StructurePoolElement element,
            Identifier name,
            BlockPos pos,
            Rotation rotation,
            StructureTemplateManager templateManager,
            RandomSource random) {
        for (StructureTemplate.JigsawBlockInfo jigsaw :
                element.getShuffledJigsawBlocks(templateManager, pos, rotation, random)) {
            if (name.equals(jigsaw.name())) {
                return Optional.of(jigsaw.pos());
            }
        }
        return Optional.empty();
    }

    private static void expandChildren(
            Structure.GenerationContext context,
            Registry<StructureTemplatePool> pools,
            StructureTemplateManager templateManager,
            RandomSource random,
            List<StagedDungeonPieceSpec> pieces,
            Map<StagedDungeonPieceSpec, PieceNode> nodes,
            BoxOccupancy occupancy,
            SequencedPriorityIterator<PendingPiece> queue,
            StagedDungeonPieceSpec parent,
            int depth,
            int maxDepth,
            AllowedBounds allowedBounds,
            RoomGrowth growth) {
        StructurePoolElement parentElement = parent.element();
        BlockPos parentPos = parent.position();
        Rotation parentRotation = parent.rotation();
        boolean parentRigid =
                parentElement.getProjection() == StructureTemplatePool.Projection.RIGID;
        int parentMinY = parent.boundingBox().minY();

        for (StructureTemplate.JigsawBlockInfo sourceJigsaw :
                growth.jigsaws(parentElement, templateManager, parentPos, parentRotation, random)) {
            DungeonGenerationProfiler.recordGraphSourceJigsaw();
            BlockPos sourcePos = sourceJigsaw.pos();
            Direction sourceFacing = JigsawBlock.getFrontFacing(sourceJigsaw.state());
            BlockPos attachmentPos = sourcePos.relative(sourceFacing);
            int sourceDeltaY = sourcePos.getY() - parentMinY;
            Optional<Holder.Reference<StructureTemplatePool>> poolHolder =
                    pools.get(PoolAliasLookup.EMPTY.lookup(sourceJigsaw.pool()));
            if (poolHolder.isEmpty() || isUnexpectedEmptyPool(poolHolder.get())) {
                DungeonGenerationProfiler.recordGraphRejectedEmptyPool();
                continue;
            }

            Holder<StructureTemplatePool> fallback = poolHolder.get().value().getFallback();
            if (isUnexpectedEmptyPool(fallback)) {
                DungeonGenerationProfiler.recordGraphRejectedEmptyFallback();
                continue;
            }

            ArrayList<StructurePoolElement> candidates = new ArrayList<>();
            if (depth != maxDepth && !growth.full()) {
                candidates.addAll(poolHolder.get().value().getShuffledTemplates(random));
            }
            candidates.addAll(fallback.value().getShuffledTemplates(random));
            // Pools list a template once per weight; trying it again after it failed changes
            // nothing.
            distinct(candidates);
            candidates.sort(StagedDungeonLayoutCompiler::compareVerticalPreference);

            int placementPriority = sourceJigsaw.placementPriority();
            boolean acceptedForSource = false;
            boolean sawCandidate = false;
            boolean sawAttachMatch = false;
            boolean rejectedByOutOfBounds = false;
            boolean rejectedByCollision = false;
            for (StructurePoolElement candidate : candidates) {
                if (candidate == EmptyPoolElement.INSTANCE) {
                    break;
                }
                sawCandidate = true;
                DungeonGenerationProfiler.recordGraphCandidateElement();
                String candidateTemplate =
                        DungeonGenerationProfiler.isActive() ? candidateTemplate(candidate) : null;
                DungeonGenerationProfiler.recordGraphCandidateTemplate(candidateTemplate);

                for (Rotation rotation : Rotation.getShuffled(random)) {
                    List<StructureTemplate.JigsawBlockInfo> targetJigsaws =
                            candidate.getShuffledJigsawBlocks(
                                    templateManager, BlockPos.ZERO, rotation, random);

                    for (StructureTemplate.JigsawBlockInfo targetJigsaw : targetJigsaws) {
                        if (!JigsawBlock.canAttach(sourceJigsaw, targetJigsaw)) {
                            continue;
                        }
                        sawAttachMatch = true;
                        DungeonGenerationProfiler.recordGraphAttachMatch();
                        DungeonGenerationProfiler.recordGraphCandidateTemplateAttachMatch(
                                candidateTemplate);

                        CandidatePlacement placement =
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
                        // Deliberate: unlike vanilla, children sit inside parents only at traps.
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

                        StagedDungeonPieceSpec piece =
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
            StructureTemplate.JigsawBlockInfo sourceJigsaw, StructurePoolElement parentElement) {
        return isTrapPool(sourceJigsaw.pool().identifier()) || isTrapTemplate(parentElement);
    }

    private static boolean isTrapPool(Identifier pool) {
        String path = pool.getPath();
        return path.equals("dungeon/hallway/trap") || path.endsWith(TRAP_POOL_SUFFIX);
    }

    private static boolean isTrapTemplate(StructurePoolElement element) {
        return element instanceof VariantSinglePoolElement variantElement
                && isTrapTemplate(variantElement.templateLocation());
    }

    private static boolean isTrapTemplate(Identifier template) {
        return template.getNamespace().equals(ProceduralDungeon.MOD_ID)
                && template.getPath().startsWith(TRAP_TEMPLATE_PREFIX);
    }

    /**
     * Removes every repeat of an element in place, keeping its first position: a weighted shuffle
     * lists heavier templates earlier, so the first occurrences keep the pool's preference without
     * retrying a template.
     */
    private static List<StructurePoolElement> distinct(List<StructurePoolElement> elements) {
        int kept = 0;
        for (int i = 0; i < elements.size(); i++) {
            StructurePoolElement element = elements.get(i);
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

    private static String candidateTemplate(StructurePoolElement element) {
        if (element instanceof VariantSinglePoolElement variantElement) {
            return variantElement.templateLocation().toString();
        }
        return element.toString();
    }

    private static int compareVerticalPreference(
            StructurePoolElement first, StructurePoolElement second) {
        return Integer.compare(verticalPreference(first), verticalPreference(second));
    }

    private static int verticalPreference(StructurePoolElement element) {
        if (element == EmptyPoolElement.INSTANCE) {
            return 2;
        }
        return isUpStairTemplate(element) ? 1 : 0;
    }

    private static boolean isUpStairTemplate(StructurePoolElement element) {
        return element instanceof VariantSinglePoolElement variantElement
                && variantElement
                        .templateLocation()
                        .getPath()
                        .startsWith("dungeon/hallway/room/staircase_")
                && variantElement.templateLocation().getPath().endsWith("_up");
    }

    private static boolean isUnexpectedEmptyPool(Holder<StructureTemplatePool> pool) {
        return pool.value().size() == 0
                && !pool.unwrapKey()
                        .map(
                                key ->
                                        key.identifier()
                                                .equals(Identifier.withDefaultNamespace("empty")))
                        .orElse(false);
    }

    private static CandidatePlacement createCandidatePlacement(
            Structure.GenerationContext context,
            StagedDungeonPieceSpec parent,
            boolean parentRigid,
            BlockPos sourcePos,
            Direction sourceFacing,
            int sourceDeltaY,
            BlockPos attachmentPos,
            StructurePoolElement candidate,
            Rotation rotation,
            StructureTemplate.JigsawBlockInfo targetJigsaw,
            StructureTemplateManager templateManager) {
        BlockPos targetPos = targetJigsaw.pos();
        BlockPos candidatePos = attachmentPos.subtract(targetPos);
        BoundingBox candidateBox =
                candidate.getBoundingBox(templateManager, candidatePos, rotation);
        boolean candidateRigid =
                candidate.getProjection() == StructureTemplatePool.Projection.RIGID;
        int targetDeltaY = targetPos.getY();
        int connectionOffsetY = sourceDeltaY - targetDeltaY + sourceFacing.getStepY();
        int targetY;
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

        int moveY = targetY - candidateBox.minY();
        BoundingBox movedBox = candidateBox.moved(0, moveY, 0);
        BlockPos movedPos = candidatePos.offset(0, moveY, 0);

        int groundLevelDelta =
                candidateRigid
                        ? parent.groundLevelDelta() - connectionOffsetY
                        : candidate.getGroundLevelDelta();
        return new CandidatePlacement(movedPos, movedBox, groundLevelDelta);
    }

    private static boolean fitsWorldHeight(LevelHeightAccessor heightAccessor, BoundingBox box) {
        return box.minY() >= heightAccessor.getMinY() && box.maxY() <= heightAccessor.getMaxY();
    }

    private record PendingPiece(StagedDungeonPieceSpec piece, int depth) {}

    /**
     * How far a layout may grow. Without a room target ({@code rooms} 0) it grows until {@code
     * maxDepth} as natural generation does. With one it grows, at tier 5's branch limits, until it
     * holds {@code rooms - 2} {@linkplain DungeonPieceKind#isRoom() rooms}, so the boss room and
     * key vault that attach afterwards make it exactly {@code rooms}.
     */
    private static final class RoomGrowth {
        private static final int WIDEST_TIER = 5;
        private static final int PROGRESSION_ROOMS = 2;

        private final int rooms;
        private int grown;

        private RoomGrowth(int rooms) {
            this.rooms = rooms;
        }

        private boolean targeted() {
            return rooms > 0;
        }

        /** Whether new branches may still be offered the main pools. */
        private boolean full() {
            return targeted() && grown >= rooms - PROGRESSION_ROOMS;
        }

        private void placed(StagedDungeonPieceSpec piece) {
            if (DungeonPieceKind.of(piece.element()).isRoom()) grown++;
        }

        private List<StructureTemplate.JigsawBlockInfo> jigsaws(
                StructurePoolElement element,
                StructureTemplateManager templateManager,
                BlockPos pos,
                Rotation rotation,
                RandomSource random) {
            return targeted() && element instanceof VariantSinglePoolElement variant
                    ? variant.getShuffledJigsawBlocksAtTier(
                            templateManager, pos, rotation, random, WIDEST_TIER)
                    : element.getShuffledJigsawBlocks(templateManager, pos, rotation, random);
        }

        /** Whether a finished layout holds exactly the target; true without one. */
        private boolean met(List<StagedDungeonPieceSpec> pieces) {
            return !targeted() || countRooms(pieces) == rooms;
        }
    }

    /** The piece a piece was attached to (null for the root) and its jigsaw depth. */
    private record PieceNode(StagedDungeonPieceSpec parent, int depth) {}

    private record RoomSocket(
            StagedDungeonPieceSpec parent, StructureTemplate.JigsawBlockInfo jigsaw, int depth) {
        private BlockPos attachmentPos() {
            return jigsaw.pos().relative(JigsawBlock.getFrontFacing(jigsaw.state()));
        }
    }

    private record CandidatePlacement(
            BlockPos position, BoundingBox boundingBox, int groundLevelDelta) {}

    private record AllowedBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        private static AllowedBounds create(
                BlockPos center,
                JigsawStructure.MaxDistance maxDistance,
                LevelHeightAccessor heightAccessor) {
            return new AllowedBounds(
                    center.getX() - maxDistance.horizontal(),
                    Math.max(center.getY() - maxDistance.vertical(), heightAccessor.getMinY()),
                    center.getZ() - maxDistance.horizontal(),
                    center.getX() + maxDistance.horizontal(),
                    Math.min(center.getY() + maxDistance.vertical(), heightAccessor.getMaxY()),
                    center.getZ() + maxDistance.horizontal());
        }

        private boolean containsDeflated(BoundingBox box) {
            return box.minX() + 0.25 >= minX
                    && box.minY() + 0.25 >= minY
                    && box.minZ() + 0.25 >= minZ
                    && box.maxX() + 0.75 <= maxX + 1.0
                    && box.maxY() + 0.75 <= maxY + 1.0
                    && box.maxZ() + 0.75 <= maxZ + 1.0;
        }
    }

    private static final class BoxOccupancy {
        private final Map<Long, List<BoundingBox>> buckets = new HashMap<>();

        private void add(BoundingBox box) {
            for (int bucketX = bucket(box.minX()); bucketX <= bucket(box.maxX()); bucketX++) {
                for (int bucketZ = bucket(box.minZ()); bucketZ <= bucket(box.maxZ()); bucketZ++) {
                    buckets.computeIfAbsent(pack(bucketX, bucketZ), ignored -> new ArrayList<>())
                            .add(box);
                }
            }
        }

        private boolean intersectsDeflated(
                final BoundingBox candidate,
                final @Nullable StagedDungeonPieceSpec exemptChain,
                final Map<StagedDungeonPieceSpec, PieceNode> nodes) {
            for (int bucketX = bucket(candidate.minX());
                    bucketX <= bucket(candidate.maxX());
                    bucketX++) {
                for (int bucketZ = bucket(candidate.minZ());
                        bucketZ <= bucket(candidate.maxZ());
                        bucketZ++) {
                    List<BoundingBox> nearby = buckets.get(pack(bucketX, bucketZ));
                    if (nearby == null) {
                        continue;
                    }
                    for (BoundingBox box : nearby) {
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
                final BoundingBox box,
                final @Nullable StagedDungeonPieceSpec start,
                final Map<StagedDungeonPieceSpec, PieceNode> nodes) {
            for (StagedDungeonPieceSpec piece = start;
                    piece != null;
                    piece = nodes.get(piece).parent()) {
                if (piece.boundingBox() == box) {
                    return true;
                }
            }
            return false;
        }

        private static boolean overlapsDeflated(BoundingBox occupied, BoundingBox candidate) {
            return occupied.minX() < candidate.maxX() + 0.75
                    && occupied.maxX() + 1.0 > candidate.minX() + 0.25
                    && occupied.minY() < candidate.maxY() + 0.75
                    && occupied.maxY() + 1.0 > candidate.minY() + 0.25
                    && occupied.minZ() < candidate.maxZ() + 0.75
                    && occupied.maxZ() + 1.0 > candidate.minZ() + 0.25;
        }

        private static boolean contains(BoundingBox occupied, BoundingBox candidate) {
            return occupied.minX() <= candidate.minX()
                    && occupied.minY() <= candidate.minY()
                    && occupied.minZ() <= candidate.minZ()
                    && occupied.maxX() >= candidate.maxX()
                    && occupied.maxY() >= candidate.maxY()
                    && occupied.maxZ() >= candidate.maxZ();
        }

        private static int bucket(int coordinate) {
            return Math.floorDiv(coordinate, OCCUPANCY_BUCKET_SIZE);
        }

        private static long pack(int x, int z) {
            return ((long) x << 32) ^ (z & 0xffffffffL);
        }
    }
}
