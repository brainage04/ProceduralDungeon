package com.github.brainage04.procedural_dungeon.worldgen.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jetbrains.annotations.NotNull;

public final class StagedDungeonBoundsPiece extends StructurePiece {
    public StagedDungeonBoundsPiece(final @NotNull BoundingBox boundingBox) {
        super(ModStructureTypes.stagedDungeonBounds, 0, boundingBox);
    }

    public StagedDungeonBoundsPiece(
            final @NotNull StructurePieceSerializationContext context,
            final @NotNull CompoundTag tag) {
        super(ModStructureTypes.stagedDungeonBounds, tag);
    }

    @Override
    protected void addAdditionalSaveData(
            final @NotNull StructurePieceSerializationContext context,
            final @NotNull CompoundTag tag) {}

    @Override
    public void postProcess(
            final @NotNull WorldGenLevel world,
            final @NotNull StructureManager structureManager,
            final @NotNull ChunkGenerator chunkGenerator,
            final @NotNull RandomSource random,
            final @NotNull BoundingBox box,
            final @NotNull ChunkPos chunkPos,
            final @NotNull BlockPos pivot) {}
}
