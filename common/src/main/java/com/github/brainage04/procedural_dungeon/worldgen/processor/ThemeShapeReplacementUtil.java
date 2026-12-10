package com.github.brainage04.procedural_dungeon.worldgen.processor;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.WallSide;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

enum ThemeShapeReplacementUtil {
    ;

    static @NotNull Map<Block, EnumShape> baseInputShapes() {
        return Collections.unmodifiableMap(mutableBaseInputShapes());
    }

    static @NotNull Map<Block, EnumShape> fusedInputShapes() {
        final IdentityHashMap<Block, EnumShape> shapes = mutableBaseInputShapes();
        shapes.put(Blocks.DEEPSLATE_BRICK_STAIRS, EnumShape.STAIR);
        shapes.put(Blocks.DEEPSLATE_TILE_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.COBBLED_DEEPSLATE_WALL, EnumShape.WALL);
        return Collections.unmodifiableMap(shapes);
    }

    private static @NotNull IdentityHashMap<Block, EnumShape> mutableBaseInputShapes() {
        final IdentityHashMap<Block, EnumShape> shapes = new IdentityHashMap<>();
        shapes.put(Blocks.COBBLESTONE_STAIRS, EnumShape.STAIR);
        shapes.put(Blocks.STONE_BRICK_STAIRS, EnumShape.STAIR);
        shapes.put(Blocks.MOSSY_STONE_BRICK_STAIRS, EnumShape.STAIR);
        shapes.put(Blocks.COBBLESTONE_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.STONE_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.STONE_BRICK_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.MOSSY_STONE_BRICK_SLAB, EnumShape.SLAB);
        shapes.put(Blocks.COBBLESTONE_WALL, EnumShape.WALL);
        shapes.put(Blocks.MOSSY_STONE_BRICK_WALL, EnumShape.WALL);
        return shapes;
    }

    static @NotNull BlockState defaultState(
            final @NotNull Identifier id, final @NotNull String errorPrefix) {
        return block(id, errorPrefix).defaultBlockState();
    }

    static @NotNull Block block(final @NotNull Identifier id, final @NotNull String errorPrefix) {
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            throw new IllegalArgumentException(errorPrefix + id);
        }
        return BuiltInRegistries.BLOCK.getValue(id);
    }

    static @NotNull BlockState replace(
            final @NotNull EnumShape shape,
            final @NotNull BlockState input,
            final @NotNull BlockState fallbackState,
            final @Nullable BlockState stairsState,
            final @Nullable BlockState slabState,
            final @Nullable BlockState wallState) {
        return switch (shape) {
            case STAIR ->
                    stairsState == null ? fallbackState : copyStairProperties(input, stairsState);
            case SLAB -> slabState == null ? fallbackState : copySlabProperties(input, slabState);
            case WALL -> wallState == null ? fallbackState : copyWallProperties(input, wallState);
        };
    }

    private static @NotNull BlockState copyStairProperties(
            final @NotNull BlockState input, final @NotNull BlockState output) {
        BlockState result = copyProperty(input, output, StairBlock.FACING);
        result = copyProperty(input, result, StairBlock.HALF);
        result = copyProperty(input, result, StairBlock.SHAPE);
        return copyProperty(input, result, StairBlock.WATERLOGGED);
    }

    private static @NotNull BlockState copySlabProperties(
            final @NotNull BlockState input, final @NotNull BlockState output) {
        final BlockState result = copyProperty(input, output, SlabBlock.TYPE);
        return copyProperty(input, result, SlabBlock.WATERLOGGED);
    }

    private static @NotNull BlockState copyWallProperties(
            final @NotNull BlockState input, final @NotNull BlockState output) {
        BlockState result = copyWallSide(input, output, Direction.NORTH);
        result = copyWallSide(input, result, Direction.EAST);
        result = copyWallSide(input, result, Direction.SOUTH);
        result = copyWallSide(input, result, Direction.WEST);
        result = copyProperty(input, result, WallBlock.UP);
        result = copyProperty(input, result, WallBlock.WATERLOGGED);
        return copyProperty(input, result, CrossCollisionBlock.WATERLOGGED);
    }

    private static @NotNull BlockState copyWallSide(
            final @NotNull BlockState input,
            final @NotNull BlockState output,
            final @NotNull Direction direction) {
        final WallSide side = input.getValue(WallBlock.PROPERTY_BY_DIRECTION.get(direction));

        if (output.hasProperty(WallBlock.PROPERTY_BY_DIRECTION.get(direction))) {
            return output.setValue(WallBlock.PROPERTY_BY_DIRECTION.get(direction), side);
        }

        if (output.hasProperty(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction))) {
            return output.setValue(
                    CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction),
                    side != WallSide.NONE);
        }

        return output;
    }

    private static <T extends Comparable<T>> @NotNull BlockState copyProperty(
            final @NotNull BlockState input,
            final @NotNull BlockState output,
            final @NotNull Property<T> property) {
        if (input.hasProperty(property) && output.hasProperty(property)) {
            return output.setValue(property, input.getValue(property));
        }

        return output;
    }

    enum EnumShape {
        STAIR,
        SLAB,
        WALL
    }
}
