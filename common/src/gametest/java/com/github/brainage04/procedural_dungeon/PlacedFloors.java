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

final class PlacedFloors {
    private static final @NotNull AtomicInteger REGIONS = new AtomicInteger();

    private PlacedFloors() {}

    static @NotNull StagedDungeonLayout placeFloor(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier) {
        return placeFloor(level, theme, tier, Blocks.STONE);
    }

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
            DungeonGameTestUtil.generateChunks(level, piece.boundingBox().inflatedBy(1), 0);
            DungeonGameTestUtil.fill(level, piece.boundingBox().inflatedBy(1), host);
        }
        StagedDungeonGenerationManager.placeSynchronously(
                level, layout.pieces(), LiquidSettings.IGNORE_WATERLOGGING);
        return layout;
    }

    static @NotNull StagedDungeonPieceSpec placePiece(
            final @NotNull ServerLevel level, final @NotNull StructurePoolElement element) {
        return placePiece(level, element, Blocks.STONE);
    }

    static @NotNull StagedDungeonPieceSpec placePiece(
            final @NotNull ServerLevel level,
            final @NotNull StructurePoolElement element,
            final @NotNull Block host) {
        final BlockPos origin = nextOrigin();
        final BoundingBox box =
                element.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        DungeonGameTestUtil.generateChunks(level, box.inflatedBy(1), 0);
        DungeonGameTestUtil.fill(level, box.inflatedBy(1), host);
        final StagedDungeonPieceSpec piece =
                new StagedDungeonPieceSpec(element, origin, Rotation.NONE, box, 0);
        StagedDungeonGenerationManager.placeSynchronously(
                level, List.of(piece), LiquidSettings.IGNORE_WATERLOGGING);
        return piece;
    }

    static void forceChunks(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonLayout layout,
            final boolean forced) {
        for (final StagedDungeonPieceSpec piece : layout.pieces()) {
            DungeonGameTestUtil.forceChunks(level, piece.boundingBox(), forced);
        }
    }

    private static @NotNull BlockPos nextOrigin() {
        return DungeonGameTestUtil.gridOrigin(REGIONS, 40960, 60, 40960, 4096);
    }
}
