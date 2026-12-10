package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.github.brainage04.procedural_dungeon.worldgen.processor.ThemeShapeReplacementUtil.EnumShape;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ThemeShapeReplacementProcessor implements StructureProcessor {
    private static final @NotNull String UNKNOWN_BLOCK_ERROR =
            "Unknown theme shape replacement block: ";
    private static final @NotNull Map<Block, EnumShape> INPUT_SHAPES =
            ThemeShapeReplacementUtil.baseInputShapes();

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
                    ThemeShapeReplacementUtil.replace(
                            shape,
                            state,
                            this.fallbackState,
                            this.stairsState,
                            this.slabState,
                            this.wallState);

            return new StructureTemplate.StructureBlockInfo(
                    currentBlockInfo.pos(), replacement, currentBlockInfo.nbt());
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:theme_shape_replacements", System.nanoTime() - start);
            }
        }
    }

    private static @NotNull BlockState defaultState(final @NotNull Identifier id) {
        return ThemeShapeReplacementUtil.defaultState(id, UNKNOWN_BLOCK_ERROR);
    }

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}
