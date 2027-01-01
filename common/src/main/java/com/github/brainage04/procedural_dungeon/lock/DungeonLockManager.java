package com.github.brainage04.procedural_dungeon.lock;

import com.github.brainage04.procedural_dungeon.api.impl.DungeonEvents;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.util.ChatFeedback;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkLedger;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DungeonLockManager {
    public static final int REFUSAL_SOUND_INTERVAL_TICKS = 10;

    private static final long KEY_SOURCE_LOOT_SEED_SALT = 0x5EED5EEDL;

    private static final @NotNull AtomicLong PLAN_ENTRIES_VISITED = new AtomicLong();

    private static final long LEDGER_MANAGED = Long.MIN_VALUE;

    private static boolean initialized;

    private DungeonLockManager() {}

    public static void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
    }

    public static @NotNull InteractionResult useBlock(
            final @NotNull Player player,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos) {
        return useBlock(player, level, pos, InteractionHand.MAIN_HAND);
    }

    public static @NotNull InteractionResult useBlock(
            final @NotNull Player player,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull InteractionHand hand) {
        final DungeonLockSaveData data = existingData(level);
        if (data == null) {
            return InteractionResult.PASS;
        }
        final BlockPos connected = connectedPos(level, pos);
        final BlockPos lockPos =
                connected != null
                                && data.isLockedBlock(connected.asLong())
                                && !data.isLockedBlock(pos.asLong())
                        ? connected
                        : pos;

        if (data.isPuzzleLocked(lockPos.asLong())) {
            if (awaitsSubmission(level, data, lockPos)) {
                refusal(player, lockPos, "Press the submit button.", hand);
                return InteractionResult.FAIL;
            }
            if (!DungeonPuzzleRooms.isSolved(level, lockPos)) {
                refusal(player, lockPos, "The room's mechanism holds this chest shut.", hand);
                return InteractionResult.FAIL;
            }
            removeSubmitControl(level, data, lockPos);
            unlock(level, data, lockPos);
            flushToLedger(level, data);
            displayMessage(player, "The mechanism releases the chest.");
            DungeonEvents.puzzleSolved(level, pos);
            return InteractionResult.PASS;
        }
        if (data.isEncounterLocked(lockPos.asLong())) {
            refusal(player, lockPos, "The room's guardian still holds this chest shut.", hand);
            return InteractionResult.FAIL;
        }
        final Optional<EnumDungeonKeyType> requiredKey = data.requiredKey(lockPos.asLong());
        if (requiredKey.isEmpty()) {
            return InteractionResult.PASS;
        }

        final EnumDungeonKeyType key = requiredKey.get();
        final boolean door = data.isLockedDoor(lockPos.asLong());
        final Optional<DungeonLockSaveData.BossKey> bossKey =
                door && key == EnumDungeonKeyType.BOSS
                        ? data.bossKey(lowerDoorHalf(level, lockPos).asLong())
                        : Optional.empty();
        if (bossKey.isPresent()
                ? !consumeBoundKey(player, bossKey.get().keyId())
                : !consumeKey(player, key)) {
            refusal(player, lockPos, "This lock needs a %s.".formatted(key.displayName()), hand);
            return InteractionResult.FAIL;
        }

        unlock(level, data, lockPos);
        flushToLedger(level, data);
        displayMessage(player, "Unlocked with a %s.".formatted(key.displayName()));
        LockSounds.unlocked(player, lockPos);
        DungeonEvents.unlocked(level, player, key.getSerializedName(), pos);
        if (door) {
            openDoor(level, lockPos);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    public static boolean canBreak(
            final @NotNull Player player,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        if (data == null) {
            return true;
        }
        if (data.isPuzzleLocked(pos.asLong())) {
            refusal(player, pos, "The room's mechanism holds this chest shut.", null);
            return false;
        }
        if (data.isEncounterLocked(pos.asLong())) {
            refusal(player, pos, "The room's guardian still holds this chest shut.", null);
            return false;
        }
        final Optional<EnumDungeonKeyType> requiredKey = data.requiredKey(pos.asLong());
        if (requiredKey.isPresent()) {
            refusal(
                    player,
                    pos,
                    "This lock needs a %s.".formatted(requiredKey.get().displayName()),
                    null);
            return false;
        }
        if (data.isProtectedFrom(pos, null)) {
            displayMessage(player, "A ward holds this room together while it is sealed.");
            return false;
        }
        return true;
    }

    public static boolean isProtectedFrom(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @Nullable BlockPos from) {
        final DungeonLockSaveData data = existingData(level);
        return data != null && data.hasRooms() && data.isProtectedFrom(pos, from);
    }

    public static boolean isExtractionLocked(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        if (data == null) {
            return false;
        }
        if (data.isLockedBlock(pos.asLong())) {
            return true;
        }
        final BlockPos connected = connectedPos(level, pos);
        return connected != null && data.isLockedBlock(connected.asLong());
    }

    public static void applyPlanForPiece(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockPlan plan,
            final @NotNull BoundingBox pieceBox) {
        if (plan.isEmpty()) {
            return;
        }

        final DungeonLockSaveData data = data(level);
        plan.forEachInChunks(
                pieceBox,
                entry -> {
                    PLAN_ENTRIES_VISITED.incrementAndGet();
                    switch (entry) {
                        case DungeonLockPlan.LockedChest chest -> {
                            final BlockPos pos = BlockPos.of(chest.pos());
                            if (pieceBox.isInside(pos) && level.isLoaded(pos)) {
                                addLockedChest(level, data, pos);
                            }
                        }
                        case DungeonLockPlan.KeySource keySource ->
                                applyKeySource(level, data, plan, keySource, pieceBox);
                        case DungeonLockPlan.Door door ->
                                applyDoor(level, data, plan, door, pieceBox);
                        case DungeonLockPlan.GuardedRoom room ->
                                applyRoom(level, data, room, pieceBox);
                    }
                });
        flushToLedger(level, data);
    }

    private static void applyKeySource(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final @NotNull DungeonLockPlan plan,
            final DungeonLockPlan.@NotNull KeySource keySource,
            final @NotNull BoundingBox pieceBox) {
        final BlockPos pos = BlockPos.of(keySource.pos());
        if (!pieceBox.isInside(pos)
                || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof RandomizableContainer container)) {
            return;
        }
        data.addKeySourceChest(keySource.pos());
        final ResourceKey<LootTable> lootTable =
                ResourceKey.create(Registries.LOOT_TABLE, keySource.lootTable());
        container.setLootTable(
                lootTable, level.getSeed() ^ pos.asLong() ^ KEY_SOURCE_LOOT_SEED_SALT);
        ((BlockEntity) container).setChanged();
        final Optional<Long> bossDoor = plan.bossDoor();
        if (DungeonLockPlan.isBossKeyVault(keySource) && bossDoor.isPresent()) {
            container.unpackLootTable(null);
            final UUID id = data.issueBossKey(bossDoor.get(), keySource.pos());
            boolean bound = false;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                final ItemStack stack = container.getItem(slot);
                if (EnumDungeonKeyType.BOSS.matches(stack)) {
                    if (bound) {
                        container.setItem(slot, ItemStack.EMPTY);
                    } else {
                        EnumDungeonKeyType.bind(stack, id, level.dimension());
                        bound = true;
                    }
                }
            }
            if (!bound) {
                DungeonBossKeys.deliver(
                        level,
                        BlockPos.of(keySource.pos()),
                        EnumDungeonKeyType.BOSS.createStack(id, level.dimension()));
            }
            ((BlockEntity) container).setChanged();
        }
    }

    private static void applyDoor(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final @NotNull DungeonLockPlan plan,
            final DungeonLockPlan.@NotNull Door door,
            final @NotNull BoundingBox pieceBox) {
        final BlockPos lower = BlockPos.of(door.pos());
        if (!pieceBox.isInside(lower)
                || !level.isLoaded(lower)
                || !(level.getBlockState(lower).getBlock() instanceof DoorBlock)) {
            return;
        }
        if (door.lock().isEmpty()) {
            openDoor(level, lower);
            return;
        }
        data.addLockedDoor(lower.asLong(), door.lock().get());
        data.addLockedDoor(lower.above().asLong(), door.lock().get());
        if (door.lock().get() == EnumDungeonKeyType.BOSS
                && data.bossKey(lower.asLong()).isEmpty()) {
            plan.keySources().stream()
                    .filter(DungeonLockPlan::isBossKeyVault)
                    .findFirst()
                    .ifPresent(vault -> data.reserveBossKey(lower.asLong(), vault.pos()));
        }
    }

    private static void applyRoom(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final DungeonLockPlan.@NotNull GuardedRoom room,
            final @NotNull BoundingBox pieceBox) {
        if (!room.box().intersects(pieceBox) || data.isRoomCompleted(room.box())) {
            return;
        }
        data.addGuardedRoom(room.box(), room.door(), room.rewardChests());
        for (final long chest : room.rewardChests()) {
            final BlockPos pos = BlockPos.of(chest);
            if (pieceBox.isInside(pos) && level.isLoaded(pos)) {
                data.addEncounterChest(chest);
                final BlockPos connected = connectedPos(level, pos);
                if (connected != null) {
                    data.addEncounterChest(connected.asLong());
                }
            }
        }
    }

    public static long planEntriesVisited() {
        return PLAN_ENTRIES_VISITED.get();
    }

    public static void lockPuzzleChest(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = data(level);
        data.addPuzzleChest(pos.asLong());
        flushToLedger(level, data);
    }

    public static void protectPuzzleRoom(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final @NotNull BlockPos chest,
            final int tier,
            final @NotNull String theme,
            final @Nullable BlockPos submit) {
        data(level)
                .addPuzzleRoom(
                        box,
                        chest.asLong(),
                        tier,
                        theme,
                        submit == null ? Optional.empty() : Optional.of(submit.asLong()));
    }

    public static long wrongAnswerWaveTime(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        final DungeonLockSaveData data = existingData(level);
        return data == null ? 0L : data.waveTime(chest.asLong());
    }

    public static void recordWrongAnswerWave(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest, final long time) {
        data(level).recordWave(chest.asLong(), time);
    }

    public static void clearWrongAnswerWave(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        final DungeonLockSaveData data = existingData(level);
        if (data != null) {
            data.clearWave(chest.asLong());
        }
    }

    static boolean awaitsSubmission(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final @NotNull BlockPos chest) {
        return data.awaitsSubmission(chest.asLong())
                && data.submitFor(chest.asLong())
                        .filter(
                                pos ->
                                        level.getBlockState(BlockPos.of(pos))
                                                .is(DungeonPuzzleRooms.SUBMIT_BUTTON))
                        .isPresent();
    }

    public static void acceptSubmission(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        final DungeonLockSaveData data = existingData(level);
        if (data == null
                || !data.isPuzzleLocked(chest.asLong())
                || data.isSubmitted(chest.asLong())) {
            return;
        }
        final Optional<BoundingBox> room = data.puzzleRoomBox(chest.asLong());
        data.markSubmitted(chest.asLong());
        data.clearWave(chest.asLong());
        removeSubmitControl(level, data, chest);
        room.ifPresent(box -> PuzzleSolveFanfare.play(level, box, chest));
    }

    private static void removeSubmitControl(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final @NotNull BlockPos chest) {
        data.submitFor(chest.asLong())
                .map(BlockPos::of)
                .filter(pos -> level.getBlockState(pos).is(DungeonPuzzleRooms.SUBMIT_BUTTON))
                .ifPresent(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
    }

    public static void onGuardianRemoved(
            final @NotNull ServerLevel level, final @NotNull Mob guardian) {
        final DungeonLockSaveData data = existingData(level);
        if (data != null) {
            data.endEncounter(EnumDungeonGuardian.home(guardian).orElse(guardian.blockPosition()));
            flushToLedger(level, data);
        }
    }

    public static void forget(final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final DungeonLockSaveData data = existingData(level);
        if (data != null) {
            data.forget(box);
            flushToLedger(level, data);
        }
    }

    public static boolean isPuzzleLocked(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        return data != null && data.isPuzzleLocked(pos.asLong());
    }

    public static boolean isProtectedContainer(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        if (data == null) {
            return false;
        }
        if (data.isLockedBlock(pos.asLong()) || data.isKeySource(pos.asLong())) {
            return true;
        }
        final BlockPos connected = connectedPos(level, pos);
        if (connected != null && data.isLockedBlock(connected.asLong())) {
            return true;
        }
        return data.hasRooms() && data.isProtectedFrom(pos, null);
    }

    public static boolean isEncounterLocked(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        return data != null && data.isEncounterLocked(pos.asLong());
    }

    public static boolean isInProtectedRoom(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        return data != null && data.hasRooms() && data.isProtectedFrom(pos, null);
    }

    public static @NotNull Optional<BoundingBox> roomBoxAt(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        return data == null ? Optional.empty() : data.roomBoxAt(pos);
    }

    public static boolean isDoorLocked(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        return data != null && data.isLockedDoor(pos.asLong());
    }

    public static boolean isExplosionProtected(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final DungeonLockSaveData data = existingData(level);
        if (data == null) {
            return false;
        }
        if (data.isLockedBlock(pos.asLong())) {
            return true;
        }
        if (data.isKeySource(pos.asLong())) {
            if (level.getBlockEntity(pos) instanceof Container) {
                return true;
            }
            data.removeKeySource(pos.asLong());
            flushToLedger(level, data);
        }
        return data.hasRooms() && data.isProtectedFrom(pos, null);
    }

    private static void flushToLedger(
            final @NotNull ServerLevel level, final @NotNull DungeonLockSaveData data) {
        final LongSet changed = data.drainChangedPositions();
        for (final long pos : changed) {
            final BlockPos block = BlockPos.of(pos);
            final LevelChunk chunk =
                    level.getChunk(
                            SectionPos.blockToSectionCoord(block.getX()),
                            SectionPos.blockToSectionCoord(block.getZ()));
            final CompoundTag entry = data.ledgerEntry(pos);
            if (entry == null) {
                DungeonChunkLedger.removeLockEntry(chunk, pos);
            } else {
                DungeonChunkLedger.putLockEntry(chunk, pos, entry);
            }
            if (!DungeonChunkLedger.lockEntries(chunk).containsKey(LEDGER_MANAGED)) {
                DungeonChunkLedger.putLockEntry(chunk, LEDGER_MANAGED, new CompoundTag());
            }
        }
    }

    public static void onChunkLoad(
            final @NotNull ServerLevel level, final @NotNull LevelChunk chunk) {
        final Map<Long, CompoundTag> entries = DungeonChunkLedger.lockEntries(chunk);
        final long chunkKey = chunk.getPos().pack();
        final DungeonLockSaveData data = existingData(level);
        if (entries.containsKey(LEDGER_MANAGED)) {
            if (data == null && entries.size() == 1) {
                return;
            }
            final Map<Long, CompoundTag> positions = new HashMap<>(entries);
            positions.remove(LEDGER_MANAGED);
            (data == null ? data(level) : data).replaceChunk(chunkKey, positions);
        } else if (data != null && data.hasPositionsIn(chunkKey)) {
            for (final long pos : data.positionsIn(chunkKey)) {
                final CompoundTag entry = data.ledgerEntry(pos);
                if (entry != null) {
                    DungeonChunkLedger.putLockEntry(chunk, pos, entry);
                }
            }
            DungeonChunkLedger.putLockEntry(chunk, LEDGER_MANAGED, new CompoundTag());
        }
    }

    static @NotNull DungeonLockSaveData data(final @NotNull ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(DungeonLockSaveData.TYPE);
    }

    static @Nullable DungeonLockSaveData existingData(final @NotNull ServerLevel level) {
        return level.getDataStorage().get(DungeonLockSaveData.TYPE);
    }

    private static void addLockedChest(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final @NotNull BlockPos pos) {
        data.addLockedChest(pos.asLong());
        final BlockPos connectedPos = connectedPos(level, pos);
        if (connectedPos != null) {
            data.addLockedChest(connectedPos.asLong());
        }
    }

    private static void unlock(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final @NotNull BlockPos pos) {
        final BlockPos connectedPos = connectedPos(level, pos);
        data.unlock(pos.asLong());
        if (connectedPos != null) {
            data.unlock(connectedPos.asLong());
        }
    }

    private static @Nullable BlockPos connectedPos(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock) {
            return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                    ? pos.above()
                    : pos.below();
        }
        if (!(state.getBlock() instanceof ChestBlock) || !state.hasProperty(ChestBlock.TYPE)) {
            return null;
        }
        if (state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
            return null;
        }
        return ChestBlock.getConnectedBlockPos(pos, state);
    }

    private static @NotNull BlockPos lowerDoorHalf(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof DoorBlock
                        && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER
                ? pos.below()
                : pos;
    }

    private static void openDoor(final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock door) {
            door.setOpen(null, level, state, pos, true);
        }
    }

    private static boolean consumeKey(
            final @NotNull Player player, final @NotNull EnumDungeonKeyType type) {
        return consumeFirst(player, type::matches);
    }

    private static boolean consumeBoundKey(
            final @NotNull Player player, final @NotNull Optional<UUID> id) {
        return id.isPresent()
                && consumeFirst(
                        player,
                        stack ->
                                EnumDungeonKeyType.BOSS.matches(stack)
                                        && EnumDungeonKeyType.keyId(stack).equals(id));
    }

    private static boolean consumeFirst(
            final @NotNull Player player, final @NotNull Predicate<ItemStack> key) {
        final Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            final ItemStack stack = inventory.getItem(slot);
            if (!key.test(stack)) {
                continue;
            }

            if (!player.isCreative()) {
                stack.shrink(1);
                inventory.setChanged();
            }
            return true;
        }
        return false;
    }

    static void displayMessage(final @NotNull Player player, final @NotNull String message) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendSystemMessage(ChatFeedback.info(message));
        }
    }

    private static void refusal(
            final @NotNull Player player,
            final @NotNull BlockPos pos,
            final @NotNull String message,
            final @Nullable InteractionHand hand) {
        if (LockRefusals.announces(player, pos, hand)) {
            displayMessage(player, message);
        }
        LockSounds.denied(player, pos);
    }
}
