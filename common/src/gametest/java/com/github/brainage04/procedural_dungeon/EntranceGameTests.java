package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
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
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;

public enum EntranceGameTests {
    ;

    private static final int SURFACE_FOOTPRINT_INSET = 2;
    private static final int SURFACE_FOOTPRINT_SAMPLES = 3;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "entrance_falling_blocks_rest_on_the_entrance",
                        EntranceGameTests::fallingBlocksRestOnTheEntrance),
                new DungeonGameTestSuite.TestCase(
                        "entrance_surface_sits_at_terrain_height",
                        EntranceGameTests::surfaceSitsAtTerrainHeight));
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
                for (int attempt = 0; attempt < 8 && compiled.isEmpty(); attempt++) {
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
                final int surfaceY = entrance.position().getY() + localJigsawY - 1;
                final BoundingBox box = entrance.boundingBox();
                final int inset =
                        Math.min(
                                SURFACE_FOOTPRINT_INSET,
                                Math.min(box.maxX() - box.minX(), box.maxZ() - box.minZ()) / 2);
                int lowest = Integer.MAX_VALUE;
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
                        lowest = Math.min(lowest, firstFree);
                        helper.assertTrue(
                                firstFree > surfaceY,
                                "%s entrance floats above terrain at %d, %d: surface %d, terrain %d"
                                        .formatted(label, x, z, surfaceY, firstFree));
                    }
                }
                helper.assertTrue(
                        surfaceY == lowest - 1,
                        "%s entrance surface %d must sit on the lowest footprint terrain top %d"
                                .formatted(label, surfaceY, lowest - 1));
            }
        }
        helper.succeed();
    }
}
