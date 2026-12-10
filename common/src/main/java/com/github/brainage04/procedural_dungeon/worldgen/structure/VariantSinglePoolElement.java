package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.reward.DeepBossTables;
import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.TagValueInput;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class VariantSinglePoolElement extends StructurePoolElement {
    private static final @NotNull Identifier EMPTY_POOL = Identifier.withDefaultNamespace("empty");
    private static final int BARRIER_CLEAR_FLAGS =
            Block.UPDATE_INVISIBLE | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
    private static final int PLACE_BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final @NotNull Comparator<StructureTemplate.JigsawBlockInfo>
            HIGHEST_SELECTION_PRIORITY_FIRST =
                    Comparator.comparingInt(StructureTemplate.JigsawBlockInfo::selectionPriority)
                            .reversed();

    public static final @NotNull MapCodec<VariantSinglePoolElement> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            SinglePoolElement.CODEC.forGetter(
                                                    element -> element.delegate),
                                            Identifier.CODEC
                                                    .fieldOf("variant")
                                                    .forGetter(element -> element.variant),
                                            Codec.INT
                                                    .fieldOf("spawner_tier")
                                                    .forGetter(element -> element.spawnerTier),
                                            Codec.INT
                                                    .optionalFieldOf(
                                                            "branch_limit", Integer.MAX_VALUE)
                                                    .forGetter(element -> element.branchLimit))
                                    .apply(instance, VariantSinglePoolElement::new));

    private final @NotNull SinglePoolElement delegate;
    private final @NotNull Identifier variant;
    private final int spawnerTier;
    private final int branchLimit;
    private final @NotNull Map<
                    ResourceKey<StructureTemplatePool>, ResourceKey<StructureTemplatePool>>
            poolReplacementCache = new ConcurrentHashMap<>();
    // Geometry caches remember the template they were read from: a resource reload makes the
    // template manager load a
    // new template object, and the next lookup then reads the new geometry instead of the cached
    // one.
    private final @NotNull Map<Rotation, TemplateCache<List<StructureTemplate.JigsawBlockInfo>>>
            jigsawCache = new ConcurrentHashMap<>();
    private final @NotNull Map<Rotation, TemplateCache<BoundingBox>> boundingBoxCache =
            new ConcurrentHashMap<>();
    private final @NotNull Map<Rotation, TemplateCache<List<StructureTemplate.StructureBlockInfo>>>
            dataMarkerCache = new ConcurrentHashMap<>();
    private final @NotNull AtomicReference<TemplateCache<List<BlockPos>>> clearanceCache =
            new AtomicReference<>();

    public VariantSinglePoolElement(
            final @NotNull SinglePoolElement delegate,
            final @NotNull Identifier variant,
            final int spawnerTier,
            final int branchLimit) {
        super(delegate.getProjection());
        this.delegate = delegate;
        this.variant = variant;
        this.spawnerTier = spawnerTier;
        this.branchLimit = branchLimit;
    }

    public @NotNull Identifier templateLocation() {
        return this.delegate.getTemplateLocation();
    }

    public @NotNull Identifier variant() {
        return this.variant;
    }

    public int spawnerTier() {
        return this.spawnerTier;
    }

    @Override
    public @NotNull Vec3i getSize(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull Rotation rotation) {
        return this.delegate.getSize(structureTemplateManager, rotation);
    }

    @Override
    public @NotNull List<StructureTemplate.JigsawBlockInfo> getShuffledJigsawBlocks(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull RandomSource random) {
        return this.limitedJigsaws(
                structureTemplateManager, pos, rotation, random, this.branchLimit);
    }

    /**
     * {@link #getShuffledJigsawBlocks} with the branch limit this element's kind has at {@code
     * tier} instead of its own tier's: a room-targeted plan grows every tier's pieces with the
     * widest tier's limits, so size comes from the target and the tier keeps meaning difficulty. An
     * element generated without a limit stays without one. Consumes the random exactly as {@link
     * #getShuffledJigsawBlocks} does.
     */
    public @NotNull List<StructureTemplate.JigsawBlockInfo> getShuffledJigsawBlocksAtTier(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull RandomSource random,
            final int tier) {
        final int limit =
                this.branchLimit == Integer.MAX_VALUE
                        ? Integer.MAX_VALUE
                        : EnumDungeonPieceKind.of(this.templateLocation()).branchLimit(tier);
        return this.limitedJigsaws(structureTemplateManager, pos, rotation, random, limit);
    }

    private @NotNull List<StructureTemplate.JigsawBlockInfo> limitedJigsaws(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull RandomSource random,
            final int limit) {
        final List<StructureTemplate.JigsawBlockInfo> jigsaws =
                this.shuffledTranslatedJigsaws(structureTemplateManager, pos, rotation, random);
        final int expandableJigsaws = countExpandable(jigsaws);

        if (limit == Integer.MAX_VALUE || pos.equals(BlockPos.ZERO)) {
            DungeonGenerationProfiler.recordJigsaws(
                    jigsaws.size(), expandableJigsaws, jigsaws.size(), expandableJigsaws);
            return jigsaws;
        }

        final long branchStart = DungeonGenerationProfiler.start();
        final List<StructureTemplate.JigsawBlockInfo> limited = new ArrayList<>(jigsaws.size());
        int branches = 0;
        int keptExpandable = 0;
        for (final StructureTemplate.JigsawBlockInfo info : jigsaws) {
            if (!isExpandable(info) || branches++ < limit) {
                limited.add(info);
                if (isExpandable(info)) {
                    keptExpandable++;
                }
            }
        }
        if (branchStart != 0L) {
            DungeonGenerationProfiler.recordBranchLimit(System.nanoTime() - branchStart);
        }

        DungeonGenerationProfiler.recordJigsaws(
                jigsaws.size(), expandableJigsaws, limited.size(), keptExpandable);
        return limited;
    }

    private @NotNull List<StructureTemplate.JigsawBlockInfo> shuffledTranslatedJigsaws(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull RandomSource random) {
        final List<StructureTemplate.JigsawBlockInfo> base =
                this.cachedJigsaws(structureTemplateManager, rotation);
        final List<StructureTemplate.JigsawBlockInfo> translated =
                pos.equals(BlockPos.ZERO) ? new ArrayList<>(base) : translateJigsaws(base, pos);
        Util.shuffle(translated, random);
        translated.sort(HIGHEST_SELECTION_PRIORITY_FIRST);
        return translated;
    }

    private @NotNull List<StructureTemplate.JigsawBlockInfo> cachedJigsaws(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull Rotation rotation) {
        final StructureTemplate template =
                structureTemplateManager.getOrCreate(this.delegate.getTemplateLocation());
        final TemplateCache<List<StructureTemplate.JigsawBlockInfo>> cached =
                this.jigsawCache.get(rotation);
        if (cached != null && cached.template() == template) {
            return cached.value();
        }

        final long jigsawStart = DungeonGenerationProfiler.start();
        final List<StructureTemplate.JigsawBlockInfo> delegateJigsaws =
                template.getJigsaws(BlockPos.ZERO, rotation);
        if (jigsawStart != 0L) {
            DungeonGenerationProfiler.recordJigsawBlockLookup(System.nanoTime() - jigsawStart);
        }

        final long replacementStart = DungeonGenerationProfiler.start();
        ArrayList<StructureTemplate.JigsawBlockInfo> replacedJigsaws = null;
        for (int i = 0; i < delegateJigsaws.size(); i++) {
            final StructureTemplate.JigsawBlockInfo original = delegateJigsaws.get(i);
            final StructureTemplate.JigsawBlockInfo replaced = this.replacePool(original);
            if (replacedJigsaws != null) {
                replacedJigsaws.add(replaced);
            } else if (replaced != original) {
                replacedJigsaws = new ArrayList<>(delegateJigsaws.size());
                for (int previous = 0; previous < i; previous++) {
                    replacedJigsaws.add(delegateJigsaws.get(previous));
                }
                replacedJigsaws.add(replaced);
            }
        }
        if (replacementStart != 0L) {
            DungeonGenerationProfiler.recordPoolReplacement(System.nanoTime() - replacementStart);
        }

        final List<StructureTemplate.JigsawBlockInfo> jigsaws =
                List.copyOf(replacedJigsaws == null ? delegateJigsaws : replacedJigsaws);
        this.jigsawCache.put(rotation, new TemplateCache<>(template, jigsaws));
        return jigsaws;
    }

    private static @NotNull ArrayList<StructureTemplate.JigsawBlockInfo> translateJigsaws(
            final @NotNull List<StructureTemplate.JigsawBlockInfo> jigsaws,
            final @NotNull BlockPos offset) {
        final ArrayList<StructureTemplate.JigsawBlockInfo> translated =
                new ArrayList<>(jigsaws.size());
        for (final StructureTemplate.JigsawBlockInfo jigsaw : jigsaws) {
            translated.add(jigsaw.withInfo(jigsaw.pos().offset(offset), jigsaw.state()));
        }
        return translated;
    }

    private static int countExpandable(
            final @NotNull List<StructureTemplate.JigsawBlockInfo> jigsaws) {
        int expandable = 0;
        for (final StructureTemplate.JigsawBlockInfo jigsaw : jigsaws) {
            if (isExpandable(jigsaw)) {
                expandable++;
            }
        }
        return expandable;
    }

    private static boolean isExpandable(final StructureTemplate.@NotNull JigsawBlockInfo info) {
        return !info.pool().identifier().equals(EMPTY_POOL);
    }

    private StructureTemplate.@NotNull JigsawBlockInfo replacePool(
            final StructureTemplate.@NotNull JigsawBlockInfo info) {
        final ResourceKey<StructureTemplatePool> pool = info.pool();
        final ResourceKey<StructureTemplatePool> replacement =
                this.poolReplacementCache.computeIfAbsent(pool, this::replacementPool);
        if (replacement == pool) {
            return info;
        }

        return new StructureTemplate.JigsawBlockInfo(
                info.pos(),
                info.state(),
                info.jointType(),
                info.name(),
                replacement,
                info.target(),
                info.placementPriority(),
                info.selectionPriority());
    }

    private @NotNull ResourceKey<StructureTemplatePool> replacementPool(
            final @NotNull ResourceKey<StructureTemplatePool> pool) {
        final Identifier replacement =
                DungeonJigsawPoolReplacements.getReplacement(
                        pool.identifier(), this.variant, this.spawnerTier);
        if (replacement.equals(pool.identifier())) {
            return pool;
        }

        return ResourceKey.create(Registries.TEMPLATE_POOL, replacement);
    }

    @Override
    public @NotNull BoundingBox getBoundingBox(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation) {
        final StructureTemplate template =
                structureTemplateManager.getOrCreate(this.delegate.getTemplateLocation());
        TemplateCache<BoundingBox> cached = this.boundingBoxCache.get(rotation);
        if (cached == null || cached.template() != template) {
            final long start = DungeonGenerationProfiler.start();
            cached =
                    new TemplateCache<>(
                            template,
                            this.delegate.getBoundingBox(
                                    structureTemplateManager, BlockPos.ZERO, rotation));
            if (start != 0L) {
                DungeonGenerationProfiler.recordBoundingBoxLookup(System.nanoTime() - start);
            }
            this.boundingBoxCache.put(rotation, cached);
        }
        return cached.value().moved(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public boolean place(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull WorldGenLevel world,
            final @NotNull StructureManager structureAccessor,
            final @NotNull ChunkGenerator chunkGenerator,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull Rotation rotation,
            final @NotNull BoundingBox box,
            final @NotNull RandomSource random,
            final @NotNull LiquidSettings liquidSettings,
            final boolean keepJigsaws) {
        final BoundingBox boundingBox =
                this.getBoundingBox(structureTemplateManager, pos, rotation);
        final long placementStart = System.nanoTime();
        final boolean placed =
                this.placeFast(
                        structureTemplateManager,
                        world,
                        structureAccessor,
                        chunkGenerator,
                        pos,
                        pivot,
                        rotation,
                        box,
                        random,
                        liquidSettings,
                        keepJigsaws);
        if (placed) {
            assignLootSeeds(
                    world,
                    structureTemplateManager.getOrCreate(this.delegate.getTemplateLocation()),
                    rotation,
                    pos,
                    box,
                    StagedPlacementContext.fightTier(this.spawnerTier));
            this.placeGuardians(structureTemplateManager, world, pos, rotation, box);
            final BoundingBox placedBox =
                    new BoundingBox(
                            Math.max(boundingBox.minX(), box.minX()),
                            Math.max(boundingBox.minY(), box.minY()),
                            Math.max(boundingBox.minZ(), box.minZ()),
                            Math.min(boundingBox.maxX(), box.maxX()),
                            Math.min(boundingBox.maxY(), box.maxY()),
                            Math.min(boundingBox.maxZ(), box.maxZ()));
            // A dropped template air cell leaves the ground standing; clear the ones in front of
            // interactive blocks so
            // chests, doors, and puzzle mechanisms stay usable.
            DungeonInteractionClearance.clear(
                    world,
                    this.clearanceCells(
                            structureTemplateManager.getOrCreate(
                                    this.delegate.getTemplateLocation())),
                    pos,
                    rotation,
                    placedBox);
            if (world instanceof ServerLevel level
                    && DungeonPuzzleRooms.isPuzzle(this.delegate.getTemplateLocation())) {
                DungeonPuzzleRooms.finishPlacement(
                        level,
                        placedBox,
                        StagedPlacementContext.fightTier(
                                DungeonPuzzleRooms.tierOf(this.delegate.getTemplateLocation())),
                        EnumDungeonTheme.variantTheme(this.variant));
            }
        }
        if (DungeonGenerationProfiler.isActive()) {
            DungeonGenerationProfiler.recordPiece(
                    this.variant,
                    this.delegate.getTemplateLocation(),
                    boundingBox,
                    placed,
                    System.nanoTime() - placementStart);
        }
        return placed;
    }

    /**
     * Gives every container this part placed its own loot seed, derived from the level seed and the
     * container's position. A boss chest of a piece that fights at {@code tier} past the built
     * tiers rolls that tier's boss table ({@link DeepBossTables#key}).
     *
     * <p>Placement hands a container the next {@code nextLong()} of one RNG, but a piece is placed
     * in parts, one part per chunk ({@link StagedDungeonJob}), and every part restarts that RNG
     * from the piece's own seed ({@link StagedDungeonGenerationManager#placePiece}). Two chests of
     * one room that land in different parts therefore both draw the same first value and roll the
     * same loot, which is what an owner saw from the two chests of an enchanter room (29 Oct 2026).
     * A seed from the position instead keeps a chest's loot its own however the piece is split, and
     * a replay of the same dungeon rolls the same loot again.
     */
    private static void assignLootSeeds(
            final @NotNull WorldGenLevel world,
            final @NotNull StructureTemplate template,
            final @NotNull Rotation rotation,
            final @NotNull BlockPos pos,
            final @NotNull BoundingBox box,
            final int tier) {
        final StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        for (final StructureTemplate.Palette palette : template.palettes) {
            for (final StructureTemplate.StructureBlockInfo block : palette.blocks()) {
                if (block.nbt() == null || !block.nbt().contains("LootTable")) {
                    continue;
                }
                final BlockPos at =
                        StructureTemplate.calculateRelativePosition(settings, block.pos())
                                .offset(pos);
                if (!box.isInside(at)
                        || !(world.getBlockEntity(at) instanceof RandomizableContainer container)
                        || container.getLootTable() == null) {
                    continue;
                }
                container.setLootTable(
                        DeepBossTables.key(container.getLootTable(), tier),
                        lootSeed(world.getSeed(), at));
                if (container instanceof BlockEntity blockEntity) {
                    blockEntity.setChanged();
                }
            }
        }
    }

    /**
     * The loot seed of a container at {@code pos}: a mix of the level seed and the position that is
     * distinct for every position, so two chests never share the seed that decides their loot.
     */
    private static long lootSeed(final long levelSeed, final @NotNull BlockPos pos) {
        return RandomSupport.mixStafford13(
                levelSeed ^ (pos.asLong() * RandomSupport.GOLDEN_RATIO_64));
    }

    /**
     * Spawns the guardian of every {@link EnumDungeonGuardian} data marker and hangs the frames of
     * puzzle rooms. Markers are read straight from the template: the placement processors drop
     * structure blocks, so they never reach {@link #handleDataMarker}. Inside a staged job, each
     * spawn is tagged with the job, piece and marker index and is skipped when that entity already
     * exists.
     *
     * <p>Every marker's cell is written as the room's own air, whatever the marker is for. A
     * structure block is a spot rather than a block: the placement drops it ({@code
     * BlockIgnoreProcessor.STRUCTURE_BLOCK}, added by {@code SinglePoolElement#getSettings}, {@code
     * SinglePoolElement.java:172} in 26.3) and vanilla's {@code handleDataMarker} does nothing with
     * the marker ({@code StructurePoolElement.java:68}), so the cell would keep the world's block:
     * rock in a room buried in stone, and the water or lava of an aquifer in one carved into it.
     */
    private void placeGuardians(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull WorldGenLevel world,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull BoundingBox box) {
        final StructureTemplate template =
                structureTemplateManager.getOrCreate(this.delegate.getTemplateLocation());
        final StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        final StagedPlacementContext context = StagedPlacementContext.current();
        final List<StructureTemplate.StructureBlockInfo> markers =
                this.getDataMarkerBlocks(structureTemplateManager, template, pos, rotation);
        for (int index = 0; index < markers.size(); index++) {
            final StructureTemplate.StructureBlockInfo marker = markers.get(index);
            final BlockPos markerPos =
                    StructureTemplate.calculateRelativePosition(settings, marker.pos()).offset(pos);
            if (marker.nbt() == null || !box.isInside(markerPos)) {
                continue;
            }
            // Written before the marker is judged, so a marker this method does not act on (a
            // puzzle room's lane, clue and domain markers) is cleared too, and a replay clears it
            // again rather than leaving whatever a player put there.
            world.setBlock(markerPos, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            final String metadata = marker.nbt().getStringOr("metadata", "");
            final boolean frame = metadata.startsWith(DungeonPuzzleRooms.FRAME_MARKER);
            if (!frame && EnumDungeonGuardian.fromMarker(metadata).isEmpty()) {
                continue;
            }
            if (context != null
                    && world.getLevel() instanceof ServerLevel level
                    && context.spawned(level, index)) {
                continue;
            }
            final Optional<? extends Entity> spawned;
            if (frame) {
                spawned =
                        world instanceof ServerLevel level
                                ? Optional.of(
                                        DungeonPuzzleRooms.hangFrame(
                                                level, markerPos, rotation, metadata))
                                : Optional.empty();
            } else {
                spawned =
                        EnumDungeonGuardian.fromMarker(metadata)
                                .orElseThrow()
                                .spawn(
                                        world,
                                        markerPos,
                                        rotation,
                                        StagedPlacementContext.fightTier(this.spawnerTier));
            }
            if (context != null) {
                final int markerIndex = index;
                spawned.ifPresent(entity -> context.tag(entity, markerIndex));
            }
        }
    }

    /**
     * Whether placing this piece clipped to {@code box} can add entities: a guardian or frame
     * marker inside the box, or any entity stored in the template. Only such parts need the chunk's
     * entities loaded first, so a replay can find the tagged spawns it already made.
     */
    public boolean spawnsEntitiesIn(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull BoundingBox box) {
        final StructureTemplate template =
                structureTemplateManager.getOrCreate(this.delegate.getTemplateLocation());
        if (!template.entityInfoList.isEmpty()) {
            return true;
        }
        final StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        for (final StructureTemplate.StructureBlockInfo marker :
                this.getDataMarkerBlocks(structureTemplateManager, template, pos, rotation)) {
            final BlockPos markerPos =
                    StructureTemplate.calculateRelativePosition(settings, marker.pos()).offset(pos);
            if (marker.nbt() == null || !box.isInside(markerPos)) {
                continue;
            }
            final String metadata = marker.nbt().getStringOr("metadata", "");
            if (metadata.startsWith(DungeonPuzzleRooms.FRAME_MARKER)
                    || EnumDungeonGuardian.fromMarker(metadata).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private boolean placeFast(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull WorldGenLevel world,
            final @NotNull StructureManager structureAccessor,
            final @NotNull ChunkGenerator chunkGenerator,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull Rotation rotation,
            final @NotNull BoundingBox box,
            final @NotNull RandomSource random,
            final @NotNull LiquidSettings liquidSettings,
            final boolean keepJigsaws) {
        final Identifier template = this.delegate.getTemplateLocation();
        if (!DungeonPuzzleRooms.isPuzzle(template)
                && !EnumDungeonPieceKind.of(template).placedWhole()) {
            return this.placeBlocks(
                    structureTemplateManager,
                    world,
                    structureAccessor,
                    chunkGenerator,
                    pos,
                    pivot,
                    rotation,
                    box,
                    random,
                    liquidSettings,
                    keepJigsaws);
        }
        final Supplier<Boolean> whole =
                () ->
                        StagedPlacementContext.placingWholeTemplate(
                                () ->
                                        this.placeBlocks(
                                                structureTemplateManager,
                                                world,
                                                structureAccessor,
                                                chunkGenerator,
                                                pos,
                                                pivot,
                                                rotation,
                                                box,
                                                random,
                                                liquidSettings,
                                                keepJigsaws));
        return DungeonPuzzleRooms.isPuzzle(template)
                ? StagedPlacementContext.placingPuzzleTemplate(whole)
                : whole.get();
    }

    private boolean placeBlocks(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull WorldGenLevel world,
            final @NotNull StructureManager structureAccessor,
            final @NotNull ChunkGenerator chunkGenerator,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull Rotation rotation,
            final @NotNull BoundingBox box,
            final @NotNull RandomSource random,
            final @NotNull LiquidSettings liquidSettings,
            final boolean keepJigsaws) {
        final StructureTemplate template =
                structureTemplateManager.getOrCreate(this.delegate.getTemplateLocation());
        final StructurePlaceSettings settings =
                this.delegate.getSettings(rotation, box, liquidSettings, keepJigsaws);
        if (!canUseFastPlacement(template, settings)) {
            return this.delegate.place(
                    structureTemplateManager,
                    world,
                    structureAccessor,
                    chunkGenerator,
                    pos,
                    pivot,
                    rotation,
                    box,
                    random,
                    liquidSettings,
                    keepJigsaws);
        }

        final List<StructureTemplate.StructureBlockInfo> blocks =
                settings.getRandomPalette(template.palettes, pos).blocks();
        if (blocks.isEmpty()
                || template.getSize().getX() < 1
                || template.getSize().getY() < 1
                || template.getSize().getZ() < 1) {
            return false;
        }

        final BoundingBox boundingBox = settings.getBoundingBox();
        try (ProblemReporter.ScopedCollector problems =
                new ProblemReporter.ScopedCollector(ProceduralDungeon.LOGGER)) {
            placeProcessedBlocks(
                    world,
                    settings,
                    processBlockInfos(world, pos, pivot, settings, blocks, this.spawnerTier),
                    boundingBox,
                    random,
                    problems);
        }

        return true;
    }

    private @NotNull List<StructureTemplate.StructureBlockInfo> getDataMarkerBlocks(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull StructureTemplate template,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation) {
        if (template.palettes.size() == 1) {
            TemplateCache<List<StructureTemplate.StructureBlockInfo>> cached =
                    this.dataMarkerCache.get(rotation);
            if (cached == null || cached.template() != template) {
                cached =
                        new TemplateCache<>(
                                template,
                                List.copyOf(
                                        this.delegate.getDataMarkers(
                                                structureTemplateManager,
                                                BlockPos.ZERO,
                                                rotation,
                                                false)));
                this.dataMarkerCache.put(rotation, cached);
            }
            return cached.value();
        }
        return this.delegate.getDataMarkers(structureTemplateManager, pos, rotation, false);
    }

    /**
     * The template air cells in front of interactive blocks, read once per template: a resource
     * reload replaces the template object, and the next placement then reads the new cells.
     */
    private @NotNull List<BlockPos> clearanceCells(final @NotNull StructureTemplate template) {
        TemplateCache<List<BlockPos>> cached = this.clearanceCache.get();
        if (cached == null || cached.template() != template) {
            cached =
                    new TemplateCache<>(
                            template, List.copyOf(DungeonInteractionClearance.cells(template)));
            this.clearanceCache.set(cached);
        }
        return cached.value();
    }

    /**
     * Runs the processors over the template. Unless a processor evaluates the entire piece
     * (vanilla's {@link StructureProcessor#evaluatesEntirePieceState()}), blocks outside {@code
     * settings}' box are dropped first, so a piece placed one chunk at a time processes each block
     * once instead of once per chunk.
     */
    private static @NotNull List<StructureTemplate.StructureBlockInfo> processBlockInfos(
            final @NotNull WorldGenLevel world,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull StructurePlaceSettings settings,
            final @NotNull List<StructureTemplate.StructureBlockInfo> blocks,
            final int spawnerTier) {
        final List<StructureProcessor> processors = settings.getProcessors();
        final BoundingBox clip = settings.getBoundingBox();
        final boolean perBlock =
                clip != null
                        && processors.stream()
                                .noneMatch(StructureProcessor::evaluatesEntirePieceState);
        // The piece's spawners share its mob cap, so each needs to know how many of them there are.
        // The count comes
        // from the whole template, not from the part being placed, so a room split over chunks
        // still shares one cap.
        final int roomSpawners = spawnerMarkers(blocks);
        final ArrayList<StructureTemplate.StructureBlockInfo> originalBlocks =
                new ArrayList<>(blocks.size());
        List<StructureTemplate.StructureBlockInfo> processedBlocks = new ArrayList<>(blocks.size());
        for (final StructureTemplate.StructureBlockInfo original : blocks) {
            final BlockPos transformedPos =
                    StructureTemplate.calculateRelativePosition(settings, original.pos())
                            .offset(pos);
            if (perBlock && !clip.isInside(transformedPos)) {
                continue;
            }
            final CompoundTag nbt = original.nbt() == null ? null : original.nbt().copy();
            if (FusedDungeonProcessor.isSpawnerMarker(original.state(), nbt)) {
                nbt.putInt(FusedDungeonProcessor.SPAWNER_TIER_TAG, spawnerTier);
                nbt.putInt(FusedDungeonProcessor.SPAWNER_ROOM_COUNT_TAG, roomSpawners);
            }
            StructureTemplate.StructureBlockInfo current =
                    new StructureTemplate.StructureBlockInfo(transformedPos, original.state(), nbt);
            for (final StructureProcessor processor : processors) {
                if (current == null) {
                    break;
                }
                current =
                        processor.processBlock(
                                world, pos, pivot, original.pos(), current, settings);
            }
            if (current != null) {
                originalBlocks.add(original);
                processedBlocks.add(current);
            }
        }

        for (final StructureProcessor processor : processors) {
            processedBlocks =
                    processor.finalizeProcessing(
                            world, pos, pivot, originalBlocks, processedBlocks, settings);
        }
        return processedBlocks;
    }

    /**
     * How many spawner markers the piece's template holds: its spawners share its mob cap. Counted
     * from the whole template so every spawner of a room gets the same budget, even when the room
     * is placed chunk by chunk.
     */
    private static int spawnerMarkers(
            final @NotNull List<StructureTemplate.StructureBlockInfo> blocks) {
        int count = 0;
        for (final StructureTemplate.StructureBlockInfo block : blocks) {
            if (FusedDungeonProcessor.isSpawnerMarker(block.state(), block.nbt())) {
                count++;
            }
        }
        return Math.max(1, count);
    }

    private static void placeProcessedBlocks(
            final @NotNull WorldGenLevel world,
            final @NotNull StructurePlaceSettings settings,
            final @NotNull List<StructureTemplate.StructureBlockInfo> blocks,
            final @Nullable BoundingBox boundingBox,
            final @NotNull RandomSource random,
            final ProblemReporter.@NotNull ScopedCollector problems) {
        ArrayList<BlockPos> nbtPositions = null;
        for (final StructureTemplate.StructureBlockInfo blockInfo : blocks) {
            nbtPositions =
                    placeProcessedBlock(
                            world,
                            settings,
                            blockInfo,
                            boundingBox,
                            random,
                            problems,
                            nbtPositions);
        }
        markBlockEntitiesChanged(world, nbtPositions);
    }

    private static @Nullable ArrayList<BlockPos> placeProcessedBlock(
            final @NotNull WorldGenLevel world,
            final @NotNull StructurePlaceSettings settings,
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @Nullable BoundingBox boundingBox,
            final @NotNull RandomSource random,
            final ProblemReporter.@NotNull ScopedCollector problems,
            final @Nullable ArrayList<BlockPos> nbtPositions) {
        final BlockPos blockPos = blockInfo.pos();
        if (boundingBox != null && !boundingBox.isInside(blockPos)) {
            return nbtPositions;
        }

        final BlockState state =
                blockInfo.state().mirror(settings.getMirror()).rotate(settings.getRotation());
        final CompoundTag nbt = blockInfo.nbt();
        if (nbt != null) {
            world.setBlock(blockPos, Blocks.BARRIER.defaultBlockState(), BARRIER_CLEAR_FLAGS);
        }
        if (!world.setBlock(blockPos, state, PLACE_BLOCK_FLAGS) || nbt == null) {
            return nbtPositions;
        }

        final ArrayList<BlockPos> updatedPositions =
                nbtPositions == null ? new ArrayList<>() : nbtPositions;
        updatedPositions.add(blockPos);
        final BlockEntity blockEntity = world.getBlockEntity(blockPos);
        if (blockEntity == null) {
            return updatedPositions;
        }
        if (!SharedConstants.DEBUG_STRUCTURE_EDIT_MODE
                && blockEntity instanceof RandomizableContainer) {
            // Drawn anyway, so the piece's random keeps the sequence it had; place() then gives the
            // container a seed from its own position, which a piece split across chunks keeps
            // distinct (see assignLootSeeds).
            nbt.putLong("LootTableSeed", random.nextLong());
        }
        blockEntity.loadWithComponents(
                TagValueInput.create(
                        problems.forChild(blockEntity.problemPath()), world.registryAccess(), nbt));
        return updatedPositions;
    }

    private static void markBlockEntitiesChanged(
            final @NotNull WorldGenLevel world, final @Nullable List<BlockPos> nbtPositions) {
        if (nbtPositions == null) {
            return;
        }
        for (final BlockPos blockPos : nbtPositions) {
            final BlockEntity blockEntity = world.getBlockEntity(blockPos);
            if (blockEntity != null) {
                blockEntity.setChanged();
            }
        }
    }

    private static boolean canUseFastPlacement(
            final @NotNull StructureTemplate template,
            final @NotNull StructurePlaceSettings settings) {
        return settings.getKnownShape()
                && !settings.shouldApplyWaterlogging()
                && (settings.isIgnoreEntities() || template.entityInfoList.isEmpty());
    }

    @Override
    public @NotNull StructurePoolElement setProjection(
            final StructureTemplatePool.@NotNull Projection projection) {
        this.delegate.setProjection(projection);
        return super.setProjection(projection);
    }

    @Override
    public @NotNull StructurePoolElementType<?> getType() {
        return ModStructurePoolElementTypes.variantSinglePoolElement;
    }

    @Override
    public @NotNull String toString() {
        return "VariantSingle["
                + this.delegate
                + " -> "
                + this.variant
                + ", branches <= "
                + this.branchLimit
                + "]";
    }

    private record TemplateCache<T>(@NotNull StructureTemplate template, @NotNull T value) {}
}
