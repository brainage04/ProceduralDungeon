package com.github.brainage04.procedural_dungeon.worldgen.structure;

import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ModStructureTypes {
    public static final @NotNull String STAGED_DUNGEON_MARKER_NAME = "staged_dungeon_marker";
    public static final @NotNull String STAGED_DUNGEON_BOUNDS_NAME = "staged_dungeon_bounds";

    public static @Nullable StructureType<StagedDungeonStructure> stagedDungeon;
    public static @Nullable StructurePieceType stagedDungeonMarker;
    public static @Nullable StructurePieceType stagedDungeonBounds;

    private ModStructureTypes() {}

    /**
     * Registers the structure type and both piece types; {@code pieceRegistrar} returns the
     * registered piece type.
     */
    public static void registerAll(
            final @NotNull BiConsumer<String, StructureType<StagedDungeonStructure>>
                            structureRegistrar,
            final @NotNull IPieceRegistrar pieceRegistrar) {
        structureRegistrar.accept("staged_dungeon", () -> StagedDungeonStructure.CODEC);
        setStagedDungeonMarker(
                pieceRegistrar.register(STAGED_DUNGEON_MARKER_NAME, StagedDungeonMarkerPiece::new));
        setStagedDungeonBounds(
                pieceRegistrar.register(STAGED_DUNGEON_BOUNDS_NAME, StagedDungeonBoundsPiece::new));
    }

    public static void setStagedDungeon(final @NotNull StructureType<StagedDungeonStructure> type) {
        stagedDungeon = Objects.requireNonNull(type);
    }

    public static void setStagedDungeonMarker(final @NotNull StructurePieceType type) {
        stagedDungeonMarker = Objects.requireNonNull(type);
    }

    public static void setStagedDungeonBounds(final @NotNull StructurePieceType type) {
        stagedDungeonBounds = Objects.requireNonNull(type);
    }

    @FunctionalInterface
    public interface IPieceRegistrar {
        @NotNull
        StructurePieceType register(@NotNull String name, @NotNull StructurePieceType type);
    }
}
