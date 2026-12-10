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

/**
 * Puzzle rooms: optional dead-end rooms whose reward chest holds vanilla rarities found nowhere
 * else in a dungeon. Each puzzle is solved with vanilla mechanics and checked by redstone built
 * into the room. The mechanism ends in a repeater that powers the block under the reward chest; the
 * chest stays locked until that repeater is powered, so breaking walls or wiring a torch next to
 * the chest does not open it.
 *
 * <p>Pieces are placed without block updates, so {@link #finishPlacement} settles the room's
 * redstone afterwards.
 */
public enum DungeonPuzzleRooms {
    ;

    public static final @NotNull String LOOT_TABLE = "puzzle_room";

    /**
     * Data marker for an item frame holding an arrow at the given rotation, hanging on the block to
     * the marker's south (in template coordinates), e.g. {@code procedural_dungeon:puzzle_frame/3}.
     */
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

        /** The room's template at the first tier, the one every earlier dungeon pin used. */
        public @NotNull Identifier template() {
            return this.template(1);
        }

        /**
         * The room's template at {@code tier} (1-{@value #TIERS}): the first tier keeps the plain
         * name, and every later tier has its own template under {@code <id>/tier_<tier>}. A puzzle
         * room's controls and its clue grow with the tier, so a floor-1 room and a floor-5 room are
         * different rooms rather than one room offered everywhere.
         */
        public @NotNull Identifier template(final int tier) {
            if (tier < 1 || tier > TIERS) {
                throw new IllegalArgumentException("Puzzle tier must be 1-" + TIERS + ": " + tier);
            }
            return ProceduralDungeon.of(this.templatePath(tier));
        }

        /** The path of this room's template at {@code tier}, without the namespace. */
        public @NotNull String templatePath(final int tier) {
            final String family = "dungeon/hallway/room/puzzle/" + this.id;
            return tier == 1 ? family : family + "/tier_" + tier;
        }

        /** The room name used for theme room weights. */
        public @NotNull String roomName() {
            return "puzzle_" + this.id;
        }
    }

    /** How many tiers of each puzzle room exist. */
    public static final int TIERS = 5;

    /**
     * The button every machine room carries as its submit control. It is distinct from the crafter
     * room's own stone button, so placement can find it by its block alone, and it is not a wooden
     * button, which an arrow would press.
     */
    public static final @NotNull Block SUBMIT_BUTTON = Blocks.POLISHED_BLACKSTONE_BUTTON;

    /** The tier of {@code template}, or 0 when it is not a puzzle room. */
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

    /** Whether {@code template} is a puzzle room at any tier. */
    public static boolean isPuzzle(final @NotNull Identifier template) {
        return tierOf(template) > 0;
    }

    /**
     * Hangs the arrow frame of a {@link #FRAME_MARKER} marker at {@code pos} in a piece placed with
     * {@code rotation}.
     *
     * @return the frame, already added to the level
     */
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

    /**
     * Settles the redstone of a freshly placed puzzle room inside {@code box}, locks its reward
     * chest and protects the room until the puzzle is solved.
     */
    public static void finishPlacement(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        finishPlacement(level, box, 0, "");
    }

    /**
     * Settles a freshly placed puzzle room of dungeon {@code tier} from {@code theme} (a theme id
     * such as {@code sculk}), locks its chest and records what its wrong-answer control needs. A
     * room recorded with tier 0 or a theme that names no dungeon theme never sends a wave.
     */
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
                // Water and lava placed without updates stay still until something ticks them.
                level.scheduleTick(
                        pos.immutable(),
                        state.getFluidState().getType(),
                        state.getFluidState().getType().getTickDelay(level));
            }
            if (state.is(SUBMIT_BUTTON)) {
                // The submit button is a redstone component too, so it must be recognised before
                // the general component scan below.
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

        // Dust is saved without connections; shape it from its neighbours first, then let every
        // component read its
        // inputs. Torches and repeaters that change schedule ticks, so the circuit settles over the
        // next few ticks.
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
                // The mechanism and its walls must not be mined while the chest is shut.
                DungeonLockManager.protectPuzzleRoom(level, box, chest, tier, theme, submit);
            }
        }
    }

    /** Whether the mechanism under the puzzle chest at {@code chest} is powered. */
    public static boolean isSolved(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        return isSolved(level, chest, true);
    }

    /**
     * Whether the mechanism under the puzzle chest at {@code chest} is powered, reading only the
     * chunks that are already loaded: a mechanism cell in an unloaded chunk reads as unsolved
     * instead of loading that chunk. For a caller that runs every tick, where a loading read of a
     * cell across a chunk edge would hold that chunk loaded for ever. Must run on the server
     * thread, as {@code ServerChunkCache.getChunkNow} answers null off it.
     */
    public static boolean isSolvedIfLoaded(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        return mechanismSolved(level, chest).orElse(false);
    }

    /**
     * Whether the mechanism under the puzzle chest at {@code chest} is powered, or empty when a
     * cell the mechanism read touches lies in a chunk that is not loaded. Loads nothing ({@link
     * #isSolvedIfLoaded}). A caller that judges an answer must tell "not solved" from "not known":
     * reading an unloaded mechanism as unsolved would fail a right answer.
     */
    public static @NotNull Optional<Boolean> mechanismSolved(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest) {
        final BlockPos signal = chest.below();
        for (final Direction direction : Direction.Plane.HORIZONTAL) {
            final BlockPos pos = signal.relative(direction);
            final Optional<BlockState> state = blockState(level, pos, false);
            if (state.isEmpty()) {
                return Optional.empty();
            }
            // A repeater's facing points at its input, so it outputs into the block on the opposite
            // side.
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

    /**
     * The block state at {@code pos}, or empty when {@code load} is false and the block's chunk is
     * not loaded. {@code Level.getBlockState} loads the chunk it reads ({@code
     * LevelReader.getChunk(x, z, FULL, true)}, LevelReader.java:128), which adds vanilla's one-tick
     * {@code TicketType.UNKNOWN} (ServerChunkCache.java:235); {@code getChunkNow} returns the
     * loaded chunk or null and adds no ticket (ServerChunkCache.java:175).
     */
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

    /** The repeater that outputs into the block under {@code chest}. */
    private static @NotNull Optional<BlockPos> mechanismRepeater(
            final @NotNull ServerLevel level, final @NotNull BlockPos chest, final boolean load) {
        final BlockPos signal = chest.below();
        for (final Direction direction : Direction.Plane.HORIZONTAL) {
            final BlockPos pos = signal.relative(direction);
            final Optional<BlockState> state = blockState(level, pos, load);
            if (state.isEmpty()) {
                // An unloaded cell cannot be the repeater, and reading it would load its chunk.
                continue;
            }
            // A repeater's facing points at its input, so it outputs into the block on the opposite
            // side.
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
