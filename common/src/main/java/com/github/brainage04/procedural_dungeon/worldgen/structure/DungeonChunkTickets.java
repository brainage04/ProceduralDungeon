package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.TicketStorage;
import org.jetbrains.annotations.NotNull;

/**
 * Chunk tickets of staged dungeon jobs. PD owns its ticket type: it only loads chunks (no block or
 * entity ticking) and is never saved, so a restart cannot leak it. Jobs that share a chunk share
 * one ticket through a per-level reference count, so the first job to finish does not unload a
 * chunk another job still needs.
 */
public final class DungeonChunkTickets {
    /** Name the loaders register {@link #TICKET_TYPE} under. */
    public static final @NotNull String TICKET_NAME = "staged_generation";

    /** Load only, not persistent, no timeout. */
    public static final @NotNull TicketType TICKET_TYPE =
            new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);

    private static final int RADIUS = 0;

    private static final @NotNull Map<ResourceKey<Level>, Long2IntOpenHashMap> REFERENCES =
            new IdentityHashMap<>();

    private DungeonChunkTickets() {}

    static void acquire(final @NotNull ServerLevel level, final long chunk) {
        final Long2IntOpenHashMap references =
                REFERENCES.computeIfAbsent(level.dimension(), ignored -> new Long2IntOpenHashMap());
        if (references.addTo(chunk, 1) == 0) {
            level.getChunkSource().addTicketWithRadius(TICKET_TYPE, ChunkPos.unpack(chunk), RADIUS);
        }
    }

    static void release(final @NotNull ServerLevel level, final long chunk) {
        final Long2IntOpenHashMap references = REFERENCES.get(level.dimension());
        if (references == null) {
            return;
        }
        final int remaining = references.addTo(chunk, -1) - 1;
        if (remaining <= 0) {
            references.remove(chunk);
            level.getChunkSource()
                    .removeTicketWithRadius(TICKET_TYPE, ChunkPos.unpack(chunk), RADIUS);
        }
    }

    /** Number of jobs holding {@code chunk} in {@code level}. */
    public static int references(final @NotNull ServerLevel level, final long chunk) {
        final Long2IntOpenHashMap references = REFERENCES.get(level.dimension());
        return references == null ? 0 : references.get(chunk);
    }

    /** Whether the chunk has PD's ticket in the level's ticket storage. */
    public static boolean hasTicket(final @NotNull ServerLevel level, final long chunk) {
        for (final Ticket ticket : ticketStorage(level).getTickets(chunk)) {
            if (ticket.getType() == TICKET_TYPE) {
                return true;
            }
        }
        return false;
    }

    /**
     * Forgets every reference count. The tickets themselves are not saved, so they end with the
     * server.
     */
    public static void clear() {
        if (!REFERENCES.isEmpty()) {
            ProceduralDungeon.LOGGER.debug(
                    "Clearing staged dungeon ticket references for {} level(s).",
                    REFERENCES.size());
        }
        REFERENCES.clear();
    }

    private static @NotNull TicketStorage ticketStorage(final @NotNull ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TicketStorage.TYPE);
    }
}
