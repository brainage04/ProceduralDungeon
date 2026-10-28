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
 * The short rising chiptune a puzzle room plays to the players inside it when its mechanism
 * releases the reward chest.
 *
 * <p>It is a sequence of vanilla note-block sounds - the {@code bit} instrument (a square-wave
 * chiptune voice) with a {@code pling} on the last note - pitched from the note-block scale, one
 * note every {@link #TICKS_PER_NOTE} ticks: C4, D4, E4, G4, A4, C5, D5, then E5 on the bell
 * (note-block indices 6, 8, 10, 13, 15, 18, 20 and 22). The whole fanfare is {@link #lengthTicks()}
 * ticks, about 1.2 seconds. It is an original phrase, not a cover of any game's.
 *
 * <p>It plays to the players who are in the room when the puzzle is solved: the listeners are taken
 * once, at that moment, and each note goes straight to their connections from the chest. Players
 * outside the room hear nothing at all, and a player who comes into the room after the solve hears
 * nothing either, because the fanfare has already chosen who it is for. It plays once, when the
 * chest's lock is released - a replay never happens, because an opened puzzle chest is not locked
 * again - and never on a click that the mechanism still refuses.
 *
 * <p>The pending fanfares are ticked by the loaders' server tick hooks ({@link #tick}, {@link
 * #clear}).
 */
public final class PuzzleSolveFanfare {
    /**
     * One note of the fanfare: a vanilla note-block instrument and a note-block pitch index (0-24).
     */
    private record Note(NoteBlockInstrument instrument, int note) {}

    /**
     * The fanfare, in order. The last note rings on the pling instead of chirping on the bit, so
     * the phrase ends on a bell the way a found secret does.
     */
    private static final List<Note> NOTES =
            List.of(
                    new Note(NoteBlockInstrument.BIT, 6),
                    new Note(NoteBlockInstrument.BIT, 8),
                    new Note(NoteBlockInstrument.BIT, 10),
                    new Note(NoteBlockInstrument.BIT, 13),
                    new Note(NoteBlockInstrument.BIT, 15),
                    new Note(NoteBlockInstrument.BIT, 18),
                    new Note(NoteBlockInstrument.BIT, 20),
                    new Note(NoteBlockInstrument.PLING, 22));

    /**
     * Ticks between two notes: three ticks is a sixteenth of a second's run, as a found-secret
     * flourish goes.
     */
    public static final int TICKS_PER_NOTE = 3;

    /** Fanfares still to finish, in the order they started. */
    private static final List<Pending> PENDING = new ArrayList<>();

    private PuzzleSolveFanfare() {}

    /** How long the whole fanfare lasts, in ticks. */
    public static int lengthTicks() {
        return NOTES.size() * TICKS_PER_NOTE;
    }

    /**
     * Starts the fanfare for the players inside {@code room}, sounding from {@code origin} (the
     * room's reward chest). Every player in the room at a note's tick hears that note; nobody
     * outside does.
     */
    public static void play(ServerLevel level, BoundingBox room, BlockPos origin) {
        List<ServerPlayer> listeners = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (room.isInside(player.blockPosition())) {
                listeners.add(player);
            }
        }
        if (listeners.isEmpty()) {
            return;
        }
        PENDING.add(new Pending(level, listeners, Vec3.atCenterOf(origin)));
    }

    /**
     * Plays the notes that are due this tick. Called from the loaders' end-of-server-tick hooks.
     */
    public static void tick(MinecraftServer server) {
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
            if (fanfare.age % TICKS_PER_NOTE == 0) {
                fanfare.play(NOTES.get(fanfare.age / TICKS_PER_NOTE));
            }
            fanfare.age++;
        }
    }

    /** Drops every unfinished fanfare; a stopping server sends no more notes. */
    public static void clear() {
        PENDING.clear();
    }

    /** A fanfare being played out, note by note, over its {@link #lengthTicks()} ticks. */
    private static final class Pending {
        private final ServerLevel level;

        /** The players who were in the room at the solve; the fanfare is for them alone. */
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
