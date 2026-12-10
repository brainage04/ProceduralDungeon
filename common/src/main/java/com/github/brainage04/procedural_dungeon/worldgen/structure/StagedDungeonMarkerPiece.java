package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import org.jetbrains.annotations.NotNull;

public final class StagedDungeonMarkerPiece extends StructurePiece {
    private final @NotNull ChunkPos startChunk;
    private final @NotNull List<StagedDungeonPieceSpec> pieces;
    private final @NotNull LiquidSettings liquidSettings;
    private final @NotNull DungeonLockPlan lockPlan;

    public StagedDungeonMarkerPiece(
            final @NotNull ChunkPos startChunk,
            final @NotNull BoundingBox boundingBox,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull DungeonLockPlan lockPlan) {
        super(ModStructureTypes.stagedDungeonMarker, 0, boundingBox);
        this.startChunk = startChunk;
        this.pieces = List.copyOf(pieces);
        this.liquidSettings = liquidSettings;
        this.lockPlan = lockPlan;
    }

    public StagedDungeonMarkerPiece(
            final @NotNull StructurePieceSerializationContext context,
            final @NotNull CompoundTag tag) {
        super(ModStructureTypes.stagedDungeonMarker, tag);
        this.startChunk =
                new ChunkPos(tag.getIntOr("start_chunk_x", 0), tag.getIntOr("start_chunk_z", 0));
        this.liquidSettings =
                tag.read("liquid_settings", LiquidSettings.CODEC)
                        .orElse(LiquidSettings.IGNORE_WATERLOGGING);
        this.lockPlan = tag.read("lock_plan", DungeonLockPlan.CODEC).orElse(DungeonLockPlan.EMPTY);

        final RegistryOps<Tag> ops =
                context.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        this.pieces =
                tag.read("pieces", StagedDungeonPieceSpec.CODEC.listOf(), ops).orElse(List.of());
    }

    @Override
    protected void addAdditionalSaveData(
            final @NotNull StructurePieceSerializationContext context,
            final @NotNull CompoundTag tag) {
        tag.putInt("start_chunk_x", this.startChunk.x());
        tag.putInt("start_chunk_z", this.startChunk.z());
        tag.store("liquid_settings", LiquidSettings.CODEC, this.liquidSettings);
        tag.store("lock_plan", DungeonLockPlan.CODEC, this.lockPlan);

        final RegistryOps<Tag> ops =
                context.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        tag.store("pieces", StagedDungeonPieceSpec.CODEC.listOf(), ops, this.pieces);
    }

    @Override
    public void postProcess(
            final @NotNull WorldGenLevel world,
            final @NotNull StructureManager structureManager,
            final @NotNull ChunkGenerator chunkGenerator,
            final @NotNull RandomSource random,
            final @NotNull BoundingBox box,
            final @NotNull ChunkPos chunkPos,
            final @NotNull BlockPos pivot) {
        // Features are decorated on worker threads, but the staged job queue belongs to the server
        // thread.
        final ServerLevel level = world.getLevel();
        level.getServer()
                .execute(
                        () ->
                                StagedDungeonGenerationManager.enqueueFromWorldgenMarker(
                                        level,
                                        this.startChunk,
                                        this.pieces,
                                        this.liquidSettings,
                                        this.lockPlan));
    }
}
