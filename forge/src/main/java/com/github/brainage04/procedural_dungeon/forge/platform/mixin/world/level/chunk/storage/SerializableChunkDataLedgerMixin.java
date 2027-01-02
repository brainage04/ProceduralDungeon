package com.github.brainage04.procedural_dungeon.forge.platform.mixin.world.level.chunk.storage;

import com.github.brainage04.procedural_dungeon.forge.ForgeChunkLedgerStorage;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkLedger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SerializableChunkData.class)
public final class SerializableChunkDataLedgerMixin {
    @Shadow @Final private CompoundTag structureData;

    @Inject(method = "copyOf", at = @At("RETURN"))
    private static void copyOf$writeLedger(
            final @NotNull ServerLevel level,
            final @NotNull ChunkAccess chunk,
            final @NotNull CallbackInfoReturnable<SerializableChunkData> cir) {
        if (!(chunk instanceof LevelChunk levelChunk)) {
            return;
        }
        final DungeonChunkLedger.Data data =
                ((ForgeChunkLedgerStorage.IHolder) levelChunk).procedural_dungeon$getLedger();
        if (data != null && !data.isEmpty()) {
            DungeonChunkLedger.CODEC
                    .encodeStart(NbtOps.INSTANCE, data)
                    .result()
                    .ifPresent(
                            tag ->
                                    cir.getReturnValue()
                                            .structureData()
                                            .put(ForgeChunkLedgerStorage.NBT_KEY, tag));
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void read$readLedger(
            final @NotNull ServerLevel level,
            final @NotNull PoiManager poiManager,
            final @NotNull RegionStorageInfo regionStorageInfo,
            final @NotNull ChunkPos chunkPos,
            final @NotNull CallbackInfoReturnable<ProtoChunk> cir) {
        final Tag tag = this.structureData.get(ForgeChunkLedgerStorage.NBT_KEY);
        if (tag != null && cir.getReturnValue() instanceof ImposterProtoChunk imposter) {
            DungeonChunkLedger.CODEC
                    .parse(NbtOps.INSTANCE, tag)
                    .result()
                    .ifPresent(
                            data ->
                                    ((ForgeChunkLedgerStorage.IHolder) imposter.getWrapped())
                                            .procedural_dungeon$setLedgerLoaded(data));
        }
    }
}
