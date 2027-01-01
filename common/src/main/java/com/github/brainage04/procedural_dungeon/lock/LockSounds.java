package com.github.brainage04.procedural_dungeon.lock;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

final class LockSounds {
    private static final double BLOCK_CENTER_OFFSET = 0.5;

    private static final @NotNull Map<UUID, Long> LAST_DENIAL = new HashMap<>();

    private LockSounds() {}

    static void denied(final @NotNull Player player, final @NotNull BlockPos pos) {
        if (!(player instanceof ServerPlayer listener)) {
            return;
        }
        final long now = listener.level().getGameTime();
        LAST_DENIAL
                .values()
                .removeIf(last -> now - last >= DungeonLockManager.REFUSAL_SOUND_INTERVAL_TICKS);
        final Long last = LAST_DENIAL.put(listener.getUUID(), now);
        if (last != null && now - last < DungeonLockManager.REFUSAL_SOUND_INTERVAL_TICKS) {
            return;
        }
        play(listener, pos, SoundEvents.CHEST_LOCKED, 1.0F, 1.0F);
    }

    static void unlocked(final @NotNull Player player, final @NotNull BlockPos pos) {
        if (player instanceof ServerPlayer listener) {
            play(listener, pos, SoundEvents.VAULT_OPEN_SHUTTER, 1.0F, 1.0F);
        }
    }

    private static void play(
            final @NotNull ServerPlayer player,
            final @NotNull BlockPos pos,
            final @NotNull SoundEvent sound,
            final float volume,
            final float pitch) {
        player.connection.send(
                new ClientboundSoundPacket(
                        BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                        SoundSource.BLOCKS,
                        pos.getX() + BLOCK_CENTER_OFFSET,
                        pos.getY() + BLOCK_CENTER_OFFSET,
                        pos.getZ() + BLOCK_CENTER_OFFSET,
                        volume,
                        pitch,
                        player.level().getRandom().nextLong()));
    }
}
