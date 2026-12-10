package com.github.brainage04.procedural_dungeon.lock;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Which of a click's use packets announces a refusal, so one click says it once.
 *
 * <p>A client tries the main hand first and sends the off-hand use only when the main hand's own
 * use did not consume the click; an iron door's use never consumes it, so every right-click on a
 * locked door reaches the server twice, once per hand. Both uses are refused, and the main-hand use
 * has already told the player why. The off-hand use of the same click is therefore not a second
 * attempt and stays silent. A use that is not the off-hand half of one click - a new click, which
 * always starts with the main hand, or a break attempt, which has no hand - always announces.
 */
final class LockRefusals {
    /**
     * How long a use can follow another at one lock and still be the same click. Both uses of one
     * click are written in the same client tick; a held click repeats every four ticks.
     */
    private static final int SAME_CLICK_TICKS = SharedConstants.TICKS_PER_SECOND;

    /** The last refused use of each player, by id. Only recent entries are kept. */
    private static final @NotNull Map<UUID, LastUse> LAST_USE = new HashMap<>();

    private LockRefusals() {}

    /**
     * Whether the use of {@code pos} in {@code hand} announces its refusal, and remembers it.
     * {@code hand} is null for an action that has no hand of its own, such as a break attempt.
     */
    static boolean announces(
            final @NotNull Player player,
            final @NotNull BlockPos pos,
            final @Nullable InteractionHand hand) {
        if (!(player instanceof ServerPlayer listener)) {
            return true;
        }
        final long now = listener.level().getGameTime();
        LAST_USE.values().removeIf(lastUse -> now - lastUse.tick() >= SAME_CLICK_TICKS);
        final LastUse previous = LAST_USE.put(listener.getUUID(), new LastUse(pos, hand, now));
        return hand != InteractionHand.OFF_HAND
                || previous == null
                || previous.hand() != InteractionHand.MAIN_HAND
                || !previous.pos().equals(pos);
    }

    private record LastUse(@NotNull BlockPos pos, @Nullable InteractionHand hand, long tick) {}
}
