package com.github.brainage04.procedural_dungeon.datagen.structure;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import com.github.brainage04.procedural_dungeon.worldgen.structure.BakedThemeStructures;
import com.google.common.hash.Hashing;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;

public class BakedThemeStructureProvider implements DataProvider {
    private final PackOutput.PathProvider structureResolver;

    public BakedThemeStructureProvider(FabricPackOutput output) {
        this.structureResolver = output.createPathProvider(PackOutput.Target.DATA_PACK, "structure");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput writer) {
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            for (String structure : BakedThemeStructures.BASE_STRUCTURES) {
                futures.add(CompletableFuture.runAsync(() -> saveBaked(writer, theme, structure)));
            }
        }

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private void saveBaked(CachedOutput writer, DungeonTheme theme, String structure) {
        try {
            CompoundTag source = readSource(structure);
            CompoundTag baked = bakeThemeShapes(source, theme);
            byte[] bytes = writeCompressed(baked);
            writer.writeIfNeeded(
                    structureResolver.file(BakedThemeStructures.bakedId(theme, structure), "nbt"),
                    bytes,
                    Hashing.sha1().hashBytes(bytes)
            );
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write baked theme structure: " + structure + " for " + theme.getSerializedName(), e);
        }
    }

    private static CompoundTag readSource(String structure) throws IOException {
        String resource = "data/procedural_dungeon/structure/%s.nbt".formatted(structure);
        InputStream input = BakedThemeStructureProvider.class.getClassLoader().getResourceAsStream(resource);
        if (input == null) {
            throw new IOException("Missing source structure resource: " + resource);
        }

        try (input) {
            return NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
        }
    }

    private static byte[] writeCompressed(CompoundTag tag) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, output);
        return output.toByteArray();
    }

    private static CompoundTag bakeThemeShapes(CompoundTag source, DungeonTheme theme) {
        CompoundTag baked = source.copy();
        ListTag palette = baked.getListOrEmpty("palette");
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag stateTag = palette.getCompoundOrEmpty(i);
            BlockState state = decodeState(stateTag);
            BlockState replacement = replaceShape(state, theme);
            if (replacement != state) {
                palette.set(i, encodeState(replacement));
            }
        }
        return baked;
    }

    private static BlockState replaceShape(BlockState state, DungeonTheme theme) {
        Block block = state.getBlock();
        DungeonTheme.ShapeReplacementSpec replacements = theme.shapeReplacements;

        if (isStairInput(block)) {
            return optionalState(replacements.stairs())
                    .map(output -> copyStairProperties(state, output))
                    .orElseGet(() -> defaultState(replacements.fallback()));
        }
        if (isSlabInput(block)) {
            return optionalState(replacements.slab())
                    .map(output -> copySlabProperties(state, output))
                    .orElseGet(() -> defaultState(replacements.fallback()));
        }
        if (isWallInput(block)) {
            return optionalState(replacements.wall())
                    .map(output -> copyWallProperties(state, output))
                    .orElseGet(() -> defaultState(replacements.fallback()));
        }

        return state;
    }

    private static Optional<BlockState> optionalState(String id) {
        return id == null ? Optional.empty() : Optional.of(defaultState(id));
    }

    private static BlockState defaultState(String id) {
        Identifier identifier = Identifier.parse(id);
        if (!BuiltInRegistries.BLOCK.containsKey(identifier)) {
            throw new IllegalArgumentException("Unknown theme shape replacement block: " + id);
        }
        return BuiltInRegistries.BLOCK.getValue(identifier).defaultBlockState();
    }

    private static BlockState decodeState(CompoundTag tag) {
        return BlockState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow(IllegalStateException::new);
    }

    private static CompoundTag encodeState(BlockState state) {
        Tag encoded = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow(IllegalStateException::new);
        if (encoded instanceof CompoundTag compound) {
            return compound;
        }
        throw new IllegalStateException("Encoded block state was not a compound tag: " + state);
    }

    private static boolean isStairInput(Block block) {
        return block == Blocks.COBBLESTONE_STAIRS
                || block == Blocks.STONE_BRICK_STAIRS
                || block == Blocks.MOSSY_STONE_BRICK_STAIRS;
    }

    private static boolean isSlabInput(Block block) {
        return block == Blocks.COBBLESTONE_SLAB
                || block == Blocks.STONE_SLAB
                || block == Blocks.STONE_BRICK_SLAB
                || block == Blocks.MOSSY_STONE_BRICK_SLAB;
    }

    private static boolean isWallInput(Block block) {
        return block == Blocks.COBBLESTONE_WALL
                || block == Blocks.MOSSY_STONE_BRICK_WALL;
    }

    private static BlockState copyStairProperties(BlockState input, BlockState output) {
        output = copyProperty(input, output, StairBlock.FACING);
        output = copyProperty(input, output, StairBlock.HALF);
        output = copyProperty(input, output, StairBlock.SHAPE);
        return copyProperty(input, output, StairBlock.WATERLOGGED);
    }

    private static BlockState copySlabProperties(BlockState input, BlockState output) {
        output = copyProperty(input, output, SlabBlock.TYPE);
        return copyProperty(input, output, SlabBlock.WATERLOGGED);
    }

    private static BlockState copyWallProperties(BlockState input, BlockState output) {
        output = copyWallSide(input, output, Direction.NORTH);
        output = copyWallSide(input, output, Direction.EAST);
        output = copyWallSide(input, output, Direction.SOUTH);
        output = copyWallSide(input, output, Direction.WEST);
        output = copyProperty(input, output, WallBlock.UP);
        output = copyProperty(input, output, WallBlock.WATERLOGGED);
        return copyProperty(input, output, CrossCollisionBlock.WATERLOGGED);
    }

    private static BlockState copyWallSide(BlockState input, BlockState output, Direction direction) {
        WallSide side = input.getValue(WallBlock.PROPERTY_BY_DIRECTION.get(direction));

        if (output.hasProperty(WallBlock.PROPERTY_BY_DIRECTION.get(direction))) {
            return output.setValue(WallBlock.PROPERTY_BY_DIRECTION.get(direction), side);
        }

        if (output.hasProperty(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction))) {
            return output.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction), side != WallSide.NONE);
        }

        return output;
    }

    private static <T extends Comparable<T>> BlockState copyProperty(
            BlockState input,
            BlockState output,
            net.minecraft.world.level.block.state.properties.Property<T> property
    ) {
        if (input.hasProperty(property) && output.hasProperty(property)) {
            return output.setValue(property, input.getValue(property));
        }

        return output;
    }

    @Override
    public String getName() {
        return "Procedural Dungeon Baked Theme Structures";
    }
}
