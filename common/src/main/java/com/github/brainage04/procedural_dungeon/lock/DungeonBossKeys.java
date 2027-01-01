package com.github.brainage04.procedural_dungeon.lock;

import com.github.brainage04.procedural_dungeon.api.impl.DungeonEvents;
import com.github.brainage04.procedural_dungeon.util.ChatFeedback;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public final class DungeonBossKeys {
    public static final int CREATIVE_GRACE_TICKS = 600;

    public static final int REISSUE_RANGE = 256;

    private static final double NOTICE_RANGE = 64.0;

    private static final @NotNull Map<UUID, PendingCreativeLoss> PENDING_CREATIVE = new HashMap<>();

    private DungeonBossKeys() {}

    public static void onItemEntityRemoved(
            final @NotNull ItemEntity entity, final Entity.@NotNull RemovalReason reason) {
        if (!reason.shouldDestroy() || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        final ItemStack stack = entity.getItem();
        if (!stack.isEmpty()) {
            destroyed(level.getServer(), stack);
        }
    }

    public static @NotNull Set<UUID> boundIds(final @NotNull Container container) {
        final Set<UUID> ids = new HashSet<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            forEachBoundKey(
                    container.getItem(slot),
                    key -> EnumDungeonKeyType.keyId(key).ifPresent(ids::add));
        }
        return ids;
    }

    public static void deletedFrom(
            final @NotNull MinecraftServer server,
            final @NotNull Set<UUID> before,
            final @NotNull Container container) {
        if (before.isEmpty()) {
            return;
        }
        final Set<UUID> after = boundIds(container);
        for (final UUID id : before) {
            if (!after.contains(id)) {
                destroyedId(server, id);
            }
        }
    }

    public static void onCreativeSlot(
            final @NotNull ServerPlayer player,
            final @NotNull ItemStack previous,
            final @NotNull ItemStack next) {
        forEachBoundKey(
                next, key -> EnumDungeonKeyType.keyId(key).ifPresent(PENDING_CREATIVE::remove));
        final Set<UUID> kept = new HashSet<>();
        forEachBoundKey(next, key -> EnumDungeonKeyType.keyId(key).ifPresent(kept::add));
        forEachBoundKey(
                previous,
                key ->
                        EnumDungeonKeyType.keyId(key)
                                .ifPresent(
                                        id -> {
                                            if (!kept.contains(id)) {
                                                PENDING_CREATIVE.put(
                                                        id,
                                                        new PendingCreativeLoss(
                                                                player.getUUID(),
                                                                player.level()
                                                                                .getServer()
                                                                                .overworld()
                                                                                .getGameTime()
                                                                        + CREATIVE_GRACE_TICKS));
                                            }
                                        }));
    }

    public static void tick(final @NotNull MinecraftServer server) {
        if (PENDING_CREATIVE.isEmpty()) {
            return;
        }
        final long now = server.overworld().getGameTime();
        final List<UUID> lost = new ArrayList<>();
        for (Iterator<Map.Entry<UUID, PendingCreativeLoss>> it =
                        PENDING_CREATIVE.entrySet().iterator();
                it.hasNext(); ) {
            final Map.Entry<UUID, PendingCreativeLoss> entry = it.next();
            if (entry.getValue().deadline() > now) {
                continue;
            }
            it.remove();
            final ServerPlayer player = server.getPlayerList().getPlayer(entry.getValue().player());
            if (player == null || !holds(player, entry.getKey())) {
                lost.add(entry.getKey());
            }
        }
        lost.forEach(id -> destroyedId(server, id));
    }

    public static void clear() {
        PENDING_CREATIVE.clear();
    }

    private static boolean holds(final @NotNull ServerPlayer player, final @NotNull UUID id) {
        if (boundIds(player.getInventory()).contains(id)
                || boundIds(player.getEnderChestInventory()).contains(id)) {
            return true;
        }
        final Set<UUID> open = new HashSet<>();
        for (final Slot slot : player.containerMenu.slots) {
            forEachBoundKey(
                    slot.getItem(), key -> EnumDungeonKeyType.keyId(key).ifPresent(open::add));
        }
        forEachBoundKey(
                player.containerMenu.getCarried(),
                key -> EnumDungeonKeyType.keyId(key).ifPresent(open::add));
        return open.contains(id);
    }

    public static void destroyed(
            final @NotNull MinecraftServer server, final @NotNull ItemStack stack) {
        final List<ItemStack> keys = new ArrayList<>();
        forEachBoundKey(stack, keys::add);
        for (final ItemStack key : keys) {
            final UUID id = EnumDungeonKeyType.keyId(key).orElseThrow();
            final Optional<ServerLevel> dungeon =
                    EnumDungeonKeyType.keyDungeon(key).map(server::getLevel);
            if (dungeon.isEmpty() || !destroyedIn(dungeon.get(), id)) {
                destroyedId(server, id);
            }
        }
    }

    private static void destroyedId(final @NotNull MinecraftServer server, final @NotNull UUID id) {
        for (final ServerLevel level : server.getAllLevels()) {
            if (destroyedIn(level, id)) {
                return;
            }
        }
    }

    private static boolean destroyedIn(final @NotNull ServerLevel level, final @NotNull UUID id) {
        final DungeonLockSaveData data = DungeonLockManager.existingData(level);
        final Optional<DungeonLockSaveData.BossKey> record =
                data == null ? Optional.empty() : data.bossKeyById(id);
        record.ifPresent(
                current -> {
                    reissue(level, data, current);
                    DungeonEvents.keyDestroyed(
                            level,
                            BlockPos.of(current.door()),
                            EnumDungeonKeyType.BOSS.getSerializedName());
                });
        return record.isPresent();
    }

    public static @NotNull Optional<BlockPos> reissueNear(
            final @NotNull ServerLevel level, final @NotNull BlockPos near) {
        final DungeonLockSaveData data = DungeonLockManager.existingData(level);
        if (data == null) {
            return Optional.empty();
        }
        final Optional<DungeonLockSaveData.BossKey> record =
                data.bossKeys().stream()
                        .filter(candidate -> candidate.keyId().isPresent())
                        .filter(
                                candidate ->
                                        BlockPos.of(candidate.door())
                                                .closerThan(near, REISSUE_RANGE))
                        .min(
                                Comparator.comparingDouble(
                                        candidate -> BlockPos.of(candidate.door()).distSqr(near)));
        record.ifPresent(current -> reissue(level, data, current));
        return record.map(current -> BlockPos.of(current.vault()));
    }

    private static void reissue(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final DungeonLockSaveData.@NotNull BossKey record) {
        final UUID id = data.issueBossKey(record.door(), record.vault());
        final BlockPos vault = BlockPos.of(record.vault());
        deliver(level, vault, EnumDungeonKeyType.BOSS.createStack(id, level.dimension()));
        final BlockPos door = BlockPos.of(record.door());
        final Component notice =
                ChatFeedback.info(
                        "The Boss Key was destroyed. A new one waits in the boss key vault.");
        for (final ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(door, NOTICE_RANGE)
                    || player.blockPosition().closerThan(vault, NOTICE_RANGE)) {
                player.sendSystemMessage(notice);
            }
        }
    }

    static void deliver(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull ItemStack key) {
        if (level.getBlockEntity(pos) instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (container.getItem(slot).isEmpty()) {
                    container.setItem(slot, key);
                    container.setChanged();
                    return;
                }
            }
        }
        final Vec3 at = Vec3.atCenterOf(pos);
        final ItemEntity entity = new ItemEntity(level, at.x, at.y, at.z, key, 0.0, 0.0, 0.0);
        entity.setUnlimitedLifetime();
        level.addFreshEntity(entity);
    }

    private static void forEachBoundKey(
            final @NotNull ItemStack stack, final @NotNull Consumer<ItemStack> action) {
        if (stack.isEmpty()) {
            return;
        }
        if (EnumDungeonKeyType.BOSS.matches(stack)) {
            if (EnumDungeonKeyType.keyId(stack).isPresent()) {
                action.accept(stack);
            }
            return;
        }
        final ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        if (contents != null) {
            contents.nonEmptyItemCopyStream().forEach(inner -> forEachBoundKey(inner, action));
        }
        final BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            bundle.itemCopies().forEach(inner -> forEachBoundKey(inner, action));
        }
    }

    private record PendingCreativeLoss(@NotNull UUID player, long deadline) {}
}
