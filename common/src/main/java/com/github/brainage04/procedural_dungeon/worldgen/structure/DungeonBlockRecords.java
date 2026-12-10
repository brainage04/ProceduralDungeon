package com.github.brainage04.procedural_dungeon.worldgen.structure;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.NotNull;

/**
 * What a build's placement made of each position it wrote: an obstacle a player may clear, a block
 * that belongs to the dungeon, or an air cell players must not build in. Collected while the pieces
 * are placed, so it is exact about positions: a deepslate wall and a loose deepslate block lying in
 * the same corridor look identical by type, and only the placement knows which is which.
 *
 * <p>In memory only. A persistent build that is read back after a restart keeps no records, and
 * {@link #EMPTY} answers for it: nothing breakable, everything structural.
 */
public final class DungeonBlockRecords {
    /** Nothing was placed and no rule covers the position: plain air. */
    public static final byte NONE = 0;

    /** An obstacle, decoration or free-standing functional block; a player may break it. */
    public static final byte BREAKABLE = 1;

    /** The dungeon's own block: wall, floor, ceiling, door, mechanism, locked container. */
    public static final byte STRUCTURE = 2;

    /** Records of a build that was read back from disk: nothing is known. */
    public static final @NotNull DungeonBlockRecords EMPTY = new DungeonBlockRecords();

    private final @NotNull Long2ByteOpenHashMap kinds = new Long2ByteOpenHashMap();

    /**
     * Air cells inside puzzle rooms and doorways: breaking does not apply, but players must not
     * place blocks there either.
     */
    private final @NotNull LongSet noBuild = new LongOpenHashSet();

    public void record(final @NotNull BlockPos pos, final byte kind) {
        if (kind == NONE) {
            this.kinds.remove(pos.asLong());
            return;
        }
        this.kinds.put(pos.asLong(), kind);
    }

    /** Marks a position players may not place a block in, whatever it holds. */
    public void forbidBuilding(final @NotNull BlockPos pos) {
        this.noBuild.add(pos.asLong());
    }

    public byte kind(final @NotNull BlockPos pos) {
        return this.kinds.getOrDefault(pos.asLong(), NONE);
    }

    public boolean isBreakable(final @NotNull BlockPos pos) {
        return this.kind(pos) == BREAKABLE;
    }

    /** Structure, a locked container, or a cell of a puzzle room or doorway. */
    public boolean blocksBuilding(final @NotNull BlockPos pos) {
        final long key = pos.asLong();
        return this.noBuild.contains(key) || this.kinds.getOrDefault(key, NONE) == STRUCTURE;
    }

    /**
     * Forgets a position's record, once its block is gone: a new block there is not an obstacle.
     */
    public void forget(final @NotNull BlockPos pos) {
        this.kinds.remove(pos.asLong());
    }

    /** Turns a breakable position back into structure, once the lock plan protects it. */
    public void protect(final @NotNull BlockPos pos) {
        if (this.kind(pos) == BREAKABLE) {
            this.kinds.put(pos.asLong(), STRUCTURE);
        }
    }

    public int size() {
        return this.kinds.size();
    }
}
