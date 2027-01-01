package com.github.brainage04.procedural_dungeon.datagen.structure;

import com.google.common.hash.Hashing;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.data.CachedOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class StructureBuilder {
    static final int MAX_STRUCTURE_BLOCK_AXIS = StructureBlockEntity.MAX_SIZE_PER_AXIS;
    private static final int COLUMN_PACK_SHIFT = 32;
    private static final long COLUMN_LOW_MASK = 0xffffffffL;

    private final int xSize;
    private final int ySize;
    private final int zSize;
    private final @NotNull List<PaletteState> palette = new ArrayList<>();
    private final @NotNull Map<PaletteState, Integer> paletteIndexes = new LinkedHashMap<>();
    private final @NotNull Map<String, CompoundTag> blocks = new LinkedHashMap<>();

    StructureBuilder(final int xSize, final int ySize, final int zSize) {
        if (xSize > MAX_STRUCTURE_BLOCK_AXIS
                || ySize > MAX_STRUCTURE_BLOCK_AXIS
                || zSize > MAX_STRUCTURE_BLOCK_AXIS) {
            throw new IllegalStateException(
                    "Generated structure exceeds the Structure Block limit: %dx%dx%d"
                            .formatted(xSize, ySize, zSize));
        }
        this.xSize = xSize;
        this.ySize = ySize;
        this.zSize = zSize;
    }

    void block(final int x, final int y, final int z, final @NotNull String name) {
        this.block(x, y, z, name, Map.of());
    }

    void block(
            final int x,
            final int y,
            final int z,
            final @NotNull String name,
            final @NotNull Map<String, String> properties) {
        this.blockEntity(x, y, z, name, properties, null);
    }

    void blockEntity(
            final int x,
            final int y,
            final int z,
            final @NotNull String name,
            final @NotNull Map<String, String> properties,
            final @Nullable CompoundTag nbt) {
        if (x < 0 || x >= this.xSize || y < 0 || y >= this.ySize || z < 0 || z >= this.zSize) {
            return;
        }

        this.putBlock(x, y, z, this.paletteIndex(new PaletteState(name, properties)), nbt);
    }

    void fill(
            final int minX,
            final int minY,
            final int minZ,
            final int maxX,
            final int maxY,
            final int maxZ,
            final @NotNull String name) {
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    this.block(x, y, z, name);
                }
            }
        }
    }

    void supportSurfaceColumns(
            final int centerX,
            final int centerZ,
            final int surfaceY,
            final int shaftRadius,
            final int depth,
            final @NotNull String name) {
        final HashSet<Long> columns = new HashSet<>();
        for (final CompoundTag block : this.blocks.values()) {
            final ListTag pos = block.getListOrEmpty("pos");
            final int x = pos.getIntOr(0, 0);
            final int y = pos.getIntOr(1, 0);
            final int z = pos.getIntOr(2, 0);
            if (y != surfaceY + 1
                    || (Math.abs(x - centerX) <= shaftRadius
                            && Math.abs(z - centerZ) <= shaftRadius)) {
                continue;
            }
            final int state = block.getIntOr("state", -1);
            if (state < 0 || state >= this.palette.size()) {
                continue;
            }
            final String blockName = this.palette.get(state).name();
            if (blockName.equals("minecraft:air") || blockName.equals("minecraft:jigsaw")) {
                continue;
            }
            columns.add(((long) x << COLUMN_PACK_SHIFT) | (z & COLUMN_LOW_MASK));
        }
        for (final long column : columns) {
            final int x = (int) (column >> 32);
            final int z = (int) column;
            for (int y = surfaceY; y > surfaceY - depth; y--) {
                if (!this.blocks.containsKey("%d,%d,%d".formatted(x, y, z))) {
                    this.block(x, y, z, name);
                }
            }
        }
    }

    void jigsaw(
            final int x,
            final int y,
            final int z,
            final @NotNull String orientation,
            final @NotNull String name,
            final @NotNull String pool,
            final @NotNull String target,
            final @NotNull String finalState,
            final @NotNull String joint) {
        final CompoundTag nbt = new CompoundTag();
        nbt.put("components", new CompoundTag());
        nbt.putString("joint", joint);
        nbt.putString("name", name);
        nbt.putString("pool", pool);
        nbt.putString("final_state", finalState);
        nbt.putInt("placement_priority", 0);
        nbt.putInt("selection_priority", 0);
        nbt.putString("id", "minecraft:jigsaw");
        nbt.putString("target", target);
        this.blockEntity(x, y, z, "minecraft:jigsaw", properties("orientation", orientation), nbt);
    }

    void dataMarker(final int x, final int y, final int z, final @NotNull String metadata) {
        final CompoundTag nbt = new CompoundTag();
        nbt.put("components", new CompoundTag());
        nbt.putString("id", "minecraft:structure_block");
        nbt.putString("mode", "DATA");
        nbt.putString("metadata", metadata);
        this.blockEntity(x, y, z, "minecraft:structure_block", properties("mode", "data"), nbt);
    }

    @NotNull
    CompoundTag build() {
        final CompoundTag structure = new CompoundTag();
        structure.putInt(
                "DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        structure.put("size", intList(this.xSize, this.ySize, this.zSize));
        structure.put("entities", new ListTag());

        final ListTag paletteTag = new ListTag();
        for (final PaletteState state : this.palette) {
            paletteTag.add(state.toTag());
        }
        structure.put("palette", paletteTag);
        final ListTag blockList = new ListTag();
        this.blocks.values().forEach(blockList::add);
        structure.put("blocks", blockList);
        return structure;
    }

    static @NotNull Map<String, String> properties(final @NotNull String... values) {
        if (values.length % 2 != 0) {
            throw new IllegalArgumentException("Properties must be provided as key/value pairs.");
        }

        final Map<String, String> properties = new LinkedHashMap<>();
        for (int i = 0; i < values.length; i += 2) {
            properties.put(values[i], values[i + 1]);
        }
        return properties;
    }

    static @NotNull CompletableFuture<?> save(
            final @NotNull CachedOutput writer,
            final @NotNull CompoundTag nbt,
            final @NotNull Path path) {
        return CompletableFuture.runAsync(
                () -> {
                    try {
                        final ByteArrayOutputStream output = new ByteArrayOutputStream();
                        NbtIo.writeCompressed(nbt, output);
                        final byte[] bytes = output.toByteArray();
                        writer.writeIfNeeded(path, bytes, Hashing.sha256().hashBytes(bytes));
                    } catch (IOException e) {
                        throw new IllegalStateException(
                                "Failed to write generated structure: " + path, e);
                    }
                });
    }

    private int paletteIndex(final @NotNull PaletteState state) {
        final Integer existing = this.paletteIndexes.get(state);
        if (existing != null) {
            return existing;
        }

        final int index = this.palette.size();
        this.palette.add(state);
        this.paletteIndexes.put(state, index);
        return index;
    }

    private void putBlock(
            final int x,
            final int y,
            final int z,
            final int state,
            final @Nullable CompoundTag nbt) {
        final CompoundTag block = new CompoundTag();
        block.put("pos", intList(x, y, z));
        block.putInt("state", state);
        if (nbt != null) {
            block.put("nbt", nbt);
        }
        this.blocks.put("%d,%d,%d".formatted(x, y, z), block);
    }

    private static @NotNull ListTag intList(final int... values) {
        final ListTag list = new ListTag();
        for (final int value : values) {
            list.add(IntTag.valueOf(value));
        }
        return list;
    }

    private record PaletteState(@NotNull String name, @NotNull Map<String, String> properties) {
        private @NotNull CompoundTag toTag() {
            final CompoundTag tag = new CompoundTag();
            tag.putString("id", this.name);
            if (!this.properties.isEmpty()) {
                final CompoundTag propertiesTag = new CompoundTag();
                this.properties.forEach(propertiesTag::putString);
                tag.put("properties", propertiesTag);
            }
            return tag;
        }
    }
}
