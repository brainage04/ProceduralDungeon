package com.github.brainage04.procedural_dungeon.worldgen.structure;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;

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
    public static final DungeonBlockRecords EMPTY = new DungeonBlockRecords();

    private final Long2ByteOpenHashMap kinds = new Long2ByteOpenHashMap();

    /**
     * Air cells inside puzzle rooms and doorways: breaking does not apply, but players must not
     * place blocks there either.
     */
    private final LongSet noBuild = new LongOpenHashSet();

    public void record(BlockPos pos, byte kind) {
        if (kind == NONE) {
            kinds.remove(pos.asLong());
            return;
        }
        kinds.put(pos.asLong(), kind);
    }

    /** Marks a position players may not place a block in, whatever it holds. */
    public void forbidBuilding(BlockPos pos) {
        noBuild.add(pos.asLong());
    }

    public byte kind(BlockPos pos) {
        return kinds.getOrDefault(pos.asLong(), NONE);
    }

    public boolean isBreakable(BlockPos pos) {
        return kind(pos) == BREAKABLE;
    }

    /** Structure, a locked container, or a cell of a puzzle room or doorway. */
    public boolean blocksBuilding(BlockPos pos) {
        long key = pos.asLong();
        return noBuild.contains(key) || kinds.getOrDefault(key, NONE) == STRUCTURE;
    }

    /**
     * Forgets a position's record, once its block is gone: a new block there is not an obstacle.
     */
    public void forget(BlockPos pos) {
        kinds.remove(pos.asLong());
    }

    /** Turns a breakable position back into structure, once the lock plan protects it. */
    public void protect(BlockPos pos) {
        if (kind(pos) == BREAKABLE) {
            kinds.put(pos.asLong(), STRUCTURE);
        }
    }

    public int size() {
        return kinds.size();
    }
}
