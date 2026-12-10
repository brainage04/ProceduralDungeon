package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Per-chunk record of what staged dungeon jobs wrote into the chunk, saved with the chunk itself (a
 * Fabric data attachment or a NeoForge attachment, both called {@code procedural_dungeon:placed}).
 * The marker for a (job, piece) pair is set in the same server-thread step as the piece's blocks in
 * this chunk, so the chunk file always holds both or neither: a resumed job skips every marked part
 * instead of pasting it again.
 *
 * <p>The lock-entry map holds lock state by block position, for the lock manager.
 */
public final class DungeonChunkLedger {
    public static final @NotNull String ATTACHMENT_NAME = "placed";

    private static final @NotNull Codec<Map<String, CompoundTag>> LOCK_ENTRIES_CODEC =
            Codec.unboundedMap(Codec.STRING, CompoundTag.CODEC);
    public static final @NotNull MapCodec<Data> MAP_CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            Codec.unboundedMap(
                                                            UUIDUtil.STRING_CODEC,
                                                            Codec.INT.listOf())
                                                    .optionalFieldOf("placed", Map.of())
                                                    .forGetter(Data::encodedPlaced),
                                            LOCK_ENTRIES_CODEC
                                                    .optionalFieldOf("lock_entries", Map.of())
                                                    .forGetter(Data::encodedLockEntries))
                                    .apply(instance, Data::decode));
    public static final @NotNull Codec<Data> CODEC = MAP_CODEC.codec();

    private static @Nullable IBackend backend;

    private DungeonChunkLedger() {}

    /** Called once by each loader with its attachment storage. */
    public static void setBackend(final @NotNull IBackend storage) {
        backend = storage;
    }

    /** Piece indices of {@code job} already written into {@code chunk}. */
    public static @NotNull IntSet placed(final @NotNull LevelChunk chunk, final @NotNull UUID job) {
        final IntSet pieces = data(chunk).placed().get(job);
        return pieces == null ? IntSets.EMPTY_SET : IntSets.unmodifiable(pieces);
    }

    public static boolean isPlaced(
            final @NotNull LevelChunk chunk, final @NotNull UUID job, final int piece) {
        final IntSet pieces = data(chunk).placed().get(job);
        return pieces != null && pieces.contains(piece);
    }

    /**
     * Records that {@code piece} of {@code job} is written into {@code chunk}; marks the chunk
     * unsaved.
     */
    public static void markPlaced(
            final @NotNull LevelChunk chunk, final @NotNull UUID job, final int piece) {
        final Data data = data(chunk);
        final IntSet existing = data.placed().get(job);
        if (existing != null && existing.contains(piece)) {
            return;
        }
        final Map<UUID, IntSet> placed = new HashMap<>(data.placed());
        final IntArraySet pieces =
                existing == null ? new IntArraySet(1) : new IntArraySet(existing);
        pieces.add(piece);
        placed.put(job, pieces);
        store(chunk, new Data(placed, data.lockEntries()));
    }

    /** Drops every marker of {@code job} from {@code chunk}. */
    public static void forget(final @NotNull LevelChunk chunk, final @NotNull UUID job) {
        final Data data = data(chunk);
        if (!data.placed().containsKey(job)) {
            return;
        }
        final Map<UUID, IntSet> placed = new HashMap<>(data.placed());
        placed.remove(job);
        store(chunk, new Data(placed, data.lockEntries()));
    }

    /** Drops one piece's marker; test hook for chunks whose save lost the piece. */
    public static void unmark(
            final @NotNull LevelChunk chunk, final @NotNull UUID job, final int piece) {
        final Data data = data(chunk);
        final IntSet existing = data.placed().get(job);
        if (existing == null || !existing.contains(piece)) {
            return;
        }
        final Map<UUID, IntSet> placed = new HashMap<>(data.placed());
        final IntArraySet pieces = new IntArraySet(existing);
        pieces.remove(piece);
        if (pieces.isEmpty()) {
            placed.remove(job);
        } else {
            placed.put(job, pieces);
        }
        store(chunk, new Data(placed, data.lockEntries()));
    }

    public static @NotNull Optional<CompoundTag> lockEntry(
            final @NotNull LevelChunk chunk, final long pos) {
        final CompoundTag entry = data(chunk).lockEntries().get(pos);
        return entry == null ? Optional.empty() : Optional.of(entry.copy());
    }

    public static @NotNull Map<Long, CompoundTag> lockEntries(final @NotNull LevelChunk chunk) {
        return data(chunk).lockEntries();
    }

    public static void putLockEntry(
            final @NotNull LevelChunk chunk, final long pos, final @NotNull CompoundTag entry) {
        final Data data = data(chunk);
        final Map<Long, CompoundTag> entries = new HashMap<>(data.lockEntries());
        entries.put(pos, entry.copy());
        store(chunk, new Data(data.placed(), entries));
    }

    public static void removeLockEntry(final @NotNull LevelChunk chunk, final long pos) {
        final Data data = data(chunk);
        if (!data.lockEntries().containsKey(pos)) {
            return;
        }
        final Map<Long, CompoundTag> entries = new HashMap<>(data.lockEntries());
        entries.remove(pos);
        store(chunk, new Data(data.placed(), entries));
    }

    private static @NotNull Data data(final @NotNull LevelChunk chunk) {
        final Data data = backend().get(chunk);
        return data == null ? Data.EMPTY : data;
    }

    private static void store(final @NotNull LevelChunk chunk, final @NotNull Data data) {
        backend().set(chunk, data.isEmpty() ? null : data);
    }

    private static @NotNull IBackend backend() {
        return Objects.requireNonNull(
                backend, "The loader did not register the procedural_dungeon:placed attachment");
    }

    /**
     * Loader storage of the attachment. Implementations mark the chunk unsaved on {@link #set};
     * {@code null} removes it.
     */
    public interface IBackend {
        @Nullable
        Data get(@NotNull LevelChunk chunk);

        void set(@NotNull LevelChunk chunk, @Nullable Data data);
    }

    /** Immutable attachment value; every change stores a new instance. */
    public record Data(
            @NotNull Map<UUID, IntSet> placed, @NotNull Map<Long, CompoundTag> lockEntries) {
        public static final @NotNull Data EMPTY = new Data(Map.of(), Map.of());

        public Data {
            placed = Map.copyOf(placed);
            lockEntries = Map.copyOf(lockEntries);
        }

        public boolean isEmpty() {
            return this.placed.isEmpty() && this.lockEntries.isEmpty();
        }

        private static @NotNull Data decode(
                final @NotNull Map<UUID, List<Integer>> placed,
                final @NotNull Map<String, CompoundTag> lockEntries) {
            final Map<UUID, IntSet> pieces = new HashMap<>(placed.size());
            placed.forEach((job, indices) -> pieces.put(job, new IntArraySet(indices)));
            final Map<Long, CompoundTag> entries = new HashMap<>(lockEntries.size());
            lockEntries.forEach((pos, entry) -> entries.put(Long.parseLong(pos), entry));
            return new Data(pieces, entries);
        }

        private @NotNull Map<UUID, List<Integer>> encodedPlaced() {
            final Map<UUID, List<Integer>> encoded = new HashMap<>(this.placed.size());
            this.placed.forEach(
                    (job, pieces) ->
                            encoded.put(job, pieces.intStream().sorted().boxed().toList()));
            return encoded;
        }

        private @NotNull Map<String, CompoundTag> encodedLockEntries() {
            final Map<String, CompoundTag> encoded = new HashMap<>(this.lockEntries.size());
            this.lockEntries.forEach((pos, entry) -> encoded.put(Long.toString(pos), entry));
            return encoded;
        }
    }
}
