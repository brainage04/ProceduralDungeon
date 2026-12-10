package com.github.brainage04.procedural_dungeon.lock;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

/**
 * Lock layout of one compiled dungeon.
 *
 * @param lockedChests chests that need a {@link EnumDungeonKeyType#RUSTED} key
 * @param keySources chests whose loot table is replaced so they hold a key
 * @param doors doors of guarded rooms, by lower-half position; a door without a lock is opened on
 *     placement
 * @param rooms boss and miniboss rooms: protected while their door is locked or their guardian
 *     lives, and holding reward chests that open only once the guardian is gone
 */
public record DungeonLockPlan(
        @NotNull List<Long> lockedChests,
        @NotNull List<KeySource> keySources,
        @NotNull List<Door> doors,
        @NotNull List<GuardedRoom> rooms) {
    public static final @NotNull DungeonLockPlan EMPTY =
            new DungeonLockPlan(List.of(), List.of(), List.of(), List.of());
    private static final @NotNull String BOSS_KEY_VAULT_LOOT = "boss_key_vault/";

    public static final @NotNull Codec<KeySource> KEY_SOURCE_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG.fieldOf("pos").forGetter(KeySource::pos),
                                            Identifier.CODEC
                                                    .fieldOf("loot_table")
                                                    .forGetter(KeySource::lootTable))
                                    .apply(instance, KeySource::new));

    public static final @NotNull Codec<Door> DOOR_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG.fieldOf("pos").forGetter(Door::pos),
                                            EnumDungeonKeyType.CODEC
                                                    .optionalFieldOf("lock")
                                                    .forGetter(Door::lock))
                                    .apply(instance, Door::new));

    public static final @NotNull Codec<GuardedRoom> ROOM_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            BoundingBox.CODEC
                                                    .fieldOf("box")
                                                    .forGetter(GuardedRoom::box),
                                            Codec.LONG.fieldOf("door").forGetter(GuardedRoom::door),
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("reward_chests", List.of())
                                                    .forGetter(GuardedRoom::rewardChests))
                                    .apply(instance, GuardedRoom::new));

    public static final @NotNull Codec<DungeonLockPlan> CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("locked_chests", List.of())
                                                    .forGetter(DungeonLockPlan::lockedChests),
                                            KEY_SOURCE_CODEC
                                                    .listOf()
                                                    .optionalFieldOf("key_sources", List.of())
                                                    .forGetter(DungeonLockPlan::keySources),
                                            DOOR_CODEC
                                                    .listOf()
                                                    .optionalFieldOf("doors", List.of())
                                                    .forGetter(DungeonLockPlan::doors),
                                            ROOM_CODEC
                                                    .listOf()
                                                    .optionalFieldOf("rooms", List.of())
                                                    .forGetter(DungeonLockPlan::rooms))
                                    .apply(instance, DungeonLockPlan::new));

    public DungeonLockPlan {
        lockedChests = List.copyOf(lockedChests);
        keySources = List.copyOf(keySources);
        doors = List.copyOf(doors);
        rooms = List.copyOf(rooms);
    }

    public boolean isEmpty() {
        return this.lockedChests.isEmpty()
                && this.keySources.isEmpty()
                && this.doors.isEmpty()
                && this.rooms.isEmpty();
    }

    public long lockedDoorCount(final @NotNull EnumDungeonKeyType type) {
        return this.doors.stream().filter(door -> door.lock().equals(Optional.of(type))).count();
    }

    /**
     * This plan shifted by ({@code dx}, {@code dy}, {@code dz}), for a plan compiled at one origin
     * and built at another.
     */
    public @NotNull DungeonLockPlan moved(final int dx, final int dy, final int dz) {
        return new DungeonLockPlan(
                this.lockedChests.stream().map(pos -> offset(pos, dx, dy, dz)).toList(),
                this.keySources.stream()
                        .map(
                                source ->
                                        new KeySource(
                                                offset(source.pos(), dx, dy, dz),
                                                source.lootTable()))
                        .toList(),
                this.doors.stream()
                        .map(door -> new Door(offset(door.pos(), dx, dy, dz), door.lock()))
                        .toList(),
                this.rooms.stream()
                        .map(
                                room ->
                                        new GuardedRoom(
                                                room.box().moved(dx, dy, dz),
                                                offset(room.door(), dx, dy, dz),
                                                room.rewardChests().stream()
                                                        .map(pos -> offset(pos, dx, dy, dz))
                                                        .toList()))
                        .toList());
    }

    private static long offset(final long pos, final int dx, final int dy, final int dz) {
        return BlockPos.offset(pos, dx, dy, dz);
    }

    /** The boss door's lower half, if this plan locks one with the boss key. */
    public @NotNull Optional<Long> bossDoor() {
        return this.doors.stream()
                .filter(door -> door.lock().equals(Optional.of(EnumDungeonKeyType.BOSS)))
                .map(Door::pos)
                .findFirst();
    }

    public static boolean isBossKeyVault(final @NotNull KeySource source) {
        return source.lootTable().getNamespace().equals(ProceduralDungeon.MOD_ID)
                && source.lootTable().getPath().startsWith(BOSS_KEY_VAULT_LOOT);
    }

    /**
     * Visits the plan's entries that lie in the chunks {@code box} touches. Placement applies a
     * plan once per piece (or per piece and chunk), so scanning the whole plan each time would cost
     * pieces × entries.
     */
    public void forEachInChunks(
            final @NotNull BoundingBox box, final @NotNull Consumer<IEntry> visitor) {
        final Long2ObjectMap<List<IEntry>> index = CHUNK_INDEX.getUnchecked(this);
        for (int x = SectionPos.blockToSectionCoord(box.minX());
                x <= SectionPos.blockToSectionCoord(box.maxX());
                x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ());
                    z <= SectionPos.blockToSectionCoord(box.maxZ());
                    z++) {
                final List<IEntry> entries = index.get(ChunkPos.pack(x, z));
                if (entries != null) {
                    entries.forEach(visitor);
                }
            }
        }
    }

    // Records cannot hold derived state, so the index lives beside the plan. Weak keys compare by
    // identity, so a lookup
    // never hashes the plan's lists.
    private static final @NotNull LoadingCache<DungeonLockPlan, Long2ObjectMap<List<IEntry>>>
            CHUNK_INDEX =
                    CacheBuilder.newBuilder()
                            .weakKeys()
                            .build(CacheLoader.from(DungeonLockPlan::buildChunkIndex));

    private static @NotNull Long2ObjectMap<List<IEntry>> buildChunkIndex(
            final @NotNull DungeonLockPlan plan) {
        final Long2ObjectMap<List<IEntry>> index = new Long2ObjectOpenHashMap<>();
        for (final long chest : plan.lockedChests) {
            addToChunk(index, chest, new LockedChest(chest));
        }
        for (final KeySource source : plan.keySources) {
            addToChunk(index, source.pos(), source);
        }
        for (final Door door : plan.doors) {
            addToChunk(index, door.pos(), door);
        }
        for (final GuardedRoom room : plan.rooms) {
            final BoundingBox box = room.box();
            for (int x = SectionPos.blockToSectionCoord(box.minX());
                    x <= SectionPos.blockToSectionCoord(box.maxX());
                    x++) {
                for (int z = SectionPos.blockToSectionCoord(box.minZ());
                        z <= SectionPos.blockToSectionCoord(box.maxZ());
                        z++) {
                    index.computeIfAbsent(ChunkPos.pack(x, z), key -> new ArrayList<>()).add(room);
                }
            }
        }
        return index;
    }

    private static void addToChunk(
            final @NotNull Long2ObjectMap<List<IEntry>> index,
            final long packedPos,
            final @NotNull IEntry entry) {
        final BlockPos pos = BlockPos.of(packedPos);
        index.computeIfAbsent(
                        ChunkPos.pack(
                                SectionPos.blockToSectionCoord(pos.getX()),
                                SectionPos.blockToSectionCoord(pos.getZ())),
                        key -> new ArrayList<>())
                .add(entry);
    }

    /** One lock-plan entry, as visited by {@link #forEachInChunks}. */
    public sealed interface IEntry permits LockedChest, KeySource, Door, GuardedRoom {}

    public record LockedChest(long pos) implements IEntry {}

    public record KeySource(long pos, @NotNull Identifier lootTable) implements IEntry {}

    public record Door(long pos, @NotNull Optional<EnumDungeonKeyType> lock) implements IEntry {}

    /**
     * A boss or miniboss room.
     *
     * @param box the room's whole box, walls included
     * @param door the lower half of the room's door
     * @param rewardChests chests inside the room, locked until the room's guardian is gone
     */
    public record GuardedRoom(@NotNull BoundingBox box, long door, @NotNull List<Long> rewardChests)
            implements IEntry {
        public GuardedRoom {
            rewardChests = List.copyOf(rewardChests);
        }
    }
}
