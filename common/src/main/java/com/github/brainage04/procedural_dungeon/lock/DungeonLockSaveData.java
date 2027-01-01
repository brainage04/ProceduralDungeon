package com.github.brainage04.procedural_dungeon.lock;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongConsumer;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DungeonLockSaveData extends SavedData {
    public static final int FORMAT_VERSION = 2;
    private static final @NotNull String LEDGER_RUSTED = "rusted_chest";
    private static final @NotNull String LEDGER_DOOR = "door";
    private static final @NotNull String LEDGER_KEY_SOURCE = "key_source";
    private static final @NotNull String LEDGER_PUZZLE = "puzzle_chest";
    private static final @NotNull String LEDGER_ENCOUNTER = "encounter_chest";

    private static final @NotNull Codec<LockedDoor> LOCKED_DOOR_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG.fieldOf("pos").forGetter(LockedDoor::pos),
                                            EnumDungeonKeyType.CODEC
                                                    .fieldOf("key")
                                                    .forGetter(LockedDoor::key))
                                    .apply(instance, LockedDoor::new));

    private static final @NotNull Codec<Room> ROOM_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            BoundingBox.CODEC.fieldOf("box").forGetter(Room::box),
                                            Codec.LONG
                                                    .optionalFieldOf("door")
                                                    .forGetter(Room::door),
                                            Codec.LONG
                                                    .optionalFieldOf("puzzle_chest")
                                                    .forGetter(Room::puzzleChest),
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("reward_chests", List.of())
                                                    .forGetter(Room::rewardChests),
                                            Codec.BOOL
                                                    .optionalFieldOf("guardian_alive", false)
                                                    .forGetter(Room::guardianAlive),
                                            Codec.INT
                                                    .optionalFieldOf("puzzle_tier", 1)
                                                    .forGetter(Room::puzzleTier),
                                            Codec.STRING
                                                    .optionalFieldOf("puzzle_theme", "")
                                                    .forGetter(Room::puzzleTheme),
                                            Codec.LONG
                                                    .optionalFieldOf("submit")
                                                    .forGetter(Room::submit))
                                    .apply(instance, Room::new));

    private static final @NotNull Codec<WaveRecord> WAVE_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG
                                                    .fieldOf("chest")
                                                    .forGetter(WaveRecord::chest),
                                            Codec.LONG.fieldOf("time").forGetter(WaveRecord::time))
                                    .apply(instance, WaveRecord::new));

    private static final @NotNull Codec<BossKey> BOSS_KEY_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG.fieldOf("door").forGetter(BossKey::door),
                                            Codec.LONG.fieldOf("vault").forGetter(BossKey::vault),
                                            UUIDUtil.CODEC
                                                    .optionalFieldOf("key_id")
                                                    .forGetter(BossKey::keyId))
                                    .apply(instance, BossKey::new));

    public static final @NotNull Codec<DungeonLockSaveData> CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.INT
                                                    .optionalFieldOf("format_version", 0)
                                                    .forGetter(data -> FORMAT_VERSION),
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("locked_chests", List.of())
                                                    .forGetter(
                                                            data -> List.copyOf(data.lockedChests)),
                                            LOCKED_DOOR_CODEC
                                                    .listOf()
                                                    .optionalFieldOf("key_doors", List.of())
                                                    .forGetter(DungeonLockSaveData::lockedDoors),
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("key_source_chests", List.of())
                                                    .forGetter(
                                                            data ->
                                                                    List.copyOf(
                                                                            data.keySourceChests)),
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("puzzle_chests", List.of())
                                                    .forGetter(
                                                            data -> List.copyOf(data.puzzleChests)),
                                            ROOM_CODEC
                                                    .listOf()
                                                    .optionalFieldOf("rooms", List.of())
                                                    .forGetter(
                                                            data ->
                                                                    List.copyOf(
                                                                            data.rooms.values())),
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("completed_rooms", List.of())
                                                    .forGetter(
                                                            data ->
                                                                    List.copyOf(
                                                                            data.completedRooms)),
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("encounter_chests", List.of())
                                                    .forGetter(
                                                            data ->
                                                                    List.copyOf(
                                                                            data.encounterChests)),
                                            BOSS_KEY_CODEC
                                                    .listOf()
                                                    .optionalFieldOf("boss_keys", List.of())
                                                    .forGetter(
                                                            data ->
                                                                    List.copyOf(
                                                                            data.bossKeys
                                                                                    .values())),
                                            WAVE_CODEC
                                                    .listOf()
                                                    .optionalFieldOf(
                                                            "wrong_answer_waves", List.of())
                                                    .forGetter(DungeonLockSaveData::waveRecords),
                                            Codec.LONG
                                                    .listOf()
                                                    .optionalFieldOf("submitted_chests", List.of())
                                                    .forGetter(
                                                            data ->
                                                                    List.copyOf(
                                                                            data.submittedChests)))
                                    .apply(instance, DungeonLockSaveData::new));

    public static final @NotNull SavedDataType<DungeonLockSaveData> TYPE =
            new SavedDataType<>(
                    ProceduralDungeon.of("dungeon_locks"),
                    DungeonLockSaveData::new,
                    CODEC,
                    DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final @NotNull LongSet lockedChests = new LongOpenHashSet();
    private final @NotNull Long2ObjectMap<EnumDungeonKeyType> lockedDoors =
            new Long2ObjectOpenHashMap<>();
    private final @NotNull LongSet keySourceChests = new LongOpenHashSet();
    private final @NotNull LongSet puzzleChests = new LongOpenHashSet();
    private final @NotNull Long2ObjectMap<Room> rooms = new Long2ObjectOpenHashMap<>();
    private final @NotNull LongSet completedRooms = new LongOpenHashSet();
    private final @NotNull LongSet encounterChests = new LongOpenHashSet();
    private final @NotNull Long2ObjectMap<BossKey> bossKeys = new Long2ObjectOpenHashMap<>();
    private final @NotNull Long2LongMap waveCooldowns = new Long2LongOpenHashMap();
    private final @NotNull LongSet submittedChests = new LongOpenHashSet();
    private final @NotNull Long2ObjectMap<LongSet> positionsByChunk =
            new Long2ObjectOpenHashMap<>();
    private final @NotNull LongSet changedPositions = new LongOpenHashSet();
    private final @NotNull Long2ObjectMap<List<Room>> roomsByChunk = new Long2ObjectOpenHashMap<>();

    public DungeonLockSaveData() {}

    private DungeonLockSaveData(
            final int formatVersion,
            final @NotNull List<Long> lockedChests,
            final @NotNull List<LockedDoor> lockedDoors,
            final @NotNull List<Long> keySourceChests,
            final @NotNull List<Long> puzzleChests,
            final @NotNull List<Room> rooms,
            final @NotNull List<Long> completedRooms,
            final @NotNull List<Long> encounterChests,
            final @NotNull List<BossKey> bossKeys,
            final @NotNull List<WaveRecord> waveRecords,
            final @NotNull List<Long> submittedChests) {
        this.lockedChests.addAll(lockedChests);
        lockedDoors.forEach(door -> this.lockedDoors.put(door.pos(), door.key()));
        this.keySourceChests.addAll(keySourceChests);
        this.puzzleChests.addAll(puzzleChests);
        rooms.forEach(this::putRoom);
        this.completedRooms.addAll(completedRooms);
        this.encounterChests.addAll(encounterChests);
        bossKeys.forEach(record -> this.bossKeys.put(record.door(), record));
        waveRecords.forEach(record -> this.waveCooldowns.put(record.chest(), record.time()));
        this.submittedChests.addAll(submittedChests);
        for (final LongSet set :
                List.of(
                        this.lockedChests,
                        this.lockedDoors.keySet(),
                        this.keySourceChests,
                        this.puzzleChests,
                        this.encounterChests)) {
            set.forEach((long pos) -> this.index(pos));
        }
    }

    public boolean isPuzzleLocked(final long pos) {
        return this.puzzleChests.contains(pos);
    }

    public boolean hasPuzzleChests() {
        return !this.puzzleChests.isEmpty();
    }

    public void forEachPuzzleChest(final @NotNull LongConsumer consumer) {
        this.puzzleChests.forEach(consumer);
    }

    public void addPuzzleChest(final long pos) {
        if (this.puzzleChests.add(pos)) {
            this.touched(pos);
        }
    }

    public boolean isEncounterLocked(final long pos) {
        return this.encounterChests.contains(pos);
    }

    public void addEncounterChest(final long pos) {
        if (this.encounterChests.add(pos)) {
            this.touched(pos);
        }
    }

    public @NotNull Optional<EnumDungeonKeyType> requiredKey(final long pos) {
        if (this.lockedChests.contains(pos)) {
            return Optional.of(EnumDungeonKeyType.RUSTED);
        }
        return Optional.ofNullable(this.lockedDoors.get(pos));
    }

    public boolean isLockedDoor(final long pos) {
        return this.lockedDoors.containsKey(pos);
    }

    public boolean isLockedBlock(final long pos) {
        return this.lockedChests.contains(pos)
                || this.lockedDoors.containsKey(pos)
                || this.puzzleChests.contains(pos)
                || this.encounterChests.contains(pos);
    }

    public boolean isExplosionProtected(final long pos) {
        return this.isLockedBlock(pos) || this.keySourceChests.contains(pos);
    }

    public boolean isKeySource(final long pos) {
        return this.keySourceChests.contains(pos);
    }

    public @NotNull List<Long> getLockedChests() {
        return List.copyOf(this.lockedChests);
    }

    public @NotNull List<Long> getLockedDoors(final @NotNull EnumDungeonKeyType key) {
        return this.lockedDoors.long2ObjectEntrySet().stream()
                .filter(entry -> entry.getValue() == key)
                .map(Long2ObjectMap.Entry::getLongKey)
                .toList();
    }

    public @NotNull List<Long> getKeySourceChests() {
        return List.copyOf(this.keySourceChests);
    }

    public void addLockedChest(final long pos) {
        if (this.lockedChests.add(pos)) {
            this.touched(pos);
        }
    }

    public void addLockedDoor(final long pos, final @NotNull EnumDungeonKeyType key) {
        if (this.lockedDoors.put(pos, key) != key) {
            this.touched(pos);
        }
    }

    public void addKeySourceChest(final long pos) {
        if (this.keySourceChests.add(pos)) {
            this.touched(pos);
        }
    }

    public void removeKeySource(final long pos) {
        if (this.keySourceChests.remove(pos)) {
            this.touched(pos);
        }
    }

    public void unlock(final long pos) {
        if (this.submittedChests.remove(pos)) {
            this.setDirty();
        }
        final boolean changed =
                this.lockedChests.remove(pos)
                        | this.lockedDoors.remove(pos) != null
                        | this.puzzleChests.remove(pos)
                        | this.encounterChests.remove(pos)
                        | this.keySourceChests.remove(pos)
                        | this.bossKeys.remove(pos) != null;
        if (changed) {
            this.touched(pos);
            this.pruneRooms();
        }
    }

    public @Nullable CompoundTag ledgerEntry(final long pos) {
        if (!this.hasPosition(pos)) {
            return null;
        }
        final CompoundTag entry = new CompoundTag();
        if (this.lockedChests.contains(pos)) {
            entry.putBoolean(LEDGER_RUSTED, true);
        }
        final EnumDungeonKeyType door = this.lockedDoors.get(pos);
        if (door != null) {
            entry.store(LEDGER_DOOR, EnumDungeonKeyType.CODEC, door);
        }
        if (this.keySourceChests.contains(pos)) {
            entry.putBoolean(LEDGER_KEY_SOURCE, true);
        }
        if (this.puzzleChests.contains(pos)) {
            entry.putBoolean(LEDGER_PUZZLE, true);
        }
        if (this.encounterChests.contains(pos)) {
            entry.putBoolean(LEDGER_ENCOUNTER, true);
        }
        return entry;
    }

    public void replaceChunk(final long chunk, final @NotNull Map<Long, CompoundTag> entries) {
        final LongSet stale = this.positionsByChunk.get(chunk);
        final LongOpenHashSet affected =
                stale == null ? new LongOpenHashSet() : new LongOpenHashSet(stale);
        entries.keySet().forEach(pos -> affected.add(pos.longValue()));
        boolean changed = false;
        for (final long pos : affected) {
            final CompoundTag entry = entries.get(pos);
            final boolean rusted = entry != null && entry.getBooleanOr(LEDGER_RUSTED, false);
            final Optional<EnumDungeonKeyType> door =
                    entry == null
                            ? Optional.empty()
                            : entry.read(LEDGER_DOOR, EnumDungeonKeyType.CODEC);
            final boolean keySource = entry != null && entry.getBooleanOr(LEDGER_KEY_SOURCE, false);
            final boolean puzzle = entry != null && entry.getBooleanOr(LEDGER_PUZZLE, false);
            final boolean encounter = entry != null && entry.getBooleanOr(LEDGER_ENCOUNTER, false);
            changed |=
                    set(this.lockedChests, pos, rusted)
                            | set(this.keySourceChests, pos, keySource)
                            | set(this.puzzleChests, pos, puzzle)
                            | set(this.encounterChests, pos, encounter);
            final EnumDungeonKeyType previous =
                    door.isPresent()
                            ? this.lockedDoors.put(pos, door.get())
                            : this.lockedDoors.remove(pos);
            changed |= previous != door.orElse(null);
            this.index(pos);
        }
        if (changed) {
            this.setDirty();
            this.pruneRooms();
        }
    }

    public boolean hasPositionsIn(final long chunk) {
        final LongSet positions = this.positionsByChunk.get(chunk);
        return positions != null && !positions.isEmpty();
    }

    public @NotNull LongSet positionsIn(final long chunk) {
        final LongSet positions = this.positionsByChunk.get(chunk);
        return positions == null ? new LongOpenHashSet() : new LongOpenHashSet(positions);
    }

    public @NotNull LongSet drainChangedPositions() {
        final LongSet drained = new LongOpenHashSet(this.changedPositions);
        this.changedPositions.clear();
        return drained;
    }

    private static boolean set(final @NotNull LongSet set, final long pos, final boolean present) {
        return present ? set.add(pos) : set.remove(pos);
    }

    private boolean hasPosition(final long pos) {
        return this.lockedChests.contains(pos)
                || this.lockedDoors.containsKey(pos)
                || this.keySourceChests.contains(pos)
                || this.puzzleChests.contains(pos)
                || this.encounterChests.contains(pos);
    }

    private void touched(final long pos) {
        this.changedPositions.add(pos);
        this.index(pos);
        this.setDirty();
    }

    private void index(final long pos) {
        final BlockPos block = BlockPos.of(pos);
        final long chunk =
                ChunkPos.pack(
                        SectionPos.blockToSectionCoord(block.getX()),
                        SectionPos.blockToSectionCoord(block.getZ()));
        if (this.hasPosition(pos)) {
            this.positionsByChunk.computeIfAbsent(chunk, ignored -> new LongOpenHashSet()).add(pos);
        } else {
            final LongSet positions = this.positionsByChunk.get(chunk);
            if (positions != null && positions.remove(pos) && positions.isEmpty()) {
                this.positionsByChunk.remove(chunk);
            }
        }
    }

    public void addGuardedRoom(
            final @NotNull BoundingBox box,
            final long door,
            final @NotNull List<Long> rewardChests) {
        final long key = roomKey(box);
        if (this.rooms.containsKey(key) || this.completedRooms.contains(key)) {
            return;
        }
        this.putRoom(
                new Room(
                        box,
                        Optional.of(door),
                        Optional.empty(),
                        rewardChests,
                        true,
                        1,
                        "",
                        Optional.empty()));
        this.setDirty();
    }

    public void addPuzzleRoom(
            final @NotNull BoundingBox box,
            final long chest,
            final int tier,
            final @NotNull String theme,
            final @NotNull Optional<Long> submit) {
        final long key = roomKey(box);
        if (this.rooms.containsKey(key)) {
            return;
        }
        this.putRoom(
                new Room(
                        box,
                        Optional.empty(),
                        Optional.of(chest),
                        List.of(),
                        false,
                        tier,
                        theme,
                        submit));
        this.setDirty();
    }

    public @NotNull List<PuzzleRoom> puzzleRooms() {
        final List<PuzzleRoom> found = new ArrayList<>();
        for (final Room room : this.rooms.values()) {
            room.puzzleChest()
                    .ifPresent(
                            chest ->
                                    found.add(
                                            new PuzzleRoom(
                                                    room.box(),
                                                    chest,
                                                    room.puzzleTier(),
                                                    room.puzzleTheme(),
                                                    room.submit())));
        }
        return found;
    }

    public @NotNull Optional<Long> submitFor(final long chest) {
        for (final Room room : this.rooms.values()) {
            if (room.puzzleChest().filter(candidate -> candidate == chest).isPresent()
                    && room.submit().isPresent()) {
                return room.submit();
            }
        }
        return Optional.empty();
    }

    public boolean awaitsSubmission(final long chest) {
        return !this.submittedChests.contains(chest) && this.submitFor(chest).isPresent();
    }

    public void markSubmitted(final long chest) {
        if (this.submittedChests.add(chest)) {
            this.setDirty();
        }
    }

    public boolean isSubmitted(final long chest) {
        return this.submittedChests.contains(chest);
    }

    public long waveTime(final long chest) {
        return this.waveCooldowns.get(chest);
    }

    public void recordWave(final long chest, final long time) {
        this.waveCooldowns.put(chest, time);
        this.setDirty();
    }

    public void clearWave(final long chest) {
        if (this.waveCooldowns.remove(chest) != 0L) {
            this.setDirty();
        }
    }

    private @NotNull List<WaveRecord> waveRecords() {
        final List<WaveRecord> records = new ArrayList<>();
        this.waveCooldowns.forEach(
                (long chest, long time) -> records.add(new WaveRecord(chest, time)));
        return records;
    }

    public boolean isRoomCompleted(final @NotNull BoundingBox box) {
        return this.completedRooms.contains(roomKey(box));
    }

    public @NotNull Optional<BoundingBox> puzzleRoomBox(final long chest) {
        for (final Room room : this.rooms.values()) {
            if (room.puzzleChest().filter(candidate -> candidate == chest).isPresent()) {
                return Optional.of(room.box());
            }
        }
        return Optional.empty();
    }

    public @NotNull List<Long> endEncounter(final @NotNull BlockPos home) {
        for (final Room room : this.roomsAt(home)) {
            if (room.guardianAlive() && room.box().isInside(home)) {
                final long key = roomKey(room.box());
                this.putRoom(
                        new Room(
                                room.box(),
                                room.door(),
                                room.puzzleChest(),
                                room.rewardChests(),
                                false,
                                room.puzzleTier(),
                                room.puzzleTheme(),
                                room.submit()));
                this.completedRooms.add(key);
                room.rewardChests()
                        .forEach(
                                chest -> {
                                    if (this.encounterChests.remove(chest.longValue())) {
                                        this.touched(chest);
                                    }
                                });
                this.setDirty();
                this.pruneRooms();
                return room.rewardChests();
            }
        }
        return List.of();
    }

    public @NotNull Optional<BoundingBox> roomBoxAt(final @NotNull BlockPos pos) {
        for (final Room room : this.roomsAt(pos)) {
            if (room.guardianAlive() && room.box().isInside(pos)) {
                return Optional.of(room.box());
            }
        }
        return Optional.empty();
    }

    public boolean isProtectedFrom(final @NotNull BlockPos pos, final @Nullable BlockPos from) {
        for (final Room room : this.roomsAt(pos)) {
            if (room.box().isInside(pos)
                    && (from == null || !room.box().isInside(from))
                    && this.isProtected(room)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasRooms() {
        return !this.rooms.isEmpty();
    }

    private @NotNull List<Room> roomsAt(final @NotNull BlockPos pos) {
        final List<Room> found =
                this.roomsByChunk.get(
                        ChunkPos.pack(
                                SectionPos.blockToSectionCoord(pos.getX()),
                                SectionPos.blockToSectionCoord(pos.getZ())));
        return found == null ? List.of() : found;
    }

    private boolean isProtected(final @NotNull Room room) {
        return room.guardianAlive()
                || room.door()
                        .filter(door -> this.lockedDoors.containsKey(door.longValue()))
                        .isPresent()
                || room.puzzleChest()
                        .filter(chest -> this.puzzleChests.contains(chest.longValue()))
                        .isPresent();
    }

    private void pruneRooms() {
        final List<Room> released = new ArrayList<>();
        for (final Room room : this.rooms.values()) {
            if (!this.isProtected(room)) {
                released.add(room);
            }
        }
        released.forEach(this::removeRoom);
    }

    private void putRoom(final @NotNull Room room) {
        final long key = roomKey(room.box());
        final Room previous = this.rooms.put(key, room);
        if (previous != null) {
            forEachChunk(previous.box(), chunk -> this.roomsByChunk.get(chunk).remove(previous));
        }
        forEachChunk(
                room.box(),
                chunk ->
                        this.roomsByChunk
                                .computeIfAbsent(chunk, ignored -> new ArrayList<>())
                                .add(room));
    }

    private void removeRoom(final @NotNull Room room) {
        this.rooms.remove(roomKey(room.box()));
        room.puzzleChest()
                .ifPresent(
                        chest -> {
                            this.waveCooldowns.remove(chest.longValue());
                            this.submittedChests.remove(chest.longValue());
                        });
        forEachChunk(
                room.box(),
                chunk -> {
                    final List<Room> list = this.roomsByChunk.get(chunk);
                    list.remove(room);
                    if (list.isEmpty()) {
                        this.roomsByChunk.remove(chunk);
                    }
                });
        this.setDirty();
    }

    private static void forEachChunk(
            final @NotNull BoundingBox box, final @NotNull LongConsumer action) {
        for (int x = SectionPos.blockToSectionCoord(box.minX());
                x <= SectionPos.blockToSectionCoord(box.maxX());
                x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ());
                    z <= SectionPos.blockToSectionCoord(box.maxZ());
                    z++) {
                action.accept(ChunkPos.pack(x, z));
            }
        }
    }

    private static long roomKey(final @NotNull BoundingBox box) {
        return BlockPos.asLong(box.minX(), box.minY(), box.minZ());
    }

    public @NotNull Optional<BossKey> bossKey(final long door) {
        return Optional.ofNullable(this.bossKeys.get(door));
    }

    public @NotNull List<BossKey> bossKeys() {
        return List.copyOf(this.bossKeys.values());
    }

    public @NotNull Optional<BossKey> bossKeyById(final @NotNull UUID id) {
        return this.bossKeys.values().stream()
                .filter(record -> record.keyId().equals(Optional.of(id)))
                .findFirst();
    }

    public void reserveBossKey(final long door, final long vault) {
        if (!this.bossKeys.containsKey(door)) {
            this.bossKeys.put(door, new BossKey(door, vault, Optional.empty()));
            this.setDirty();
        }
    }

    public @NotNull UUID issueBossKey(final long door, final long vault) {
        final UUID id = UUID.randomUUID();
        this.bossKeys.put(door, new BossKey(door, vault, Optional.of(id)));
        this.setDirty();
        return id;
    }

    public void forget(final @NotNull BoundingBox box) {
        final LongPredicate inside = pos -> box.isInside(BlockPos.of(pos));
        final LongOpenHashSet removed = new LongOpenHashSet();
        for (final LongSet positions : this.positionsByChunk.values()) {
            positions.forEach(
                    (long pos) -> {
                        if (inside.test(pos)) {
                            removed.add(pos);
                        }
                    });
        }
        final boolean changed =
                this.lockedChests.removeIf(inside)
                        | this.lockedDoors.keySet().removeIf(inside)
                        | this.keySourceChests.removeIf(inside)
                        | this.puzzleChests.removeIf(inside)
                        | this.encounterChests.removeIf(inside)
                        | this.bossKeys.keySet().removeIf(inside)
                        | this.completedRooms.removeIf(inside)
                        | this.waveCooldowns.keySet().removeIf(inside)
                        | this.submittedChests.removeIf(inside);
        removed.forEach((long pos) -> this.touched(pos));
        final List<Room> dropped =
                this.rooms.values().stream().filter(room -> box.intersects(room.box())).toList();
        dropped.forEach(this::removeRoom);
        if (changed || !dropped.isEmpty()) {
            this.setDirty();
        }
    }

    private @NotNull List<LockedDoor> lockedDoors() {
        return this.lockedDoors.long2ObjectEntrySet().stream()
                .map(entry -> new LockedDoor(entry.getLongKey(), entry.getValue()))
                .toList();
    }

    private record LockedDoor(long pos, @NotNull EnumDungeonKeyType key) {}

    private record Room(
            @NotNull BoundingBox box,
            @NotNull Optional<Long> door,
            @NotNull Optional<Long> puzzleChest,
            @NotNull List<Long> rewardChests,
            boolean guardianAlive,
            int puzzleTier,
            @NotNull String puzzleTheme,
            @NotNull Optional<Long> submit) {}

    private record WaveRecord(long chest, long time) {}

    public record PuzzleRoom(
            @NotNull BoundingBox box,
            long chest,
            int tier,
            @NotNull String theme,
            @NotNull Optional<Long> submit) {}

    public record BossKey(long door, long vault, @NotNull Optional<UUID> keyId) {}
}
