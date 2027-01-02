package com.github.brainage04.procedural_dungeon.forge;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkLedger;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ForgeChunkLedgerStorage implements DungeonChunkLedger.IBackend {
    public static final @NotNull String NBT_KEY = "procedural_dungeon:placed";

    public interface IHolder {
        DungeonChunkLedger.@Nullable Data procedural_dungeon$getLedger();

        void procedural_dungeon$setLedger(DungeonChunkLedger.@Nullable Data data);

        void procedural_dungeon$setLedgerLoaded(DungeonChunkLedger.@Nullable Data data);
    }

    @Override
    public DungeonChunkLedger.@Nullable Data get(final @NotNull LevelChunk chunk) {
        return ((IHolder) chunk).procedural_dungeon$getLedger();
    }

    @Override
    public void set(final @NotNull LevelChunk chunk, final DungeonChunkLedger.@Nullable Data data) {
        ((IHolder) chunk).procedural_dungeon$setLedger(data);
    }
}
