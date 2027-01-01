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

final class LockRefusals {
    private static final int SAME_CLICK_TICKS = SharedConstants.TICKS_PER_SECOND;

    private static final @NotNull Map<UUID, LastUse> LAST_USE = new HashMap<>();

    private LockRefusals() {}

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
