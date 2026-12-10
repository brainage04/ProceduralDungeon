package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TargetBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.NotNull;

public enum DungeonPuzzleRooms {
    ;

    public static final @NotNull String LOOT_TABLE = "puzzle_room";

    public static final @NotNull String FRAME_MARKER = ProceduralDungeon.MOD_ID + ":puzzle_frame/";

    public enum EnumPuzzle {
        FRAMES("frames"),
        BOOKSHELVES("bookshelves"),
        TARGETS("targets"),
        CHORD("chord"),
        SLUICE("sluice"),
        CRAFTER("crafter"),
        STEALTH("stealth"),
        PARKOUR("parkour");

        private final @NotNull String id;

        EnumPuzzle(final @NotNull String id) {
            this.id = id;
        }

        public @NotNull Identifier template() {
            return this.template(1);
        }

        public @NotNull Identifier template(final int tier) {
            if (tier < 1 || tier > TIERS) {
                throw new IllegalArgumentException("Puzzle tier must be 1-" + TIERS + ": " + tier);
            }
            return ProceduralDungeon.of(this.templatePath(tier));
        }

        public @NotNull String templatePath(final int tier) {
            final String family = "dungeon/hallway/room/puzzle/" + this.id;
            return tier == 1 ? family : family + "/tier_" + tier;
        }

        public @NotNull String roomName() {
            return "puzzle_" + this.id;
        }
    }

    public static final int TIERS = 5;

    public static final @NotNull Block SUBMIT_BUTTON = Blocks.POLISHED_BLACKSTONE_BUTTON;

    public static int tierOf(final @NotNull Identifier template) {
        final String path = template.getPath();
        for (final EnumPuzzle puzzle : EnumPuzzle.values()) {
            for (int tier = 1; tier <= TIERS; tier++) {
                if (puzzle.templatePath(tier).equals(path)) {
                    return tier;
                }
            }
        }
        return 0;
    }

    public static boolean isPuzzle(final @NotNull Identifier template) {
        return tierOf(template) > 0;
    }

    public static @NotNull ItemFrame hangFrame(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull String metadata) {
        final int itemRotation = Integer.parseInt(metadata.substring(FRAME_MARKER.length()));
        level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        final ItemFrame frame = new ItemFrame(level, pos, rotation.rotate(Direction.NORTH));
        frame.setItem(new ItemStack(Items.ARROW), false);
        frame.setRotation(itemRotation);
        level.addFreshEntity(frame);
        return frame;
    }

    public static void finishPlacement(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        finishPlacement(level, box, 0, "");
    }

    public static void finishPlacement(
            final @NotNull ServerLevel level,
            final @NotNull BoundingBox box,
            final int tier,
            final @NotNull String theme) {
        final List<BlockPos> components = new ArrayList<>();
        final List<BlockPos> chests = new ArrayList<>();
        BlockPos submit = null;
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            final BlockState state = level.getBlockState(pos);
            if (state.getFluidState().isSource()) {
                level.scheduleTick(
                        pos.immutable(),
                        state.getFluidState().getType(),
                        state.getFluidState().getType().getTickDelay(level));
            }
            if (state.is(SUBMIT_BUTTON)) {
                if (submit == null) {
                    submit = pos.immutable();
                }
                components.add(pos.immutable());
            } else if (isRedstone(state)) {
                components.add(pos.immutable());
            } else if (state.getBlock() instanceof ChestBlock) {
                chests.add(pos.immutable());
            }
        }

        for (final BlockPos pos : components) {
            final BlockState state = level.getBlockState(pos);
            final BlockState shaped = Block.updateFromNeighbourShapes(state, level, pos);
            if (shaped != state) {
                level.setBlock(pos, shaped, Block.UPDATE_CLIENTS);
            }
        }
        for (final BlockPos pos : components) {
            level.neighborChanged(pos, level.getBlockState(pos).getBlock(), null);
        }

        for (final BlockPos chest : chests) {
            if (isPuzzleChest(level, chest) && mechanismRepeater(level, chest, true).isPresent()) {
                DungeonLockManager.lockPuzzleChest(level, chest);
                DungeonLockManager.protectPuzzleRoom(level, box, chest, tier, theme, submit);
            }
        }
    }

    public static boolean isSolved(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        return isSolved(level, chest, true);
    }

    public static boolean isSolvedIfLoaded(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        return mechanismSolved(level, chest).orElse(false);
    }

    public static @NotNull Optional<Boolean> mechanismSolved(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        final BlockPos signal = chest.below();
        for (final Direction direction : Direction.Plane.HORIZONTAL) {
            final BlockPos pos = signal.relative(direction);
            final Optional<BlockState> state = blockState(level, pos, false);
            if (state.isEmpty()) {
                return Optional.empty();
            }
            if (state.get().is(Blocks.REPEATER)
                    && state.get().getValue(RepeaterBlock.FACING) == direction) {
                return Optional.of(state.get().getValue(RepeaterBlock.POWERED));
            }
        }
        return Optional.of(false);
    }

    private static boolean isSolved(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest, final boolean load) {
        return mechanismRepeater(level, chest, load)
                .flatMap(pos -> blockState(level, pos, load))
                .map(state -> state.getValue(RepeaterBlock.POWERED))
                .orElse(false);
    }

    private static @NotNull Optional<BlockState> blockState(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos, final boolean load) {
        if (load) {
            return Optional.of(level.getBlockState(pos));
        }
        final LevelChunk chunk =
                level.getChunkSource()
                        .getChunkNow(
                                SectionPos.blockToSectionCoord(pos.getX()),
                                SectionPos.blockToSectionCoord(pos.getZ()));
        return chunk == null ? Optional.empty() : Optional.of(chunk.getBlockState(pos));
    }

    private static @NotNull Optional<BlockPos> mechanismRepeater(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest, final boolean load) {
        final BlockPos signal = chest.below();
        for (final Direction direction : Direction.Plane.HORIZONTAL) {
            final BlockPos pos = signal.relative(direction);
            final Optional<BlockState> state = blockState(level, pos, load);
            if (state.isEmpty()) {
                continue;
            }
            if (state.get().is(Blocks.REPEATER)
                    && state.get().getValue(RepeaterBlock.FACING) == direction) {
                return Optional.of(pos);
            }
        }
        return Optional.empty();
    }

    private static boolean isPuzzleChest(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof RandomizableContainer container)) {
            return false;
        }
        final ResourceKey<LootTable> lootTable = container.getLootTable();
        return lootTable != null
                && lootTable.identifier().getNamespace().equals(ProceduralDungeon.MOD_ID)
                && lootTable.identifier().getPath().startsWith(LOOT_TABLE);
    }

    private static boolean isRedstone(final @NotNull BlockState state) {
        final Block block = state.getBlock();
        return block instanceof RedstoneWireBlock
                || block instanceof DiodeBlock
                || block instanceof RedstoneTorchBlock
                || block instanceof LeverBlock
                || block instanceof ButtonBlock
                || block instanceof BasePressurePlateBlock
                || block instanceof TargetBlock
                || block instanceof CopperBulbBlock
                || block instanceof PistonBaseBlock
                || block instanceof NoteBlock
                || block instanceof CrafterBlock;
    }
}
