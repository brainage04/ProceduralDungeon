package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import org.jetbrains.annotations.NotNull;

/**
 * Whole floors and single pieces placed the way a dungeon is carved into rock: every piece's box
 * and the ring of cells around it are stone (or another host block) first, so a doorway that leads
 * nowhere shows that stone and a dropped cell keeps it. Each placement takes its own region of the
 * test world, away from the regions the other placing tests use.
 */
final class PlacedFloors {
    private static final @NotNull AtomicInteger REGIONS = new AtomicInteger();

    private PlacedFloors() {}

    /** Compiles {@code theme}'s floor at {@code tier}, carves it into stone and places it. */
    static @NotNull StagedDungeonLayout placeFloor(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier) {
        return placeFloor(level, theme, tier, Blocks.STONE);
    }

    /**
     * Compiles {@code theme}'s floor at {@code tier}, fills every piece's box and the ring round it
     * with {@code host}, the world the floor is carved into, and places it.
     */
    static @NotNull StagedDungeonLayout placeFloor(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier,
            final @NotNull Block host) {
        final BlockPos origin = nextOrigin();
        final StagedDungeonLayout layout =
                GenerateDungeonCommand.compileLayout(level, theme, tier, tier.size, origin)
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "Layout must compile: %s tier %d"
                                                        .formatted(
                                                                theme.getSerializedName(),
                                                                tier.tier)));
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            generateChunks(level, piece.boundingBox().inflatedBy(1));
            fill(level, piece.boundingBox().inflatedBy(1), host);
        }
        StagedDungeonGenerationManager.placeSynchronously(
                level, layout.pieces(), LiquidSettings.IGNORE_WATERLOGGING);
        return layout;
    }

    /** Carves {@code element} alone into stone at a fresh region and places it. */
    static @NotNull StagedDungeonPieceSpec placePiece(
            final @NotNull ServerLevel level, final @NotNull StructurePoolElement element) {
        final BlockPos origin = nextOrigin();
        final BoundingBox box =
                element.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        generateChunks(level, box.inflatedBy(1));
        fill(level, box.inflatedBy(1), Blocks.STONE);
        final StagedDungeonPieceSpec piece =
                new StagedDungeonPieceSpec(element, origin, Rotation.NONE, box, 0);
        StagedDungeonGenerationManager.placeSynchronously(
                level, List.of(piece), LiquidSettings.IGNORE_WATERLOGGING);
        return piece;
    }

    /**
     * Forces or releases the chunks under {@code layout}'s pieces, so fluids in them tick; the
     * empty chunks between the pieces stay unloaded.
     */
    static void forceChunks(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonLayout layout,
            final boolean forced) {
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            final BoundingBox box = piece.boundingBox();
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                    level.setChunkForced(x, z, forced);
                }
            }
        }
    }

    private static @NotNull BlockPos nextOrigin() {
        final int region = REGIONS.getAndIncrement();
        return new BlockPos(40960 + (region % 8) * 4096, 60, 40960 + (region / 8) * 4096);
    }

    private static void fill(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final @NotNull Block host) {
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            level.setBlock(pos, host.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void generateChunks(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                level.getChunk(x, z);
            }
        }
    }
}
