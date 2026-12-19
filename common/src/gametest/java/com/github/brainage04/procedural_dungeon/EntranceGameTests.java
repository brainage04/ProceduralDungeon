package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayoutCompiler;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.jetbrains.annotations.NotNull;

public enum EntranceGameTests {
    ;

    private static final int SURFACE_FOOTPRINT_INSET = 2;
    private static final int SURFACE_FOOTPRINT_SAMPLES = 3;
    private static final int API_ORIGIN_ATTEMPTS = 48;
    private static final int API_ORIGIN_Y = 100;
    private static final int WEATHERING_PLACEMENTS = 8;
    private static final int WEATHERING_ORIGIN_X = 32000;
    private static final int WEATHERING_ORIGIN_Y = 80;
    private static final int WEATHERING_ORIGIN_Z = 32000;
    private static final int WEATHERING_ORIGIN_STEP = 128;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "entrance_falling_blocks_rest_on_the_entrance",
                        EntranceGameTests::fallingBlocksRestOnTheEntrance),
                new DungeonGameTestSuite.TestCase(
                        "entrance_surface_sits_at_terrain_height",
                        EntranceGameTests::surfaceSitsAtTerrainHeight),
                new DungeonGameTestSuite.TestCase(
                        "entrance_archway_supports_survive_theme_weathering",
                        EntranceGameTests::archwaySupportsSurviveThemeWeathering));
    }

    public static void archwaySupportsSurviveThemeWeathering(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final VariantSinglePoolElement variant =
                entranceVariant(
                        level,
                        EnumDungeonTheme.DESERT_TOMB,
                        EnumDungeonTier.TIER_1,
                        "dungeon/entrance/tier_1/ruined_archway");
        final StructureTemplate template =
                level.getStructureTemplateManager().getOrCreate(variant.templateLocation());
        final StructureTemplate.JigsawBlockInfo start =
                template.getJigsaws(BlockPos.ZERO, Rotation.NONE).stream()
                        .filter(
                                jigsaw ->
                                        jigsaw.name()
                                                .equals(Identifier.withDefaultNamespace("start")))
                        .findFirst()
                        .orElseThrow();
        final int surfaceOffsetY = start.pos().getY() - 1;
        boolean weatheredWall = false;
        for (int placement = 0; placement < WEATHERING_PLACEMENTS; placement++) {
            final BlockPos origin =
                    new BlockPos(
                            WEATHERING_ORIGIN_X + placement * WEATHERING_ORIGIN_STEP,
                            WEATHERING_ORIGIN_Y,
                            WEATHERING_ORIGIN_Z);
            placeOnStone(level, variant, origin);
            final int surfaceY = origin.getY() + surfaceOffsetY;
            int raisedSupports = 0;
            for (final StructureBlockInfo raw :
                    template.filterBlocks(
                            origin, new StructurePlaceSettings(), Blocks.STONE_BRICKS)) {
                if (raw.pos().getY() <= surfaceY) {
                    continue;
                }
                raisedSupports++;
                final BlockState placed = level.getBlockState(raw.pos());
                helper.assertFalse(
                        placed.is(Blocks.STONE),
                        "Desert tomb archway support at %s was discarded by theme weathering"
                                .formatted(raw.pos().toShortString()));
                helper.assertTrue(
                        placed.canOcclude(),
                        "Desert tomb archway support at %s lost its full block shape: %s"
                                .formatted(raw.pos().toShortString(), placed));
            }
            helper.assertTrue(
                    raisedSupports > 0,
                    "Desert tomb tier 1 archway must place raised gateway supports");
            for (final StructureBlockInfo raw :
                    template.filterBlocks(
                            origin, new StructurePlaceSettings(), Blocks.COBBLESTONE)) {
                if (raw.pos().getY() > surfaceY
                        && level.getBlockState(raw.pos()).is(Blocks.STONE)) {
                    weatheredWall = true;
                }
            }
        }
        helper.assertTrue(
                weatheredWall,
                "The desert tomb theme processor must discard unprotected wall blocks");
        helper.succeed();
    }

    public static void fallingBlocksRestOnTheEntrance(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        final List<String> paletteFaults = new ArrayList<>();
        int entrances = 0;
        final Set<Identifier> themesWithEntrances = new HashSet<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            final Identifier poolId =
                    ProceduralDungeon.of(
                            RegistryKeyUtils.getKeyString(theme, EnumDungeonTier.TIER_1)
                                    + "/entrance");
            final StructureTemplatePool pool =
                    level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getValue(poolId);
            if (pool == null) {
                continue;
            }
            themesWithEntrances.add(poolId);
            final Set<Identifier> allowed = GeneratorSanityGameTests.themedBlocks(theme);
            final Set<Identifier> seen = new HashSet<>();
            for (final Pair<StructurePoolElement, Integer> entry : pool.getTemplates()) {
                if (!(entry.getFirst() instanceof VariantSinglePoolElement entrance)
                        || !seen.add(entrance.templateLocation())) {
                    continue;
                }
                entrances++;
                final StagedDungeonPieceSpec piece =
                        PlacedFloors.placePiece(level, entrance, Blocks.AIR);
                final BoundingBox box = piece.boundingBox();
                for (final BlockPos pos :
                        BlockPos.betweenClosed(
                                box.minX(),
                                box.minY() + 1,
                                box.minZ(),
                                box.maxX(),
                                box.maxY(),
                                box.maxZ())) {
                    final BlockState state = level.getBlockState(pos);
                    final Identifier blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    if (!state.isAir()
                            && !blockId.getPath().equals("jigsaw")
                            && !allowed.contains(blockId)) {
                        paletteFaults.add(
                                "%s %s: %s at %s"
                                        .formatted(
                                                theme.getSerializedName(),
                                                entrance.templateLocation().getPath(),
                                                blockId,
                                                pos.subtract(piece.position()).toShortString()));
                    }
                    if (state.getBlock() instanceof FallingBlock
                            && FallingBlock.isFree(level.getBlockState(pos.below()))) {
                        faults.add(
                                "%s %s: %s at %s"
                                        .formatted(
                                                theme.getSerializedName(),
                                                entrance.templateLocation().getPath(),
                                                state.getBlock().getDescriptionId(),
                                                pos.subtract(piece.position()).toShortString()));
                    }
                }
            }
        }
        helper.assertTrue(
                themesWithEntrances.size() >= 10,
                "Too few themes have a surface entrance: " + themesWithEntrances);
        helper.assertTrue(
                faults.isEmpty(),
                faults.size()
                        + " falling blocks of "
                        + entrances
                        + " entrances hang over air: "
                        + faults.subList(0, Math.min(10, faults.size())));
        helper.assertTrue(
                paletteFaults.isEmpty(),
                paletteFaults.size()
                        + " entrance blocks of "
                        + entrances
                        + " entrances keep blocks outside their theme palette: "
                        + paletteFaults.subList(0, Math.min(10, paletteFaults.size())));
        helper.succeed();
    }

    public static void surfaceSitsAtTerrainHeight(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final ChunkGenerator generator = level.getChunkSource().getGenerator();
        final RandomState randomState = level.getChunkSource().randomState();
        boolean routeChecked = false;
        for (final EnumDungeonTheme theme :
                List.of(EnumDungeonTheme.COBBLESTONE, EnumDungeonTheme.DESERT_TOMB)) {
            for (final EnumDungeonTier tier :
                    List.of(
                            EnumDungeonTier.TIER_1,
                            EnumDungeonTier.TIER_3,
                            EnumDungeonTier.TIER_5)) {
                final String label = "%s tier %d".formatted(theme.getSerializedName(), tier.tier);
                final ResourceKey<StructureTemplatePool> entrancePool =
                        RegistryKeyUtils.create(
                                Registries.TEMPLATE_POOL,
                                "%s/entrance"
                                        .formatted(RegistryKeyUtils.getKeyString(theme, tier)));
                Optional<StagedDungeonLayout> compiled = Optional.empty();
                for (int attempt = 0; attempt < 32 && compiled.isEmpty(); attempt++) {
                    final BlockPos origin =
                            new BlockPos(
                                    tier.tier * 512 + attempt * 1024,
                                    0,
                                    -tier.tier * 512 - attempt * 2048);
                    final Structure.GenerationContext context =
                            new Structure.GenerationContext(
                                    level.registryAccess(),
                                    generator,
                                    generator.getBiomeSource(),
                                    randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED),
                                    randomState,
                                    level.getStructureTemplateManager(),
                                    level.getSeed(),
                                    ChunkPos.containing(origin),
                                    level,
                                    ignored -> true);
                    compiled =
                            StagedDungeonLayoutCompiler.compile(
                                    context,
                                    level.registryAccess()
                                            .lookupOrThrow(Registries.TEMPLATE_POOL)
                                            .getOrThrow(entrancePool),
                                    Optional.of(Identifier.withDefaultNamespace("start")),
                                    tier.worldgenSize,
                                    origin,
                                    Optional.of(Heightmap.Types.WORLD_SURFACE_WG),
                                    new JigsawStructure.MaxDistance(tier.maxDistanceFromCenter),
                                    LiquidSettings.IGNORE_WATERLOGGING);
                }
                helper.assertTrue(compiled.isPresent(), "Entrance layouts must compile: " + label);
                final StagedDungeonPieceSpec entrance = compiled.get().pieces().getFirst();
                helper.assertTrue(
                        entrance.element() instanceof VariantSinglePoolElement,
                        "The entrance start piece must be a variant pool element: " + label);
                final VariantSinglePoolElement variant =
                        (VariantSinglePoolElement) entrance.element();
                final StructureTemplate template =
                        level.getStructureTemplateManager().getOrCreate(variant.templateLocation());
                final StructureTemplate.JigsawBlockInfo startJigsaw =
                        template.getJigsaws(BlockPos.ZERO, entrance.rotation()).stream()
                                .filter(
                                        jigsaw ->
                                                jigsaw.name()
                                                        .equals(
                                                                Identifier.withDefaultNamespace(
                                                                        "start")))
                                .findFirst()
                                .orElseThrow();
                final int localJigsawY = startJigsaw.pos().getY();
                final int surfaceY = entrance.position().getY() + localJigsawY - 1;
                final BoundingBox box = entrance.boundingBox();
                final int centerX = (box.minX() + box.maxX()) / 2;
                final int centerZ = (box.minZ() + box.maxZ()) / 2;
                final int centerFirstFree =
                        generator.getFirstFreeHeight(
                                centerX,
                                centerZ,
                                Heightmap.Types.WORLD_SURFACE_WG,
                                level,
                                randomState);
                helper.assertTrue(
                        surfaceY == centerFirstFree - 1,
                        "%s entrance surface %d must sit on its shaft terrain top %d"
                                .formatted(label, surfaceY, centerFirstFree - 1));
                helper.assertTrue(
                        StagedDungeonLayoutCompiler.fitsEntranceSurface(100, 98, 100 + 4),
                        "A two-block downhill and four-block uphill footprint must fit");
                helper.assertFalse(
                        StagedDungeonLayoutCompiler.fitsEntranceSurface(100, 97, 100),
                        "A three-block downhill footprint must be rejected");
                helper.assertFalse(
                        StagedDungeonLayoutCompiler.fitsEntranceSurface(100, 100, 105),
                        "A five-block uphill footprint must be rejected");
                helper.assertTrue(
                        StagedDungeonLayoutCompiler.fitsEntranceGround(100, 98),
                        "A two-block shallow shoreline must support an entrance");
                helper.assertFalse(
                        StagedDungeonLayoutCompiler.fitsEntranceGround(100, 97),
                        "Deep water must reject a land entrance");
                final int inset =
                        Math.min(
                                SURFACE_FOOTPRINT_INSET,
                                Math.min(box.maxX() - box.minX(), box.maxZ() - box.minZ()) / 2);
                int lowestTerrain = surfaceY;
                int highestTerrain = surfaceY;
                for (int ix = 0; ix < SURFACE_FOOTPRINT_SAMPLES; ix++) {
                    final int x =
                            box.minX()
                                    + inset
                                    + (box.maxX() - box.minX() - inset * 2)
                                            * ix
                                            / (SURFACE_FOOTPRINT_SAMPLES - 1);
                    for (int iz = 0; iz < SURFACE_FOOTPRINT_SAMPLES; iz++) {
                        final int z =
                                box.minZ()
                                        + inset
                                        + (box.maxZ() - box.minZ() - inset * 2)
                                                * iz
                                                / (SURFACE_FOOTPRINT_SAMPLES - 1);
                        final int firstFree =
                                generator.getFirstFreeHeight(
                                        x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                        lowestTerrain = Math.min(lowestTerrain, firstFree - 1);
                        highestTerrain = Math.max(highestTerrain, firstFree - 1);
                    }
                }
                helper.assertTrue(
                        StagedDungeonLayoutCompiler.fitsEntranceSurface(
                                surfaceY, lowestTerrain, highestTerrain),
                        "%s terrain around the entrance is outside the supported relief: %d..%d from %d"
                                .formatted(label, lowestTerrain, highestTerrain, surfaceY));
                if (!routeChecked) {
                    DungeonGameTestUtil.generateChunks(level, box.inflatedBy(1), 0);
                    final StructurePlaceSettings settings =
                            new StructurePlaceSettings().setRotation(entrance.rotation());
                    final List<StructureTemplate.StructureBlockInfo> surfaceBlocks =
                            template.filterBlocks(
                                    entrance.position(), settings, Blocks.COBBLESTONE);
                    final List<BlockPos> supportedColumns = new ArrayList<>();
                    for (final StructureTemplate.StructureBlockInfo block : surfaceBlocks) {
                        final BlockPos pos = block.pos();
                        if (pos.getY() == surfaceY + 1
                                && (Math.abs(pos.getX() - centerX) > 3
                                        || Math.abs(pos.getZ() - centerZ) > 3)
                                && level.getBlockState(
                                                new BlockPos(pos.getX(), surfaceY, pos.getZ()))
                                        .canOcclude()
                                && level.getBlockState(
                                                new BlockPos(pos.getX(), surfaceY - 1, pos.getZ()))
                                        .canOcclude()
                                && level.getBlockState(
                                                new BlockPos(pos.getX(), surfaceY - 2, pos.getZ()))
                                        .canOcclude()) {
                            supportedColumns.add(pos);
                            if (supportedColumns.size() == 4) {
                                break;
                            }
                        }
                    }
                    helper.assertTrue(
                            supportedColumns.size() == 4,
                            "%s needs four peripheral surface columns for the support check"
                                    .formatted(label));
                    for (final BlockPos supported : supportedColumns.subList(0, 3)) {
                        final BlockPos lowered =
                                new BlockPos(supported.getX(), surfaceY, supported.getZ());
                        level.setBlockAndUpdate(lowered, Blocks.AIR.defaultBlockState());
                        level.setBlockAndUpdate(lowered.below(), Blocks.AIR.defaultBlockState());
                    }
                    final BlockPos sentinel = supportedColumns.get(3);
                    final BlockPos sentinelLowered =
                            new BlockPos(sentinel.getX(), surfaceY, sentinel.getZ());
                    level.setBlockAndUpdate(sentinelLowered, Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(
                            sentinelLowered.below(), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(
                            sentinelLowered.below(2), Blocks.AIR.defaultBlockState());
                    StagedDungeonGenerationManager.placeSynchronously(
                            level, List.of(entrance), LiquidSettings.IGNORE_WATERLOGGING);
                    final BlockPos shaftTop = startJigsaw.pos().offset(entrance.position());
                    for (final BlockPos supported : supportedColumns.subList(0, 3)) {
                        final BlockPos lowered =
                                new BlockPos(supported.getX(), surfaceY, supported.getZ());
                        helper.assertTrue(
                                level.getBlockState(lowered).canOcclude()
                                        && level.getBlockState(lowered.below()).canOcclude()
                                        && level.getBlockState(lowered.below(2)).canOcclude(),
                                "%s surface column lost its two-block foundation at %s"
                                        .formatted(label, lowered));
                    }
                    helper.assertTrue(
                            level.getBlockState(sentinelLowered).canOcclude()
                                    && level.getBlockState(sentinelLowered.below()).canOcclude(),
                            "%s sentinel surface column lost its two-block foundation at %s"
                                    .formatted(label, sentinelLowered));
                    helper.assertTrue(
                            level.getBlockState(sentinelLowered.below(2)).isAir(),
                            "%s built a deep exposed foundation at %s"
                                    .formatted(label, sentinelLowered.below(2)));
                    for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            final BlockPos surface =
                                    new BlockPos(centerX + dx, surfaceY + 1, centerZ + dz);
                            if (!level.getBlockState(surface).isAir()) {
                                helper.assertTrue(
                                        level.getBlockState(surface.below()).canOcclude(),
                                        "%s surface block floats over the shaft at %s"
                                                .formatted(label, surface));
                            }
                        }
                    }
                    helper.assertTrue(
                            shaftTop.getY() == surfaceY + 1,
                            "%s shaft marker must sit above the entrance surface".formatted(label));
                    helper.assertTrue(
                            level.getBlockState(shaftTop).isAir(),
                            "%s shaft opening is blocked at %s: %s"
                                    .formatted(label, shaftTop, level.getBlockState(shaftTop)));
                    helper.assertTrue(
                            level.getBlockState(shaftTop.above()).isAir(),
                            "%s route above the shaft is blocked at %s"
                                    .formatted(label, shaftTop.above()));
                    helper.assertTrue(
                            level.getBlockState(shaftTop.below()).is(Blocks.SCAFFOLDING),
                            "%s shaft must reach its scaffolding at %s: %s"
                                    .formatted(
                                            label,
                                            shaftTop.below(),
                                            level.getBlockState(shaftTop.below())));
                    routeChecked = true;
                }
            }
        }
        helper.assertTrue(routeChecked, "No entrance layout placed to check its surface route");

        final ResourceKey<StructureTemplatePool> apiPool =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        "%s/entrance"
                                .formatted(
                                        RegistryKeyUtils.getKeyString(
                                                EnumDungeonTheme.COBBLESTONE,
                                                EnumDungeonTier.TIER_1)));
        final Set<String> seenTemplates = new HashSet<>();
        for (int attempt = 0; attempt < API_ORIGIN_ATTEMPTS; attempt++) {
            final BlockPos origin =
                    new BlockPos(4096 + attempt * 256, API_ORIGIN_Y, -4096 - attempt * 256);
            final Structure.GenerationContext context =
                    new Structure.GenerationContext(
                            level.registryAccess(),
                            generator,
                            generator.getBiomeSource(),
                            randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED),
                            randomState,
                            level.getStructureTemplateManager(),
                            level.getSeed(),
                            ChunkPos.containing(origin),
                            level,
                            ignored -> true);
            final Optional<StagedDungeonLayout> compiled =
                    StagedDungeonLayoutCompiler.compile(
                            context,
                            level.registryAccess()
                                    .lookupOrThrow(Registries.TEMPLATE_POOL)
                                    .getOrThrow(apiPool),
                            Optional.of(Identifier.withDefaultNamespace("start")),
                            EnumDungeonTier.TIER_1.worldgenSize,
                            origin,
                            Optional.empty(),
                            new JigsawStructure.MaxDistance(
                                    EnumDungeonTier.TIER_1.maxDistanceFromCenter),
                            LiquidSettings.IGNORE_WATERLOGGING);
            if (compiled.isEmpty()) {
                continue;
            }
            final StagedDungeonPieceSpec entrance = compiled.get().pieces().getFirst();
            final VariantSinglePoolElement variant = (VariantSinglePoolElement) entrance.element();
            final String templateName = variant.templateLocation().getPath();
            final StructureTemplate template =
                    level.getStructureTemplateManager().getOrCreate(variant.templateLocation());
            final int localJigsawY =
                    template.getJigsaws(BlockPos.ZERO, entrance.rotation()).stream()
                            .filter(
                                    jigsaw ->
                                            jigsaw.name()
                                                    .equals(
                                                            Identifier.withDefaultNamespace(
                                                                    "start")))
                            .findFirst()
                            .orElseThrow()
                            .pos()
                            .getY();
            helper.assertTrue(
                    entrance.position().getY() == origin.getY() - localJigsawY - 1,
                    "%s API entrance shifted off the requested origin: minY %d from origin %d and marker %d"
                            .formatted(
                                    templateName,
                                    entrance.position().getY(),
                                    origin.getY(),
                                    localJigsawY));
            seenTemplates.add(templateName);
            if (seenTemplates.size() == 3) {
                break;
            }
        }
        helper.assertTrue(
                seenTemplates.size() == 3,
                "API entrance plans must cover all three templates, saw " + seenTemplates);
        strongholdSupportSurvivesAging(level, helper);
        courtyardSlabRestsOnShaftWall(level, helper);
        helper.succeed();
    }

    private static void strongholdSupportSurvivesAging(
            final @NotNull ServerLevel level, final @NotNull GameTestHelper helper) {
        final VariantSinglePoolElement variant =
                entranceVariant(
                        level,
                        EnumDungeonTheme.STRONGHOLD,
                        EnumDungeonTier.TIER_1,
                        "dungeon/entrance/tier_1/ruined_archway");
        final BlockPos origin = new BlockPos(31000, 80, 31000);
        final StructureTemplate template =
                level.getStructureTemplateManager().getOrCreate(variant.templateLocation());
        placeOnStone(level, variant, origin);
        for (final StructureTemplate.StructureBlockInfo block :
                template.filterBlocks(origin, new StructurePlaceSettings(), Blocks.STONE_BRICKS)) {
            final BlockState state = level.getBlockState(block.pos());
            helper.assertTrue(
                    state.isCollisionShapeFullBlock(level, block.pos()),
                    "Stronghold entrance support aged into a non-full block at %s: %s"
                            .formatted(block.pos(), state));
        }
    }

    private static void courtyardSlabRestsOnShaftWall(
            final @NotNull ServerLevel level, final @NotNull GameTestHelper helper) {
        final VariantSinglePoolElement variant =
                entranceVariant(
                        level,
                        EnumDungeonTheme.COBBLESTONE,
                        EnumDungeonTier.TIER_3,
                        "dungeon/entrance/tier_3/sunken_courtyard");
        final BlockPos origin = new BlockPos(31000, 80, 31500);
        final StructureTemplate template =
                level.getStructureTemplateManager().getOrCreate(variant.templateLocation());
        final BoundingBox box =
                variant.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        final int centerX = (box.minX() + box.maxX()) / 2;
        final int centerZ = (box.minZ() + box.maxZ()) / 2;
        final StructureTemplate.JigsawBlockInfo start =
                template.getJigsaws(origin, Rotation.NONE).stream()
                        .filter(
                                jigsaw ->
                                        jigsaw.name()
                                                .equals(Identifier.withDefaultNamespace("start")))
                        .findFirst()
                        .orElseThrow();
        final int surfaceY = start.pos().getY() - 1;
        final BlockPos slab =
                template
                        .filterBlocks(origin, new StructurePlaceSettings(), Blocks.COBBLESTONE_SLAB)
                        .stream()
                        .map(StructureTemplate.StructureBlockInfo::pos)
                        .filter(
                                pos ->
                                        pos.getY() == surfaceY + 1
                                                && Math.max(
                                                                Math.abs(pos.getX() - centerX),
                                                                Math.abs(pos.getZ() - centerZ))
                                                        == 3)
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "Tier 3 courtyard needs a radius-three slab"));
        DungeonGameTestUtil.generateChunks(level, box.inflatedBy(1), 0);
        DungeonGameTestUtil.fill(level, box.inflatedBy(1), Blocks.STONE);
        level.setBlockAndUpdate(
                new BlockPos(slab.getX(), surfaceY, slab.getZ()), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(
                new BlockPos(slab.getX(), surfaceY - 1, slab.getZ()),
                Blocks.AIR.defaultBlockState());
        StagedDungeonGenerationManager.placeSynchronously(
                level,
                List.of(new StagedDungeonPieceSpec(variant, origin, Rotation.NONE, box, 0, true)),
                LiquidSettings.IGNORE_WATERLOGGING);
        final BlockPos support = new BlockPos(slab.getX(), surfaceY, slab.getZ());
        helper.assertTrue(
                !level.getBlockState(slab).isAir()
                        && level.getBlockState(support).isCollisionShapeFullBlock(level, support),
                "Courtyard slab at %s lost its shaft-wall support at %s".formatted(slab, support));
    }

    private static @NotNull VariantSinglePoolElement entranceVariant(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier,
            final @NotNull String templatePath) {
        final ResourceKey<StructureTemplatePool> poolKey =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        "%s/entrance".formatted(RegistryKeyUtils.getKeyString(theme, tier)));
        final StructureTemplatePool pool =
                level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getValue(poolKey);
        if (pool == null) {
            throw new AssertionError("Missing entrance pool " + poolKey.identifier());
        }
        return pool.getTemplates().stream()
                .map(Pair::getFirst)
                .filter(VariantSinglePoolElement.class::isInstance)
                .map(VariantSinglePoolElement.class::cast)
                .filter(variant -> variant.templateLocation().getPath().equals(templatePath))
                .findFirst()
                .orElseThrow(
                        () ->
                                new AssertionError(
                                        "Missing entrance template %s in pool %s"
                                                .formatted(templatePath, poolKey.identifier())));
    }

    private static void placeOnStone(
            final @NotNull ServerLevel level,
            final @NotNull VariantSinglePoolElement variant,
            final @NotNull BlockPos origin) {
        final BoundingBox box =
                variant.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        DungeonGameTestUtil.generateChunks(level, box.inflatedBy(1), 0);
        DungeonGameTestUtil.fill(level, box.inflatedBy(1), Blocks.STONE);
        StagedDungeonGenerationManager.placeSynchronously(
                level,
                List.of(new StagedDungeonPieceSpec(variant, origin, Rotation.NONE, box, 0, true)),
                LiquidSettings.IGNORE_WATERLOGGING);
    }
}
