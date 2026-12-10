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

/**
 * The sounds of a lock, heard only by the player who tried it: a refusal knock when a lock stays
 * shut for them ({@code block.chest.locked}), and a short mechanical clunk when a key opens one
 * ({@code block.vault.open_shutter}).
 *
 * <p>A refusing lock is knocked at most once every {@link
 * DungeonLockManager#REFUSAL_SOUND_INTERVAL_TICKS} ticks for one player, so a held or spammed click
 * is one knock, not a stack of them; the refusal message still appears once for each click, though
 * a click reaches the server once per hand.
 */
final class LockSounds {
    private static final double BLOCK_CENTER_OFFSET = 0.5;

    /**
     * When each player last heard a refusal, by id, as the level's game time. Only recent entries
     * are kept.
     */
    private static final @NotNull Map<UUID, Long> LAST_DENIAL = new HashMap<>();

    private LockSounds() {}

    /**
     * Knocks at {@code pos} for {@code player}, unless they heard a refusal within the last half
     * second.
     */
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

    /** The clunk of a key turning, at {@code pos}, for {@code player}. */
    static void unlocked(final @NotNull Player player, final @NotNull BlockPos pos) {
        if (player instanceof ServerPlayer listener) {
            play(listener, pos, SoundEvents.VAULT_OPEN_SHUTTER, 1.0F, 1.0F);
        }
    }

    /** Plays {@code sound} at {@code pos} to {@code player} only: nobody else hears the lock. */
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
