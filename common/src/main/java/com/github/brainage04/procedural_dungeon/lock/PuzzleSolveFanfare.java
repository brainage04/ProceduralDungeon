package com.github.brainage04.procedural_dungeon.lock;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * The short rising chiptune a puzzle room plays the moment its mechanism solves it - the tick the
 * machine's gate powers the reward chest - to the players in the room and just outside it.
 *
 * <p>It is a sequence of vanilla note-block sounds, one tick grid at 20 ticks a second: seven notes
 * of the bit instrument (the square-wave chiptune voice) climbing C4, D4, E4, G4, A4, C5, D5, and
 * E5 on the pling for a bell on the last note. Every note is {@link #TICKS_PER_NOTE} ticks apart,
 * so the phrase is a short rising run of {@link #lengthTicks()} ticks, about 1.2 seconds, in the
 * style of a "found a secret" flourish. It is an original phrase, not a cover of any game's.
 *
 * <p>It plays to the players who can hear it at the solve: those inside the room and those within
 * {@link #HEARING_RADIUS} blocks of it (a corridor out, as a room's own walls drown nothing). The
 * listeners are taken once, at that moment, and each note goes straight to their connections from
 * the chest: a player further away hears nothing, and a player who arrives after the solve hears
 * nothing either, because the fanfare has already chosen who it is for.
 *
 * <p>{@link #tick} runs both halves each server tick: {@link PuzzleSolveWatcher} starts a fanfare
 * for a chest whose mechanism just solved it, and the notes due that tick go out.
 */
public final class PuzzleSolveFanfare {
    /** How far outside the room's own box the fanfare still reaches, in blocks. */
    public static final int HEARING_RADIUS = 12;

    /** The chip voice of the run. */
    private static final @NotNull NoteBlockInstrument CHIP = NoteBlockInstrument.BIT;

    /** The bell on the last note. */
    private static final @NotNull NoteBlockInstrument BELL = NoteBlockInstrument.PLING;

    /** One note of the fanfare: a note-block instrument and a note-block index (0-24). */
    private record Note(@NotNull NoteBlockInstrument instrument, int note) {}

    /**
     * The phrase, in order: a run up C4, D4, E4, G4, A4, C5, D5 on the bit instrument, then E5 on
     * the bell.
     */
    private static final @NotNull List<Note> NOTES =
            List.of(
                    new Note(CHIP, 6),
                    new Note(CHIP, 8),
                    new Note(CHIP, 10),
                    new Note(CHIP, 13),
                    new Note(CHIP, 15),
                    new Note(CHIP, 18),
                    new Note(CHIP, 20),
                    new Note(BELL, 22));

    /** Ticks between two notes: three ticks is a sixteenth of a second's run. */
    public static final int TICKS_PER_NOTE = 3;

    /** Fanfares still to finish, in the order they started. */
    private static final @NotNull List<Pending> PENDING = new ArrayList<>();

    private PuzzleSolveFanfare() {}

    /** How long the whole fanfare lasts, in ticks. */
    public static int lengthTicks() {
        return NOTES.size() * TICKS_PER_NOTE;
    }

    /**
     * Starts the fanfare for the players who can hear {@code room}: those inside it and those
     * within {@link #HEARING_RADIUS} blocks of it. Every one of them hears every note; the sound
     * comes from the room's reward chest at {@code origin}.
     */
    static void play(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox room,
            final @NotNull BlockPos origin) {
        final List<ServerPlayer> listeners = listeners(level, room);
        if (listeners.isEmpty()) {
            return;
        }
        PENDING.add(new Pending(level, listeners, Vec3.atCenterOf(origin)));
    }

    /** The players in {@code room} and within {@link #HEARING_RADIUS} blocks of it. */
    static @NotNull List<ServerPlayer> listeners(
            final @NotNull ServerLevel level, final @NotNull BoundingBox room) {
        final BoundingBox hearing = room.inflatedBy(HEARING_RADIUS);
        final List<ServerPlayer> listeners = new ArrayList<>();
        for (final ServerPlayer player : level.players()) {
            if (hearing.isInside(player.blockPosition())) {
                listeners.add(player);
            }
        }
        return listeners;
    }

    /**
     * Detects the puzzle chests that just became solved ({@link PuzzleSolveWatcher}) and plays the
     * notes that are due this tick. Called from the loaders' end-of-server-tick hooks.
     */
    public static void tick(final @NotNull MinecraftServer server) {
        PuzzleSolveWatcher.tick(server);
        if (PENDING.isEmpty()) {
            return;
        }
        for (Iterator<Pending> iterator = PENDING.iterator(); iterator.hasNext(); ) {
            final Pending fanfare = iterator.next();
            if (fanfare.level.getServer() != server) {
                continue;
            }
            if (fanfare.age >= lengthTicks()) {
                iterator.remove();
                continue;
            }
            if (fanfare.age % TICKS_PER_NOTE == 0) {
                fanfare.play(NOTES.get(fanfare.age / TICKS_PER_NOTE));
            }
            fanfare.age++;
        }
    }

    /** Drops every unfinished fanfare; a stopping server sends no more notes. */
    public static void clear() {
        PENDING.clear();
        PuzzleSolveWatcher.clear();
    }

    /** A fanfare being played out, note by note, over its {@link #lengthTicks()} ticks. */
    private static final class Pending {
        private final @NotNull ServerLevel level;

        /** The players who could hear the room at the solve; the fanfare is for them alone. */
        private final @NotNull List<ServerPlayer> listeners;

        private final @NotNull Vec3 origin;
        private int age;

        private Pending(
                final @NotNull ServerLevel level,
                final @NotNull List<ServerPlayer> listeners,
                final @NotNull Vec3 origin) {
            this.level = level;
            this.listeners = List.copyOf(listeners);
            this.origin = origin;
        }

        private void play(final @NotNull Note note) {
            final Holder<SoundEvent> sound = note.instrument().getSoundEvent();
            final float pitch = NoteBlock.getPitchFromNote(note.note());
            final long seed = this.level.getRandom().nextLong();
            for (final ServerPlayer player : this.listeners) {
                if (player.level() != this.level) {
                    continue;
                }
                player.connection.send(
                        new ClientboundSoundPacket(
                                sound,
                                SoundSource.RECORDS,
                                this.origin.x,
                                this.origin.y,
                                this.origin.z,
                                NoteBlock.NOTE_VOLUME,
                                pitch,
                                seed));
            }
        }
    }
}
