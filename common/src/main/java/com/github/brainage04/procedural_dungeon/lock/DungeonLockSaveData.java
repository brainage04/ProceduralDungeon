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
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Lock state of one level. Per-position state (locked chests and doors, key sources, puzzle and
 * encounter chests) is an index of the chunks' own ledger entries ({@code DungeonChunkLedger}),
 * which are saved with the blocks and win on chunk load; rooms, finished encounters and boss-key
 * records live only here.
 *
 * <p>Format versions: 0 (no {@code format_version} field) held only chests, doors, key sources and
 * puzzle chests; 1 adds protected rooms, encounter chests and boss-key records; 2 adds a puzzle
 * room's tier, theme and submit button, and each room's wrong-answer cooldown. Older data loads
 * unchanged.
 */
public class DungeonLockSaveData extends SavedData {
    public static final int FORMAT_VERSION = 2;
    private static final String LEDGER_RUSTED = "rusted_chest";
    private static final String LEDGER_DOOR = "door";
    private static final String LEDGER_KEY_SOURCE = "key_source";
    private static final String LEDGER_PUZZLE = "puzzle_chest";
    private static final String LEDGER_ENCOUNTER = "encounter_chest";

    private static final Codec<LockedDoor> LOCKED_DOOR_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG.fieldOf("pos").forGetter(LockedDoor::pos),
                                            DungeonKeyType.CODEC
                                                    .fieldOf("key")
                                                    .forGetter(LockedDoor::key))
                                    .apply(instance, LockedDoor::new));

    private static final Codec<Room> ROOM_CODEC =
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

    /** One room's wrong-answer cooldown: the chest it belongs to and the tick it was last set. */
    private static final Codec<WaveRecord> WAVE_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG
                                                    .fieldOf("chest")
                                                    .forGetter(WaveRecord::chest),
                                            Codec.LONG.fieldOf("time").forGetter(WaveRecord::time))
                                    .apply(instance, WaveRecord::new));

    private static final Codec<BossKey> BOSS_KEY_CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.LONG.fieldOf("door").forGetter(BossKey::door),
                                            Codec.LONG.fieldOf("vault").forGetter(BossKey::vault),
                                            UUIDUtil.CODEC
                                                    .optionalFieldOf("key_id")
                                                    .forGetter(BossKey::keyId))
                                    .apply(instance, BossKey::new));

    /** The codec {@link #TYPE} saves with; NeoForge deprecates {@code SavedDataType#codec()}. */
    public static final Codec<DungeonLockSaveData> CODEC =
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

    // PD's own format_version versions this data; no vanilla fixer touches command storage
    // contents.
    public static final SavedDataType<DungeonLockSaveData> TYPE =
            new SavedDataType<>(
                    ProceduralDungeon.of("dungeon_locks"),
                    DungeonLockSaveData::new,
                    CODEC,
                    DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final LongSet lockedChests = new LongOpenHashSet();
    private final Long2ObjectMap<DungeonKeyType> lockedDoors = new Long2ObjectOpenHashMap<>();
    private final LongSet keySourceChests = new LongOpenHashSet();
    private final LongSet puzzleChests = new LongOpenHashSet();
    private final Long2ObjectMap<Room> rooms = new Long2ObjectOpenHashMap<>();
    private final LongSet completedRooms = new LongOpenHashSet();
    private final LongSet encounterChests = new LongOpenHashSet();
    private final Long2ObjectMap<BossKey> bossKeys = new Long2ObjectOpenHashMap<>();
    // When each puzzle room last sent a wrong-answer wave, by reward chest.
    private final Long2LongMap waveCooldowns = new Long2LongOpenHashMap();
    // The puzzle rooms whose submit button a player has pressed with the mechanism set, by reward
    // chest: their chest opens on use.
    private final LongSet submittedChests = new LongOpenHashSet();
    // Derived: positions with any lock state, by chunk, for reconciling a chunk with its ledger
    // entries on load.
    private final Long2ObjectMap<LongSet> positionsByChunk = new Long2ObjectOpenHashMap<>();
    // Positions changed since the lock manager last copied them into their chunks' ledgers.
    private final LongSet changedPositions = new LongOpenHashSet();
    // Derived: rooms by every chunk their box touches, so per-block checks stay a hash lookup.
    private final Long2ObjectMap<List<Room>> roomsByChunk = new Long2ObjectOpenHashMap<>();

    public DungeonLockSaveData() {}

    private DungeonLockSaveData(
            int formatVersion,
            List<Long> lockedChests,
            List<LockedDoor> lockedDoors,
            List<Long> keySourceChests,
            List<Long> puzzleChests,
            List<Room> rooms,
            List<Long> completedRooms,
            List<Long> encounterChests,
            List<BossKey> bossKeys,
            List<WaveRecord> waveRecords,
            List<Long> submittedChests) {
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
        for (LongSet set :
                List.of(
                        this.lockedChests,
                        this.lockedDoors.keySet(),
                        this.keySourceChests,
                        this.puzzleChests,
                        this.encounterChests)) {
            set.forEach((long pos) -> index(pos));
        }
        if (formatVersion < FORMAT_VERSION) {
            setDirty();
        }
    }

    // ---- Chests and doors

    /** Whether {@code pos} is a puzzle reward chest that its room's mechanism still holds shut. */
    public boolean isPuzzleLocked(long pos) {
        return puzzleChests.contains(pos);
    }

    /** Whether any puzzle reward chest is still held shut. */
    public boolean hasPuzzleChests() {
        return !puzzleChests.isEmpty();
    }

    /** Hands every puzzle reward chest still held shut to {@code consumer}. */
    public void forEachPuzzleChest(LongConsumer consumer) {
        puzzleChests.forEach(consumer);
    }

    public void addPuzzleChest(long pos) {
        if (puzzleChests.add(pos)) {
            touched(pos);
        }
    }

    /**
     * Whether {@code pos} is a guarded room's reward chest whose guardian is still in the world.
     */
    public boolean isEncounterLocked(long pos) {
        return encounterChests.contains(pos);
    }

    public void addEncounterChest(long pos) {
        if (encounterChests.add(pos)) {
            touched(pos);
        }
    }

    /** The key needed to open the block at {@code pos}, or empty when it is not locked. */
    public Optional<DungeonKeyType> requiredKey(long pos) {
        if (lockedChests.contains(pos)) {
            return Optional.of(DungeonKeyType.RUSTED);
        }
        return Optional.ofNullable(lockedDoors.get(pos));
    }

    public boolean isLockedDoor(long pos) {
        return lockedDoors.containsKey(pos);
    }

    /** Whether {@code pos} itself is a lock, a key source or a puzzle or encounter chest. */
    public boolean isLockedBlock(long pos) {
        return lockedChests.contains(pos)
                || lockedDoors.containsKey(pos)
                || puzzleChests.contains(pos)
                || encounterChests.contains(pos);
    }

    /**
     * Whether explosions must spare {@code pos}: a lock or a key source, as recorded (the manager
     * also checks the key source still stands).
     */
    public boolean isExplosionProtected(long pos) {
        return isLockedBlock(pos) || keySourceChests.contains(pos);
    }

    public boolean isKeySource(long pos) {
        return keySourceChests.contains(pos);
    }

    public List<Long> getLockedChests() {
        return List.copyOf(lockedChests);
    }

    public List<Long> getLockedDoors(DungeonKeyType key) {
        return lockedDoors.long2ObjectEntrySet().stream()
                .filter(entry -> entry.getValue() == key)
                .map(Long2ObjectMap.Entry::getLongKey)
                .toList();
    }

    public List<Long> getKeySourceChests() {
        return List.copyOf(keySourceChests);
    }

    public void addLockedChest(long pos) {
        if (lockedChests.add(pos)) {
            touched(pos);
        }
    }

    public void addLockedDoor(long pos, DungeonKeyType key) {
        if (lockedDoors.put(pos, key) != key) {
            touched(pos);
        }
    }

    public void addKeySourceChest(long pos) {
        if (keySourceChests.add(pos)) {
            touched(pos);
        }
    }

    public void removeKeySource(long pos) {
        if (keySourceChests.remove(pos)) {
            touched(pos);
        }
    }

    /**
     * Opens whatever lock sits at {@code pos}: a rusted, puzzle or encounter chest, a door, or a
     * key source. A room whose last lock this was stops being protected.
     */
    public void unlock(long pos) {
        if (submittedChests.remove(pos)) {
            setDirty();
        }
        boolean changed =
                lockedChests.remove(pos)
                        | lockedDoors.remove(pos) != null
                        | puzzleChests.remove(pos)
                        | encounterChests.remove(pos)
                        | keySourceChests.remove(pos)
                        | bossKeys.remove(pos) != null;
        if (changed) {
            touched(pos);
            pruneRooms();
        }
    }

    // ---- Chunk ledger entries

    /**
     * The lock state at {@code pos} as a chunk ledger entry, or {@code null} when nothing is locked
     * or kept there.
     */
    public CompoundTag ledgerEntry(long pos) {
        if (!hasPosition(pos)) {
            return null;
        }
        CompoundTag entry = new CompoundTag();
        if (lockedChests.contains(pos)) {
            entry.putBoolean(LEDGER_RUSTED, true);
        }
        DungeonKeyType door = lockedDoors.get(pos);
        if (door != null) {
            entry.store(LEDGER_DOOR, DungeonKeyType.CODEC, door);
        }
        if (keySourceChests.contains(pos)) {
            entry.putBoolean(LEDGER_KEY_SOURCE, true);
        }
        if (puzzleChests.contains(pos)) {
            entry.putBoolean(LEDGER_PUZZLE, true);
        }
        if (encounterChests.contains(pos)) {
            entry.putBoolean(LEDGER_ENCOUNTER, true);
        }
        return entry;
    }

    /**
     * Replaces this index's lock state for every position in {@code chunk} with the chunk's own
     * ledger entries, which were saved together with the chunk's blocks. Rooms whose last lock is
     * gone stop being protected.
     */
    public void replaceChunk(long chunk, Map<Long, CompoundTag> entries) {
        LongSet stale = positionsByChunk.get(chunk);
        LongOpenHashSet affected =
                stale == null ? new LongOpenHashSet() : new LongOpenHashSet(stale);
        entries.keySet().forEach(pos -> affected.add(pos.longValue()));
        boolean changed = false;
        for (long pos : affected) {
            CompoundTag entry = entries.get(pos);
            boolean rusted = entry != null && entry.getBooleanOr(LEDGER_RUSTED, false);
            Optional<DungeonKeyType> door =
                    entry == null
                            ? Optional.empty()
                            : entry.read(LEDGER_DOOR, DungeonKeyType.CODEC);
            boolean keySource = entry != null && entry.getBooleanOr(LEDGER_KEY_SOURCE, false);
            boolean puzzle = entry != null && entry.getBooleanOr(LEDGER_PUZZLE, false);
            boolean encounter = entry != null && entry.getBooleanOr(LEDGER_ENCOUNTER, false);
            changed |=
                    set(lockedChests, pos, rusted)
                            | set(keySourceChests, pos, keySource)
                            | set(puzzleChests, pos, puzzle)
                            | set(encounterChests, pos, encounter);
            DungeonKeyType previous =
                    door.isPresent() ? lockedDoors.put(pos, door.get()) : lockedDoors.remove(pos);
            changed |= previous != door.orElse(null);
            index(pos);
        }
        if (changed) {
            setDirty();
            pruneRooms();
        }
    }

    public boolean hasPositionsIn(long chunk) {
        LongSet positions = positionsByChunk.get(chunk);
        return positions != null && !positions.isEmpty();
    }

    public LongSet positionsIn(long chunk) {
        LongSet positions = positionsByChunk.get(chunk);
        return positions == null ? new LongOpenHashSet() : new LongOpenHashSet(positions);
    }

    /** The positions changed since the last call, for copying into their chunks' ledgers. */
    public LongSet drainChangedPositions() {
        LongSet drained = new LongOpenHashSet(changedPositions);
        changedPositions.clear();
        return drained;
    }

    private static boolean set(LongSet set, long pos, boolean present) {
        return present ? set.add(pos) : set.remove(pos);
    }

    private boolean hasPosition(long pos) {
        return lockedChests.contains(pos)
                || lockedDoors.containsKey(pos)
                || keySourceChests.contains(pos)
                || puzzleChests.contains(pos)
                || encounterChests.contains(pos);
    }

    private void touched(long pos) {
        changedPositions.add(pos);
        index(pos);
        setDirty();
    }

    private void index(long pos) {
        BlockPos block = BlockPos.of(pos);
        long chunk = ChunkPos.pack(block.getX() >> 4, block.getZ() >> 4);
        if (hasPosition(pos)) {
            positionsByChunk.computeIfAbsent(chunk, ignored -> new LongOpenHashSet()).add(pos);
        } else {
            LongSet positions = positionsByChunk.get(chunk);
            if (positions != null && positions.remove(pos) && positions.isEmpty()) {
                positionsByChunk.remove(chunk);
            }
        }
    }

    // ---- Rooms

    /**
     * Records a guarded room (once): protected while {@code door} stays locked or its guardian
     * lives.
     */
    public void addGuardedRoom(BoundingBox box, long door, List<Long> rewardChests) {
        long key = roomKey(box);
        if (rooms.containsKey(key) || completedRooms.contains(key)) {
            return;
        }
        putRoom(
                new Room(
                        box,
                        Optional.of(door),
                        Optional.empty(),
                        rewardChests,
                        true,
                        1,
                        "",
                        Optional.empty()));
        setDirty();
    }

    /**
     * Records a puzzle room: protected while its reward chest is held shut. Its dungeon tier sizes
     * the wrong-answer wave, its theme picks the wave's mobs and {@code submit} is the button that
     * asks for the wave.
     */
    public void addPuzzleRoom(
            BoundingBox box, long chest, int tier, String theme, Optional<Long> submit) {
        long key = roomKey(box);
        if (rooms.containsKey(key)) {
            return;
        }
        putRoom(
                new Room(
                        box,
                        Optional.empty(),
                        Optional.of(chest),
                        List.of(),
                        false,
                        tier,
                        theme,
                        submit));
        setDirty();
    }

    /**
     * Every protected room that has a puzzle chest, as the wrong-answer tick sees it: its box, its
     * reward chest, its tier, its theme and its submit button.
     */
    public List<PuzzleRoom> puzzleRooms() {
        List<PuzzleRoom> found = new ArrayList<>();
        for (Room room : rooms.values()) {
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

    /**
     * The submit button of the room whose reward chest is {@code chest}, if it has one. A room
     * placed piece by piece can be recorded more than once, and only the record that holds the
     * button names it.
     */
    public Optional<Long> submitFor(long chest) {
        for (Room room : rooms.values()) {
            if (room.puzzleChest().filter(candidate -> candidate == chest).isPresent()
                    && room.submit().isPresent()) {
                return room.submit();
            }
        }
        return Optional.empty();
    }

    /**
     * Whether the room whose reward chest is {@code chest} still waits for a player to press its
     * submit button: it has one, and nobody has pressed it with the mechanism set.
     */
    public boolean awaitsSubmission(long chest) {
        return !submittedChests.contains(chest) && submitFor(chest).isPresent();
    }

    /** Records that a player submitted the right answer of the room at {@code chest}. */
    public void markSubmitted(long chest) {
        if (submittedChests.add(chest)) {
            setDirty();
        }
    }

    /** Whether a player has submitted the right answer of the room at {@code chest}. */
    public boolean isSubmitted(long chest) {
        return submittedChests.contains(chest);
    }

    /** The game tick of the room's last wrong-answer wave, or 0 when it never sent one. */
    public long waveTime(long chest) {
        return waveCooldowns.get(chest);
    }

    /** Records that the room at {@code chest} sent a wrong-answer wave at {@code time}. */
    public void recordWave(long chest, long time) {
        waveCooldowns.put(chest, time);
        setDirty();
    }

    /** Forgets the room's wrong-answer cooldown, e.g. when the room is solved. */
    public void clearWave(long chest) {
        if (waveCooldowns.remove(chest) != 0L) {
            setDirty();
        }
    }

    private List<WaveRecord> waveRecords() {
        List<WaveRecord> records = new ArrayList<>();
        waveCooldowns.forEach((long chest, long time) -> records.add(new WaveRecord(chest, time)));
        return records;
    }

    public boolean isRoomCompleted(BoundingBox box) {
        return completedRooms.contains(roomKey(box));
    }

    /**
     * The box of the recorded room whose reward chest is {@code chest}, if any: the room a player
     * must stand in to hear its puzzle's fanfare. Read before the chest's lock is released, which
     * stops the room being protected and drops its record.
     */
    public Optional<BoundingBox> puzzleRoomBox(long chest) {
        for (Room room : rooms.values()) {
            if (room.puzzleChest().filter(candidate -> candidate == chest).isPresent()) {
                return Optional.of(room.box());
            }
        }
        return Optional.empty();
    }

    /**
     * Ends the encounter of the guarded room holding {@code home} (a guardian's spawn point): its
     * reward chests unlock. Returns the reward chests released, or an empty list when no living
     * encounter holds that point.
     */
    public List<Long> endEncounter(BlockPos home) {
        for (Room room : roomsAt(home)) {
            if (room.guardianAlive() && room.box().isInside(home)) {
                long key = roomKey(room.box());
                putRoom(
                        new Room(
                                room.box(),
                                room.door(),
                                room.puzzleChest(),
                                room.rewardChests(),
                                false,
                                room.puzzleTier(),
                                room.puzzleTheme(),
                                room.submit()));
                completedRooms.add(key);
                room.rewardChests()
                        .forEach(
                                chest -> {
                                    if (encounterChests.remove(chest.longValue())) {
                                        touched(chest);
                                    }
                                });
                setDirty();
                pruneRooms();
                return room.rewardChests();
            }
        }
        return List.of();
    }

    /**
     * The box of the guarded room holding {@code pos} while its guardian lives, or empty. The box
     * is the room's interior, which a boss room's boss bar scans for its viewers.
     */
    public Optional<BoundingBox> roomBoxAt(BlockPos pos) {
        for (Room room : roomsAt(pos)) {
            if (room.guardianAlive() && room.box().isInside(pos)) {
                return Optional.of(room.box());
            }
        }
        return Optional.empty();
    }

    /**
     * Whether {@code pos} lies inside a room that is still protected, and the room does not also
     * hold {@code from} (a piston or a fluid source moving something inside one room is that room's
     * own business).
     */
    public boolean isProtectedFrom(BlockPos pos, BlockPos from) {
        for (Room room : roomsAt(pos)) {
            if (room.box().isInside(pos)
                    && (from == null || !room.box().isInside(from))
                    && isProtected(room)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasRooms() {
        return !rooms.isEmpty();
    }

    private List<Room> roomsAt(BlockPos pos) {
        List<Room> found = roomsByChunk.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
        return found == null ? List.of() : found;
    }

    private boolean isProtected(Room room) {
        return room.guardianAlive()
                || room.door().filter(door -> lockedDoors.containsKey(door.longValue())).isPresent()
                || room.puzzleChest()
                        .filter(chest -> puzzleChests.contains(chest.longValue()))
                        .isPresent();
    }

    private void pruneRooms() {
        List<Room> released = new ArrayList<>();
        for (Room room : rooms.values()) {
            if (!isProtected(room)) {
                released.add(room);
            }
        }
        released.forEach(this::removeRoom);
    }

    private void putRoom(Room room) {
        long key = roomKey(room.box());
        Room previous = rooms.put(key, room);
        if (previous != null) {
            forEachChunk(previous.box(), chunk -> roomsByChunk.get(chunk).remove(previous));
        }
        forEachChunk(
                room.box(),
                chunk ->
                        roomsByChunk
                                .computeIfAbsent(chunk, ignored -> new ArrayList<>())
                                .add(room));
    }

    private void removeRoom(Room room) {
        rooms.remove(roomKey(room.box()));
        room.puzzleChest()
                .ifPresent(
                        chest -> {
                            waveCooldowns.remove(chest.longValue());
                            submittedChests.remove(chest.longValue());
                        });
        forEachChunk(
                room.box(),
                chunk -> {
                    List<Room> list = roomsByChunk.get(chunk);
                    list.remove(room);
                    if (list.isEmpty()) {
                        roomsByChunk.remove(chunk);
                    }
                });
        setDirty();
    }

    private static void forEachChunk(BoundingBox box, LongConsumer action) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                action.accept(ChunkPos.pack(x, z));
            }
        }
    }

    private static long roomKey(BoundingBox box) {
        return BlockPos.asLong(box.minX(), box.minY(), box.minZ());
    }

    // ---- Boss keys

    public Optional<BossKey> bossKey(long door) {
        return Optional.ofNullable(bossKeys.get(door));
    }

    public List<BossKey> bossKeys() {
        return List.copyOf(bossKeys.values());
    }

    /** The boss-key record whose current key carries {@code id}. */
    public Optional<BossKey> bossKeyById(UUID id) {
        return bossKeys.values().stream()
                .filter(record -> record.keyId().equals(Optional.of(id)))
                .findFirst();
    }

    /**
     * Records that the boss door at {@code door} takes its key from {@code vault}, before that
     * vault is placed.
     */
    public void reserveBossKey(long door, long vault) {
        if (!bossKeys.containsKey(door)) {
            bossKeys.put(door, new BossKey(door, vault, Optional.empty()));
            setDirty();
        }
    }

    /**
     * Gives the boss door at {@code door} a key from {@code vault} with a new id, retiring any
     * earlier one.
     */
    public UUID issueBossKey(long door, long vault) {
        UUID id = UUID.randomUUID();
        bossKeys.put(door, new BossKey(door, vault, Optional.of(id)));
        setDirty();
        return id;
    }

    // ---- Purge

    /**
     * Drops every record inside {@code box}: locks, key sources, puzzle and encounter chests, rooms
     * and boss keys.
     */
    public void forget(BoundingBox box) {
        LongPredicate inside = pos -> box.isInside(BlockPos.of(pos));
        LongOpenHashSet removed = new LongOpenHashSet();
        for (LongSet positions : positionsByChunk.values()) {
            positions.forEach(
                    (long pos) -> {
                        if (inside.test(pos)) {
                            removed.add(pos);
                        }
                    });
        }
        boolean changed =
                lockedChests.removeIf(inside)
                        | lockedDoors.keySet().removeIf(inside)
                        | keySourceChests.removeIf(inside)
                        | puzzleChests.removeIf(inside)
                        | encounterChests.removeIf(inside)
                        | bossKeys.keySet().removeIf(inside)
                        | completedRooms.removeIf(inside)
                        | waveCooldowns.keySet().removeIf(inside)
                        | submittedChests.removeIf(inside);
        removed.forEach((long pos) -> touched(pos));
        List<Room> dropped =
                rooms.values().stream().filter(room -> box.intersects(room.box())).toList();
        dropped.forEach(this::removeRoom);
        if (changed || !dropped.isEmpty()) {
            setDirty();
        }
    }

    private List<LockedDoor> lockedDoors() {
        return lockedDoors.long2ObjectEntrySet().stream()
                .map(entry -> new LockedDoor(entry.getLongKey(), entry.getValue()))
                .toList();
    }

    private record LockedDoor(long pos, DungeonKeyType key) {}

    /**
     * A protected room: a guarded room has a door (and reward chests until its guardian is gone), a
     * puzzle room has its reward chest.
     */
    private record Room(
            BoundingBox box,
            Optional<Long> door,
            Optional<Long> puzzleChest,
            List<Long> rewardChests,
            boolean guardianAlive,
            int puzzleTier,
            String puzzleTheme,
            Optional<Long> submit) {}

    /** One puzzle room's wrong-answer cooldown record, as saved. */
    private record WaveRecord(long chest, long time) {}

    /**
     * A protected puzzle room: its interior box, its reward chest, its dungeon tier, its theme and
     * the submit button the room placed, if any.
     */
    public record PuzzleRoom(
            BoundingBox box, long chest, int tier, String theme, Optional<Long> submit) {}

    /**
     * The boss door at {@code door} opens only for the key carrying {@code keyId}; the vault chest
     * at {@code vault} gets a fresh key when that one is destroyed. An empty id means the vault has
     * not been placed yet.
     */
    public record BossKey(long door, long vault, Optional<UUID> keyId) {}
}
