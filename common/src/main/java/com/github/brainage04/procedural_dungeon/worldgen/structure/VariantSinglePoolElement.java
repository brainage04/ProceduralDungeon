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
import net.minecraft.world.level.block.Mirror;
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
    private static final int LOCAL_CLIP_MAX_SPAN = 16;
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
        super(delegate.getProjection(), delegate.getCornerConstraint());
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
                structureTemplateManager.getOrEmpty(this.delegate.getTemplateLocation());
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
                structureTemplateManager.getOrEmpty(this.delegate.getTemplateLocation());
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
        // A disjoint intersection is empty, not a box with inverted (and normalized) corners.
        if (!boundingBox.intersects(box)) {
            return true;
        }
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
                    structureTemplateManager.getOrEmpty(this.delegate.getTemplateLocation()),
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
            DungeonInteractionClearance.clear(
                    world,
                    this.clearanceCells(
                            structureTemplateManager.getOrEmpty(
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

    static long lootSeed(final long levelSeed, final @NotNull BlockPos pos) {
        final long seed =
                RandomSupport.mixStafford13(
                        levelSeed ^ (pos.asLong() * RandomSupport.GOLDEN_RATIO_64));
        // Zero asks the loot system to reroll on open (e.g. seed 0 at the origin).
        return seed == 0L ? RandomSupport.GOLDEN_RATIO_64 : seed;
    }

    private void placeGuardians(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull WorldGenLevel world,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull BoundingBox box) {
        final StructureTemplate template =
                structureTemplateManager.getOrEmpty(this.delegate.getTemplateLocation());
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

    public boolean spawnsEntitiesIn(
            final @NotNull StructureTemplateManager structureTemplateManager,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull BoundingBox box) {
        final StructureTemplate template =
                structureTemplateManager.getOrEmpty(this.delegate.getTemplateLocation());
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
        final boolean puzzle = DungeonPuzzleRooms.isPuzzle(template);
        final EnumDungeonPieceKind kind = EnumDungeonPieceKind.of(template);
        final Supplier<Boolean> place =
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
                                keepJigsaws);
        if (!puzzle && !kind.placedWhole()) {
            return kind == EnumDungeonPieceKind.ENTRANCE
                    ? StagedPlacementContext.placingEntranceTemplate(place)
                    : place.get();
        }
        final Supplier<Boolean> whole = () -> StagedPlacementContext.placingWholeTemplate(place);
        return puzzle ? StagedPlacementContext.placingPuzzleTemplate(whole) : whole.get();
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
                structureTemplateManager.getOrEmpty(this.delegate.getTemplateLocation());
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

    // Invert the chunk clip once instead of transforming every discarded block on every pass.
    static @NotNull BoundingBox localClip(
            final @NotNull BoundingBox clip,
            final @NotNull BlockPos origin,
            final @NotNull Rotation rotation) {
        final Rotation inverse =
                switch (rotation) {
                    case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
                    case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
                    default -> rotation;
                };
        return BoundingBox.fromCorners(
                new BlockPos(clip.minX(), clip.minY(), clip.minZ())
                        .subtract(origin)
                        .rotate(inverse),
                new BlockPos(clip.maxX(), clip.maxY(), clip.maxZ())
                        .subtract(origin)
                        .rotate(inverse));
    }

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
        BoundingBox local = null;
        int capacity = blocks.size();
        // Staged chunk clips are small finite boxes. Leave unbounded calls and processors
        // that need the whole template on the original world-coordinate path.
        if (perBlock
                && clip.getXSpan() > 0
                && clip.getXSpan() <= LOCAL_CLIP_MAX_SPAN
                && clip.getZSpan() > 0
                && clip.getZSpan() <= LOCAL_CLIP_MAX_SPAN
                && clip.getYSpan() > 0
                && settings.getMirror() == Mirror.NONE
                && settings.getRotationPivot().equals(BlockPos.ZERO)) {
            local = localClip(clip, pos, settings.getRotation());
            final long cells = (long) clip.getXSpan() * clip.getYSpan() * clip.getZSpan();
            capacity = (int) Math.min(capacity, cells);
        }
        final int roomSpawners = spawnerMarkers(blocks);
        final ArrayList<StructureTemplate.StructureBlockInfo> originalBlocks =
                new ArrayList<>(capacity);
        List<StructureTemplate.StructureBlockInfo> processedBlocks = new ArrayList<>(capacity);
        for (final StructureTemplate.StructureBlockInfo original : blocks) {
            if (local != null && !local.isInside(original.pos())) {
                continue;
            }
            final BlockPos transformedPos =
                    StructureTemplate.calculateRelativePosition(settings, original.pos())
                            .offset(pos);
            if (perBlock && local == null && !clip.isInside(transformedPos)) {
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
