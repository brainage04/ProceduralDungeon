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

/**
 * The short rising chiptune a puzzle room plays the moment its mechanism solves it - the tick the
 * machine's gate powers the reward chest - to the players in the room and just outside it.
 *
 * <p>It is a sequence of vanilla note-block sounds, one tick grid at 20 ticks a second: six notes
 * of the bit instrument (the square-wave chiptune voice) climbing an F sharp major arpeggio and
 * then stepwise to the octave, F#4, A#4, C#5, D#5, E#5, F#5, with a pling over the last one for a
 * bell on the arrival. The last note is left to ring, so the phrase is a fast run up to a held high
 * note that resolves: {@link #lengthTicks()} ticks, about 1.4 seconds. It is an original phrase in
 * the style of a "found a secret" flourish, not a cover of any game's.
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
    private static final NoteBlockInstrument CHIP = NoteBlockInstrument.BIT;

    /** The bell over the last note. */
    private static final NoteBlockInstrument BELL = NoteBlockInstrument.PLING;

    /** Ticks the last note is left to ring before the fanfare is done. */
    private static final int RING_TICKS = 16;

    /** One note of the fanfare: a note-block instrument and a note-block index (0-24). */
    private record Note(NoteBlockInstrument instrument, int note) {}

    /** The notes that sound on one tick of the phrase. */
    private record Onset(int tick, List<Note> notes) {}

    /**
     * The phrase, in order: an F sharp major arpeggio (F#4, A#4, C#5) played fast, then the two
     * steps above it (D#5, E#5) and the octave (F#5) with a bell over it. Uneven tick gaps are the
     * point: a run that presses forward, then an arrival held.
     */
    private static final List<Onset> ONSETS =
            List.of(
                    new Onset(0, List.of(new Note(CHIP, 12))),
                    new Onset(2, List.of(new Note(CHIP, 16))),
                    new Onset(4, List.of(new Note(CHIP, 19))),
                    new Onset(7, List.of(new Note(CHIP, 21))),
                    new Onset(9, List.of(new Note(CHIP, 23))),
                    new Onset(12, List.of(new Note(CHIP, 24), new Note(BELL, 24))));

    /** The notes due on each tick of a fanfare; the ticks between onsets hold an empty list. */
    private static final List<List<Note>> BY_TICK = buildTicks();

    /** Fanfares still to finish, in the order they started. */
    private static final List<Pending> PENDING = new ArrayList<>();

    private PuzzleSolveFanfare() {}

    /** How long the whole fanfare lasts, in ticks. */
    public static int lengthTicks() {
        return BY_TICK.size();
    }

    /**
     * Starts the fanfare for the players who can hear {@code room}: those inside it and those
     * within {@link #HEARING_RADIUS} blocks of it. Every one of them hears every note; the sound
     * comes from the room's reward chest at {@code origin}.
     */
    static void play(ServerLevel level, BoundingBox room, BlockPos origin) {
        BoundingBox hearing = room.inflatedBy(HEARING_RADIUS);
        List<ServerPlayer> listeners = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (hearing.isInside(player.blockPosition())) {
                listeners.add(player);
            }
        }
        if (listeners.isEmpty()) {
            return;
        }
        PENDING.add(new Pending(level, listeners, Vec3.atCenterOf(origin)));
    }

    /**
     * Detects the puzzle chests that just became solved ({@link PuzzleSolveWatcher}) and plays the
     * notes that are due this tick. Called from the loaders' end-of-server-tick hooks.
     */
    public static void tick(MinecraftServer server) {
        PuzzleSolveWatcher.tick(server);
        if (PENDING.isEmpty()) {
            return;
        }
        for (Iterator<Pending> iterator = PENDING.iterator(); iterator.hasNext(); ) {
            Pending fanfare = iterator.next();
            if (fanfare.level.getServer() != server) {
                continue;
            }
            if (fanfare.age >= lengthTicks()) {
                iterator.remove();
                continue;
            }
            for (Note note : BY_TICK.get(fanfare.age)) {
                fanfare.play(note);
            }
            fanfare.age++;
        }
    }

    /** Drops every unfinished fanfare; a stopping server sends no more notes. */
    public static void clear() {
        PENDING.clear();
        PuzzleSolveWatcher.clear();
    }

    private static List<List<Note>> buildTicks() {
        int length = ONSETS.getLast().tick() + RING_TICKS;
        List<List<Note>> due = new ArrayList<>(length);
        for (int tick = 0; tick < length; tick++) {
            due.add(List.of());
        }
        for (Onset onset : ONSETS) {
            List<Note> notes = new ArrayList<>(due.get(onset.tick()));
            notes.addAll(onset.notes());
            due.set(onset.tick(), List.copyOf(notes));
        }
        return List.copyOf(due);
    }

    /** A fanfare being played out, note by note, over its {@link #lengthTicks()} ticks. */
    private static final class Pending {
        private final ServerLevel level;

        /** The players who could hear the room at the solve; the fanfare is for them alone. */
        private final List<ServerPlayer> listeners;

        private final Vec3 origin;
        private int age;

        private Pending(ServerLevel level, List<ServerPlayer> listeners, Vec3 origin) {
            this.level = level;
            this.listeners = List.copyOf(listeners);
            this.origin = origin;
        }

        private void play(Note note) {
            Holder<SoundEvent> sound = note.instrument().getSoundEvent();
            float pitch = NoteBlock.getPitchFromNote(note.note());
            long seed = this.level.getRandom().nextLong();
            for (ServerPlayer player : this.listeners) {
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
