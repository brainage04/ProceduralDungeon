package com.github.brainage04.procedural_dungeon.forge.platform.mixin.world.level.chunk;

import com.github.brainage04.procedural_dungeon.forge.ForgeChunkLedgerStorage;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkLedger;
import java.util.Objects;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LevelChunk.class)
public abstract class LevelChunkLedgerMixin implements ForgeChunkLedgerStorage.IHolder {
    @Unique private DungeonChunkLedger.@Nullable Data procedural_dungeon$ledger;

    @Override
    public DungeonChunkLedger.@Nullable Data procedural_dungeon$getLedger() {
        return this.procedural_dungeon$ledger;
    }

    @Override
    public void procedural_dungeon$setLedger(final DungeonChunkLedger.@Nullable Data data) {
        if (Objects.equals(this.procedural_dungeon$ledger, data)) {
            return;
        }
        this.procedural_dungeon$ledger = data;
        ((LevelChunk) (Object) this).markUnsaved();
    }

    @Override
    public void procedural_dungeon$setLedgerLoaded(final DungeonChunkLedger.@Nullable Data data) {
        this.procedural_dungeon$ledger = data;
    }
}
