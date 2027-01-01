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

public final class PuzzleSolveFanfare {
    public static final int HEARING_RADIUS = 12;

    private static final @NotNull NoteBlockInstrument CHIP = NoteBlockInstrument.BIT;

    private static final @NotNull NoteBlockInstrument BELL = NoteBlockInstrument.PLING;

    private record Note(@NotNull NoteBlockInstrument instrument, int note) {}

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

    public static final int TICKS_PER_NOTE = 3;

    private static final @NotNull List<Pending> PENDING = new ArrayList<>();

    private PuzzleSolveFanfare() {}

    public static int lengthTicks() {
        return NOTES.size() * TICKS_PER_NOTE;
    }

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

    public static void clear() {
        PENDING.clear();
        PuzzleSolveWatcher.clear();
    }

    private static final class Pending {
        private final @NotNull ServerLevel level;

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
