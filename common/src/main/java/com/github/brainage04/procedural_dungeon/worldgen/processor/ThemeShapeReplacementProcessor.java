package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ThemeShapeReplacementProcessor implements StructureProcessor {
    private static final @NotNull Map<Block, EnumShape> INPUT_SHAPES = inputShapes();

    public static final @NotNull MapCodec<ThemeShapeReplacementProcessor> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            Identifier.CODEC
                                                    .fieldOf("fallback")
                                                    .forGetter(processor -> processor.fallback),
                                            Identifier.CODEC
                                                    .optionalFieldOf("stairs")
                                                    .forGetter(processor -> processor.stairs),
                                            Identifier.CODEC
                                                    .optionalFieldOf("slab")
                                                    .forGetter(processor -> processor.slab),
                                            Identifier.CODEC
                                                    .optionalFieldOf("wall")
                                                    .forGetter(processor -> processor.wall))
                                    .apply(instance, ThemeShapeReplacementProcessor::new));

    private final @NotNull Identifier fallback;
    private final @NotNull Optional<Identifier> stairs;
    private final @NotNull Optional<Identifier> slab;
    private final @NotNull Optional<Identifier> wall;
    private final @NotNull BlockState fallbackState;
    private final @Nullable BlockState stairsState;
    private final @Nullable BlockState slabState;
    private final @Nullable BlockState wallState;

    public ThemeShapeReplacementProcessor(
            final @NotNull Identifier fallback,
            final @NotNull Optional<Identifier> stairs,
            final @NotNull Optional<Identifier> slab,
            final @NotNull Optional<Identifier> wall) {
        this.fallback = fallback;
        this.stairs = stairs;
        this.slab = slab;
        this.wall = wall;
        this.fallbackState = defaultState(fallback);
        this.stairsState = stairs.map(ThemeShapeReplacementProcessor::defaultState).orElse(null);
        this.slabState = slab.map(ThemeShapeReplacementProcessor::defaultState).orElse(null);
        this.wallState = wall.map(ThemeShapeReplacementProcessor::defaultState).orElse(null);
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(
            final @NotNull LevelReader world,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull BlockPos originalBlockPos,
            final StructureTemplate.@NotNull StructureBlockInfo currentBlockInfo,
            final @NotNull StructurePlaceSettings data) {
        final long start = DungeonGenerationProfiler.start();
        try {
            final BlockState state = currentBlockInfo.state();
            final EnumShape shape = INPUT_SHAPES.get(state.getBlock());
            if (shape == null) {
                return currentBlockInfo;
            }

            final BlockState replacement =
                    switch (shape) {
                        case STAIR -> this.replaceStairs(state);
                        case SLAB -> this.replaceSlab(state);
                        case WALL -> this.replaceWall(state);
                    };

            return new StructureTemplate.StructureBlockInfo(
                    currentBlockInfo.pos(), replacement, currentBlockInfo.nbt());
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:theme_shape_replacements", System.nanoTime() - start);
            }
        }
    }

    private @NotNull BlockState replaceStairs(final @NotNull BlockState input) {
        return this.stairsState == null
                ? this.fallbackState
                : copyStairProperties(input, this.stairsState);
    }

    private @NotNull BlockState replaceSlab(final @NotNull BlockState input) {
        return this.slabState == null
                ? this.fallbackState
                : copySlabProperties(input, this.slabState);
    }

    private @NotNull BlockState replaceWall(final @NotNull BlockState input) {
        return this.wallState == null
                ? this.fallbackState
                : copyWallProperties(input, this.wallState);
    }

    private static @NotNull Map<Block, EnumShape> inputShapes() {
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
        return Collections.unmodifiableMap(shapes);
    }

    private static @NotNull BlockState defaultState(final @NotNull Identifier id) {
        return block(id).defaultBlockState();
    }

    private static @NotNull Block block(final @NotNull Identifier id) {
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            throw new IllegalArgumentException("Unknown theme shape replacement block: " + id);
        }
        return BuiltInRegistries.BLOCK.getValue(id);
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

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }

    private enum EnumShape {
        STAIR,
        SLAB,
        WALL
    }
}
