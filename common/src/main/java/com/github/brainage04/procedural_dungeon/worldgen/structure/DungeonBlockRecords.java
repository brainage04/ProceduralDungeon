package com.github.brainage04.procedural_dungeon.worldgen.structure;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.NotNull;

public final class DungeonBlockRecords {
    public static final byte NONE = 0;

    public static final byte BREAKABLE = 1;

    public static final byte STRUCTURE = 2;

    public static final @NotNull DungeonBlockRecords EMPTY = new DungeonBlockRecords();

    private final @NotNull Long2ByteOpenHashMap kinds = new Long2ByteOpenHashMap();

    private final @NotNull LongSet noBuild = new LongOpenHashSet();

    public void record(final @NotNull BlockPos pos, final byte kind) {
        if (kind == NONE) {
            this.kinds.remove(pos.asLong());
            return;
        }
        this.kinds.put(pos.asLong(), kind);
    }

    public void forbidBuilding(final @NotNull BlockPos pos) {
        this.noBuild.add(pos.asLong());
    }

    public byte kind(final @NotNull BlockPos pos) {
        return this.kinds.getOrDefault(pos.asLong(), NONE);
    }

    public boolean isBreakable(final @NotNull BlockPos pos) {
        return this.kind(pos) == BREAKABLE;
    }

    public boolean blocksBuilding(final @NotNull BlockPos pos) {
        final long key = pos.asLong();
        return this.noBuild.contains(key) || this.kinds.getOrDefault(key, NONE) == STRUCTURE;
    }

    public void forget(final @NotNull BlockPos pos) {
        this.kinds.remove(pos.asLong());
    }

    public void protect(final @NotNull BlockPos pos) {
        if (this.kind(pos) == BREAKABLE) {
            this.kinds.put(pos.asLong(), STRUCTURE);
        }
    }

    public int size() {
        return this.kinds.size();
    }
}
