package com.github.brainage04.procedural_dungeon.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockSaveData;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class DungeonLocksCommand {
    private static final @NotNull String REVEAL_MARKER_TAG = "procedural_dungeon.lock_reveal";
    private static final long REVEAL_DURATION_SECONDS = 30L;
    private static final long REVEAL_TICKS =
            REVEAL_DURATION_SECONDS * SharedConstants.TICKS_PER_SECOND;
    private static final int DEFAULT_LIST_LIMIT = 10;
    private static final int MAX_LIST_LIMIT = 100;
    private static final int DEFAULT_REVEAL_RADIUS = 128;
    private static final int MAX_REVEAL_RADIUS = 512;
    private static final float MARKER_SCALE = 0.94F;
    private static final float MARKER_INSET = (1.0F - MARKER_SCALE) * 0.5F;
    private static final @NotNull List<RevealMarker> REVEAL_MARKERS = new ArrayList<>();
    private static boolean revealTickRegistered;

    private DungeonLocksCommand() {}

    public static void initialize(final @NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        registerRevealLifecycle();

        dispatcher.register(
                literal("dungeonlocks")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                literal("list")
                                        .executes(
                                                context ->
                                                        list(
                                                                context.getSource(),
                                                                EnumTarget.LOCKED_CHEST,
                                                                DEFAULT_LIST_LIMIT))
                                        .then(
                                                argument(
                                                                "limit",
                                                                IntegerArgumentType.integer(
                                                                        1, MAX_LIST_LIMIT))
                                                        .executes(
                                                                context ->
                                                                        list(
                                                                                context.getSource(),
                                                                                EnumTarget
                                                                                        .LOCKED_CHEST,
                                                                                IntegerArgumentType
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "limit")))))
                        .then(
                                literal("nearest")
                                        .executes(
                                                context ->
                                                        nearest(
                                                                context.getSource(),
                                                                EnumTarget.LOCKED_CHEST)))
                        .then(
                                literal("reveal")
                                        .executes(
                                                context ->
                                                        reveal(
                                                                context.getSource(),
                                                                EnumTarget.LOCKED_CHEST,
                                                                DEFAULT_REVEAL_RADIUS))
                                        .then(
                                                argument(
                                                                "radius",
                                                                IntegerArgumentType.integer(
                                                                        1, MAX_REVEAL_RADIUS))
                                                        .executes(
                                                                context ->
                                                                        reveal(
                                                                                context.getSource(),
                                                                                EnumTarget
                                                                                        .LOCKED_CHEST,
                                                                                IntegerArgumentType
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "radius")))))
                        .then(
                                literal("doors")
                                        .then(
                                                literal("list")
                                                        .executes(
                                                                context ->
                                                                        list(
                                                                                context.getSource(),
                                                                                EnumTarget
                                                                                        .LOCKED_DOOR,
                                                                                DEFAULT_LIST_LIMIT))
                                                        .then(
                                                                argument(
                                                                                "limit",
                                                                                IntegerArgumentType
                                                                                        .integer(
                                                                                                1,
                                                                                                MAX_LIST_LIMIT))
                                                                        .executes(
                                                                                context ->
                                                                                        list(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                EnumTarget
                                                                                                        .LOCKED_DOOR,
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "limit")))))
                                        .then(
                                                literal("nearest")
                                                        .executes(
                                                                context ->
                                                                        nearest(
                                                                                context.getSource(),
                                                                                EnumTarget
                                                                                        .LOCKED_DOOR)))
                                        .then(
                                                literal("reveal")
                                                        .executes(
                                                                context ->
                                                                        reveal(
                                                                                context.getSource(),
                                                                                EnumTarget
                                                                                        .LOCKED_DOOR,
                                                                                DEFAULT_REVEAL_RADIUS))
                                                        .then(
                                                                argument(
                                                                                "radius",
                                                                                IntegerArgumentType
                                                                                        .integer(
                                                                                                1,
                                                                                                MAX_REVEAL_RADIUS))
                                                                        .executes(
                                                                                context ->
                                                                                        reveal(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                EnumTarget
                                                                                                        .LOCKED_DOOR,
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "radius"))))))
                        .then(
                                literal("keys")
                                        .then(
                                                literal("list")
                                                        .executes(
                                                                context ->
                                                                        list(
                                                                                context.getSource(),
                                                                                EnumTarget
                                                                                        .KEY_SOURCE_CHEST,
                                                                                DEFAULT_LIST_LIMIT))
                                                        .then(
                                                                argument(
                                                                                "limit",
                                                                                IntegerArgumentType
                                                                                        .integer(
                                                                                                1,
                                                                                                MAX_LIST_LIMIT))
                                                                        .executes(
                                                                                context ->
                                                                                        list(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                EnumTarget
                                                                                                        .KEY_SOURCE_CHEST,
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "limit")))))
                                        .then(
                                                literal("nearest")
                                                        .executes(
                                                                context ->
                                                                        nearest(
                                                                                context.getSource(),
                                                                                EnumTarget
                                                                                        .KEY_SOURCE_CHEST)))
                                        .then(
                                                literal("reveal")
                                                        .executes(
                                                                context ->
                                                                        reveal(
                                                                                context.getSource(),
                                                                                EnumTarget
                                                                                        .KEY_SOURCE_CHEST,
                                                                                DEFAULT_REVEAL_RADIUS))
                                                        .then(
                                                                argument(
                                                                                "radius",
                                                                                IntegerArgumentType
                                                                                        .integer(
                                                                                                1,
                                                                                                MAX_REVEAL_RADIUS))
                                                                        .executes(
                                                                                context ->
                                                                                        reveal(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                EnumTarget
                                                                                                        .KEY_SOURCE_CHEST,
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "radius")))))));
    }

    private static int list(
            final @NotNull CommandSourceStack source,
            final @NotNull EnumTarget target,
            final int limit) {
        final List<BlockPos> positions =
                sortedPositions(source.getLevel(), source.getPosition(), target);
        final int shown = Math.min(limit, positions.size());
        source.sendSuccess(
                () ->
                        Component.literal(
                                "%s in %s: %d. Showing %d."
                                        .formatted(
                                                target.label(),
                                                source.getLevel().dimension().identifier(),
                                                positions.size(),
                                                shown)),
                false);

        final Vec3 origin = source.getPosition();
        for (int i = 0; i < shown; i++) {
            final int index = i + 1;
            final BlockPos pos = positions.get(i);
            final double distance = Math.sqrt(pos.distToCenterSqr(origin));
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "%d. %d %d %d (%.1f blocks)"
                                            .formatted(
                                                    index,
                                                    pos.getX(),
                                                    pos.getY(),
                                                    pos.getZ(),
                                                    distance)),
                    false);
        }
        return positions.size();
    }

    private static int nearest(
            final @NotNull CommandSourceStack source, final @NotNull EnumTarget target) {
        final BlockPos nearest = nearest(source.getLevel(), source.getPosition(), target);
        if (nearest == null) {
            source.sendFailure(
                    Component.literal(
                            "No %s found in this dimension."
                                    .formatted(target.label().toLowerCase())));
            return 0;
        }

        final double distance = Math.sqrt(nearest.distToCenterSqr(source.getPosition()));
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Nearest %s: %d %d %d (%.1f blocks)"
                                        .formatted(
                                                target.singularLabel(),
                                                nearest.getX(),
                                                nearest.getY(),
                                                nearest.getZ(),
                                                distance)),
                false);
        mark(source.getLevel(), nearest);
        return 1;
    }

    private static int reveal(
            final @NotNull CommandSourceStack source,
            final @NotNull EnumTarget target,
            final int radius) {
        final ServerLevel level = source.getLevel();
        final Vec3 origin = source.getPosition();
        final double maxDistanceSqr = radius * radius;
        int matched = 0;
        int spawned = 0;
        clearTaggedRevealMarkers(level);
        for (final BlockPos pos : positions(level, target)) {
            if (pos.distToCenterSqr(origin) > maxDistanceSqr) {
                continue;
            }
            matched++;
            if (mark(level, pos)) {
                spawned++;
            }
        }

        final int finalMatched = matched;
        final int finalSpawned = spawned;
        source.sendSuccess(
                () ->
                        Component.literal(
                                finalSpawned == finalMatched
                                        ? "Revealed %d %s within %d blocks for 30 seconds."
                                                .formatted(
                                                        finalMatched,
                                                        target.label().toLowerCase(),
                                                        radius)
                                        : "Revealed %d %s within %d blocks for 30 seconds (%d marker(s) spawned in loaded chunks)."
                                                .formatted(
                                                        finalMatched,
                                                        target.label().toLowerCase(),
                                                        radius,
                                                        finalSpawned)),
                false);
        return matched;
    }

    private static @NotNull List<BlockPos> sortedPositions(
            final @NotNull ServerLevel level,
            final @NotNull Vec3 origin,
            final @NotNull EnumTarget target) {
        return positions(level, target).stream()
                .sorted(Comparator.comparingDouble(pos -> pos.distToCenterSqr(origin)))
                .toList();
    }

    private static @Nullable BlockPos nearest(
            final @NotNull ServerLevel level,
            final @NotNull Vec3 origin,
            final @NotNull EnumTarget target) {
        return sortedPositions(level, origin, target).stream().findFirst().orElse(null);
    }

    private static @NotNull List<BlockPos> positions(
            final @NotNull ServerLevel level, final @NotNull EnumTarget target) {
        final DungeonLockSaveData data = level.getDataStorage().get(DungeonLockSaveData.TYPE);
        if (data == null) {
            return List.of();
        }
        final List<Long> positions =
                switch (target) {
                    case LOCKED_CHEST -> data.getLockedChests();
                    case LOCKED_DOOR -> lockedDoorLowerHalves(data);
                    case KEY_SOURCE_CHEST -> data.getKeySourceChests();
                };
        return positions.stream().map(BlockPos::of).toList();
    }

    private static boolean mark(final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        removeExistingMarker(level, pos);

        final Display.BlockDisplay marker =
                new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
        marker.setPos(pos.getX(), pos.getY(), pos.getZ());
        marker.setBlockState(markerBlockState(level, pos));
        marker.setTransformation(
                new Transformation(
                        new Vector3f(MARKER_INSET, MARKER_INSET, MARKER_INSET),
                        new Quaternionf(),
                        new Vector3f(MARKER_SCALE, MARKER_SCALE, MARKER_SCALE),
                        new Quaternionf()));
        marker.setWidth(1.0F);
        marker.setHeight(1.0F);
        marker.noPhysics = true;
        marker.setPermanentlyInvulnerable(true);
        marker.setSilent(true);
        marker.setGlowingTag(true);
        marker.addTag(REVEAL_MARKER_TAG);
        if (level.addFreshEntity(marker)) {
            REVEAL_MARKERS.add(
                    new RevealMarker(level, pos, marker, level.getGameTime() + REVEAL_TICKS));
            return true;
        }
        return false;
    }

    /** Locked doors are stored per block; list each door once, by its lower half. */
    private static @NotNull List<Long> lockedDoorLowerHalves(
            final @NotNull DungeonLockSaveData data) {
        final List<Long> doors = new ArrayList<>();
        for (final EnumDungeonKeyType key : EnumDungeonKeyType.values()) {
            final List<Long> halves = data.getLockedDoors(key);
            final Set<Long> positions = new HashSet<>(halves);
            for (final long pos : halves) {
                if (!positions.contains(BlockPos.of(pos).below().asLong())) {
                    doors.add(pos);
                }
            }
        }
        return doors;
    }

    private static @NotNull BlockState markerBlockState(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock || state.getBlock() instanceof DoorBlock) {
            return state;
        }
        return Blocks.CHEST.defaultBlockState();
    }

    public static void registerRevealLifecycle() {
        revealTickRegistered = true;
    }

    public static void tickRevealMarkers() {
        final Iterator<RevealMarker> iterator = REVEAL_MARKERS.iterator();
        while (iterator.hasNext()) {
            final RevealMarker marker = iterator.next();
            if (!marker.entity().isAlive() || marker.level().getGameTime() >= marker.expiresAt()) {
                marker.entity().discard();
                iterator.remove();
            }
        }
    }

    private static void removeExistingMarker(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final Iterator<RevealMarker> iterator = REVEAL_MARKERS.iterator();
        while (iterator.hasNext()) {
            final RevealMarker marker = iterator.next();
            if (marker.level() == level && marker.pos().equals(pos)) {
                marker.entity().discard();
                iterator.remove();
            }
        }
    }

    public static void clearRevealMarkers() {
        for (final RevealMarker marker : REVEAL_MARKERS) {
            marker.entity().discard();
        }
        REVEAL_MARKERS.clear();
    }

    private static void clearTaggedRevealMarkers(final @NotNull ServerLevel level) {
        final List<Entity> existingMarkers = new ArrayList<>();
        for (final Entity entity : level.getAllEntities()) {
            if (entity.entityTags().contains(REVEAL_MARKER_TAG)) {
                existingMarkers.add(entity);
            }
        }
        for (final Entity entity : existingMarkers) {
            entity.discard();
        }
        REVEAL_MARKERS.removeIf(marker -> marker.level() == level);
    }

    private enum EnumTarget {
        LOCKED_CHEST("Locked chests", "locked chest"),
        LOCKED_DOOR("Locked doors", "locked door"),
        KEY_SOURCE_CHEST("Key chests", "key chest");

        private final @NotNull String label;
        private final @NotNull String singularLabel;

        EnumTarget(final @NotNull String label, final @NotNull String singularLabel) {
            this.label = label;
            this.singularLabel = singularLabel;
        }

        private @NotNull String label() {
            return this.label;
        }

        private @NotNull String singularLabel() {
            return this.singularLabel;
        }
    }

    private record RevealMarker(
            @NotNull ServerLevel level,
            @NotNull BlockPos pos,
            @NotNull Entity entity,
            long expiresAt) {}
}
