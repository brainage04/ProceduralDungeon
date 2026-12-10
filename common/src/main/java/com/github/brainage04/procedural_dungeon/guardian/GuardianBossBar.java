package com.github.brainage04.procedural_dungeon.guardian;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

/**
 * A boss room's boss bar: the boss's name and health, shown only to the players standing in that
 * room. It is the fight's own announcement, so it never gives the room's position away from
 * outside: a player sees it on entering, and loses it on leaving, on the boss's death, or when the
 * dungeon's records go (a forgotten or reset build).
 *
 * <p>The bar follows the room's record in {@link DungeonLockManager}, which holds the room's box
 * while its guardian lives; a boss whose room has no record gets no bar.
 *
 * <p>A bar is made when its guardian spawns, so a guardian written to disk and loaded again by a
 * restarted server arrives without one: reset that dungeon (which respawns it) if the bar matters
 * more than the progress.
 */
public final class GuardianBossBar {
    private static final @NotNull Map<UUID, Bar> BARS = new HashMap<>();

    private GuardianBossBar() {}

    /**
     * Gives {@code guardian} the boss room's bar, once its room exists. Called for every guardian;
     * only a boss gets one.
     */
    public static void adopt(final @NotNull ServerLevel level, final @NotNull Mob guardian) {
        EnumDungeonGuardian.of(guardian)
                .filter(EnumDungeonGuardian::boss)
                .filter(kind -> !BARS.containsKey(guardian.getUUID()))
                .ifPresent(
                        kind ->
                                BARS.put(
                                        guardian.getUUID(),
                                        new Bar(
                                                level,
                                                guardian,
                                                new ServerBossEvent(
                                                        guardian.getUUID(),
                                                        name(guardian),
                                                        BossEvent.BossBarColor.RED,
                                                        BossEvent.BossBarOverlay.PROGRESS))));
    }

    /**
     * Moves every bar to the players now in its room and updates its fill: the players inside see
     * the boss's health, everyone else sees nothing. A bar whose boss is gone, or whose room's
     * record is gone, is dropped.
     */
    public static void tick(final @NotNull MinecraftServer server) {
        BARS.values().removeIf(bar -> bar.tick(server));
    }

    /**
     * Drops every bar, for example when the server stops; the bars belong to one run of the server.
     */
    public static void clear() {
        for (final Bar bar : List.copyOf(BARS.values())) {
            bar.event.removeAllPlayers();
        }
        BARS.clear();
    }

    /**
     * The bar of {@code guardian}, for tests and diagnostics; empty for a guardian that never got
     * one.
     */
    public static @NotNull Optional<ServerBossEvent> bar(final @NotNull Mob guardian) {
        return Optional.ofNullable(BARS.get(guardian.getUUID())).map(bar -> bar.event);
    }

    private static @NotNull Component name(final @NotNull Mob guardian) {
        final Component custom = guardian.getCustomName();
        return custom != null ? custom : guardian.getType().getDescription();
    }

    private static final class Bar {
        private final @NotNull ServerLevel level;
        private final @NotNull Mob guardian;
        private final @NotNull ServerBossEvent event;

        private Bar(
                final @NotNull ServerLevel level,
                final @NotNull Mob guardian,
                final @NotNull ServerBossEvent event) {
            this.level = level;
            this.guardian = guardian;
            this.event = event;
            event.setDarkenScreen(false);
            event.setPlayBossMusic(false);
            event.setCreateWorldFog(false);
        }

        /**
         * Whether the bar is finished and must be dropped. A level the server has retired (a
         * match's own world, once its match ended) is dropped too: nothing else holds it, and its
         * records would keep the bar alive otherwise.
         */
        private boolean tick(final @NotNull MinecraftServer server) {
            final Optional<BoundingBox> room = this.room();
            if (room.isEmpty()
                    || this.guardian.isRemoved()
                    || !this.guardian.isAlive()
                    || server.getLevel(this.level.dimension()) != this.level) {
                this.event.removeAllPlayers();
                return true;
            }
            this.event.setProgress(this.guardian.getHealth() / this.guardian.getMaxHealth());
            this.showRoom(room.get());
            return false;
        }

        private @NotNull Optional<BoundingBox> room() {
            return EnumDungeonGuardian.home(this.guardian)
                    .flatMap(home -> DungeonLockManager.roomBoxAt(this.level, home));
        }

        private void showRoom(final @NotNull BoundingBox room) {
            for (final ServerPlayer player : this.level.players()) {
                if (room.isInside(player.blockPosition())
                        && !this.event.getPlayers().contains(player)) {
                    this.event.addPlayer(player);
                }
            }
            for (final ServerPlayer viewer : List.copyOf(this.event.getPlayers())) {
                if (viewer.level() != this.level || !room.isInside(viewer.blockPosition())) {
                    this.event.removePlayer(viewer);
                }
            }
        }
    }
}
