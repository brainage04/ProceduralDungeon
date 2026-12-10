package com.github.brainage04.procedural_dungeon.datagen.structure;

import static com.github.brainage04.procedural_dungeon.datagen.structure.StructureBuilder.properties;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms.EnumPuzzle;
import com.github.brainage04.procedural_dungeon.worldgen.structure.SignText;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.redstone.Redstone;
import org.jetbrains.annotations.NotNull;

/**
 * Generates the puzzle room templates. Every room shares one shell (11 x 9 x 17):
 *
 * <ul>
 *   <li>a room (x 1-9, y 2-7, z 1-10) entered through a doorway in the north wall, with its floor
 *       at y 1;
 *   <li>the puzzle wall at z 11, of reinforced deepslate, unbroken, with the reward chest against
 *       it at (9, 2, 10);
 *   <li>a sealed machine (x 1-9, y 1-7, z 12-15) of glass, behind reinforced deepslate, that checks
 *       the puzzle.
 * </ul>
 *
 * The machine is an AND gate over lanes. A lane is the column {@code x} of the machine; its input
 * powers the block at (x, 3, 14) when the lane is satisfied. An "on" lane hangs a torch on that
 * block, so the torch lights while the lane is unsatisfied; an "off" lane feeds its block straight
 * into the gate, so it counts as unsatisfied while powered. The torches and off lanes join on a
 * dust line at y 2, z 15, which powers the block under an output torch; the output torch lights,
 * and the final repeater under the chest powers, only while every lane is satisfied. The chest
 * stands on the room's floor, one block in front of the wall, so that repeater reaches it through
 * the wall's bottom row.
 */
public final class PuzzleRoomStructureProvider implements DataProvider {
    private static final @NotNull String WALL = "minecraft:cobblestone";
    private static final @NotNull String AIR = "minecraft:cave_air";
    private static final @NotNull String FACE = "minecraft:reinforced_deepslate";
    private static final @NotNull String FILLER = "minecraft:glass";
    private static final @NotNull String SUPPORT = "minecraft:smooth_stone";
    private static final @NotNull String DUST = "minecraft:redstone_wire";

    static final int X_SIZE = 11;
    static final int Y_SIZE = 9;
    static final int Z_SIZE = 17;

    private static final int ROOM_MAX_X = 9;
    private static final int ROOM_CENTER_X = 5;
    private static final int ROOM_CEILING_Y = 7;
    private static final int ROOM_BACK_Z = 10;
    private static final int DOORWAY_MIN_X = 4;
    private static final int DOORWAY_MAX_X = 6;
    private static final int DOORWAY_MAX_Y = 4;
    private static final int LANTERN_WEST_X = 3;
    private static final int LANTERN_EAST_X = 7;
    private static final int LANTERN_Z = 5;

    private static final int PUZZLE_WALL_Z = 11;
    private static final int MACHINE_FRONT_Z = 12;
    private static final int MACHINE_MID_Z = 13;
    private static final int LANE_INPUT_Z = 14;
    private static final int MACHINE_BACK_Z = 15;
    private static final int CONTROL_Y = 3;
    private static final int UPPER_CONTROL_Y = 4;
    private static final int SIGN_Y = 5;

    private static final int SUBMIT_CONTROL_Z = 9;
    private static final int CRAFTER_STEP_COUNT = 10;

    private static final int @NotNull [] THREE_LANE_COLUMNS = {2, 5, 8};
    private static final int @NotNull [] CHORD_ANSWERS = {1, 0, 1, 1, 0};
    private static final int @NotNull [] FRAME_START_ROTATIONS = {6, 6, 6};
    private static final int @NotNull [] CHORD_NOTE_PITCHES = {6, 8, 10, 11, 13};

    private static final int FRAME_TARGET_THRESHOLD = 7;
    private static final int SHELF_TARGET_THRESHOLD = 5;
    private static final int BOOK_BARREL_X = 3;
    private static final int BOOK_BARREL_Z = 8;
    private static final int BOOK_BARREL_STACK_SIZE = 4;

    private static final int CHORD_START_X = 3;
    private static final int CHORD_LAST_SILENT_INDEX = 4;

    private static final int SLUICE_CHANNEL_MAX_X = 3;
    private static final int SLUICE_TROUGH_Y = 3;
    private static final int SLUICE_TROUGH_MIN_Z = 3;
    private static final int SLUICE_TROUGH_MAX_Z = 5;
    private static final int SLUICE_FLOOR_CHANNEL_MIN_Z = 6;
    private static final int SLUICE_UPPER_GATE_Z = 4;
    private static final int SLUICE_LOWER_GATE_Z = 9;
    private static final int SLUICE_DRAIN_PISTON_X = 4;
    private static final int SLUICE_DRAIN_Z = 7;

    private static final int CRAFTER_BARREL_X = 3;
    private static final int CRAFTER_BARREL_Z = 9;

    private static final int HAZARD_MAX_Z = 9;
    private static final int STEALTH_SENSOR_MAX_X = 8;
    private static final int STEALTH_SENSOR_MIN_Z = 3;
    private static final int STEALTH_SENSOR_MAX_Z = 7;

    private static final int PARKOUR_PIT_MIN_Z = 3;
    private static final int PARKOUR_FIRST_STONE_Z = 4;
    private static final int PARKOUR_SECOND_STONE_X = 7;
    private static final int PARKOUR_SECOND_STONE_Z = 6;
    private static final int PARKOUR_SLIME_Z = 8;

    /** Slot count of a vanilla barrel ({@code BarrelBlockEntity.java:27,79} in 26.3). */
    private static final int BARREL_SLOT_COUNT = 27;

    /**
     * Fullness multiplier in {@code AbstractContainerMenu.getRedstoneSignalFromContainer} ({@code
     * AbstractContainerMenu.java:781} in 26.3).
     */
    private static final double COMPARATOR_SIGNAL_SPAN = Redstone.SIGNAL_MAX - 1;

    private static final int SIGN_LINE_COUNT =
            net.minecraft.world.level.block.entity.SignText.LINES;

    private final PackOutput.@NotNull PathProvider structureResolver;

    public PuzzleRoomStructureProvider(final @NotNull FabricPackOutput output) {
        this.structureResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "structure");
    }

    @Override
    public @NotNull CompletableFuture<?> run(final @NotNull CachedOutput writer) {
        final List<CompletableFuture<?>> futures = new ArrayList<>();
        for (final EnumPuzzle puzzle : EnumPuzzle.values()) {
            for (int tier = 1; tier <= DungeonPuzzleRooms.TIERS; tier++) {
                final CompoundTag room =
                        tier == 1 ? build(puzzle) : PuzzleRoomTiers.build(puzzle, tier);
                futures.add(
                        StructureBuilder.save(
                                writer,
                                room,
                                this.structureResolver.file(puzzle.template(tier), "nbt")));
            }
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    /**
     * The first tier's rooms, the layouts every earlier dungeon pin had. They print their answer on
     * the room's sign instead of a clue, and they carry the same answer markers as the later tiers
     * so the GameTests can measure them.
     */
    static @NotNull CompoundTag build(final @NotNull EnumPuzzle puzzle) {
        final StructureBuilder builder = shell();
        switch (puzzle) {
            case FRAMES -> frames(builder);
            case BOOKSHELVES -> bookshelves(builder);
            case TARGETS -> targets(builder);
            case CHORD -> chord(builder);
            case SLUICE -> sluice(builder);
            case CRAFTER -> crafter(builder);
            case STEALTH -> stealth(builder);
            case PARKOUR -> parkour(builder);
        }
        if (puzzle != EnumPuzzle.PARKOUR && puzzle != EnumPuzzle.STEALTH) {
            submitControl(builder);
        }
        PuzzleRoomTiers.markers(builder, plan(puzzle));
        return builder.build();
    }

    /**
     * The room's submit control: a blackstone button on the room's west wall, near the back, that
     * asks for the wave of mobs a wrong answer costs, and the sign above it that says so. The
     * button is blackstone because arrows press wooden buttons, and an arrow shot at the targets
     * room must never ask for a wave.
     */
    private static void submitControl(final @NotNull StructureBuilder builder) {
        // The wall behind them is reinforced deepslate, which no theme rewrites: a cobblestone wall
        // turns into sculk, sensors or catalysts in some themes, and a button on a sensor falls
        // off.
        builder.block(0, CONTROL_Y, SUBMIT_CONTROL_Z, FACE);
        builder.block(0, UPPER_CONTROL_Y, SUBMIT_CONTROL_Z, FACE);
        builder.block(
                1,
                CONTROL_Y,
                SUBMIT_CONTROL_Z,
                "minecraft:polished_blackstone_button",
                properties("face", "wall", "facing", "east", "powered", "false"));
        sign(
                builder,
                1,
                UPPER_CONTROL_Y,
                SUBMIT_CONTROL_Z,
                "east",
                "Press to submit",
                "your answer.",
                "A wrong answer",
                "wakes the room.");
    }

    /**
     * The first tier's answer, as the answer markers describe it: every lane needs one interaction
     * except where the room already starts in the answer (the chord's three raised levers).
     */
    static PuzzleRoomTiers.@NotNull Plan plan(final @NotNull EnumPuzzle puzzle) {
        final List<PuzzleRoomTiers.Lane> lanes = new ArrayList<>();
        switch (puzzle) {
            case FRAMES -> {
                for (final int x : THREE_LANE_COLUMNS) {
                    lanes.add(new PuzzleRoomTiers.Lane(x, "frame", 1, 1, false, true));
                }
            }
            case BOOKSHELVES -> {
                for (final int x : THREE_LANE_COLUMNS) {
                    lanes.add(new PuzzleRoomTiers.Lane(x, "shelf", 1, 1, false, true));
                }
            }
            case TARGETS -> {
                for (final int x : THREE_LANE_COLUMNS) {
                    lanes.add(new PuzzleRoomTiers.Lane(x, "target", 1, 1, false, true));
                }
            }
            case CHORD -> {
                for (int i = 0; i < CHORD_ANSWERS.length; i++) {
                    lanes.add(
                            new PuzzleRoomTiers.Lane(
                                    CHORD_START_X + i,
                                    "lever",
                                    CHORD_ANSWERS[i],
                                    CHORD_ANSWERS[i] == 1 ? 0 : 1,
                                    false,
                                    true));
                }
            }
            case SLUICE -> lanes.add(new PuzzleRoomTiers.Lane(2, "water", 1, 2, false, false));
            case CRAFTER ->
                    lanes.add(
                            new PuzzleRoomTiers.Lane(
                                    ROOM_CENTER_X, "craft", 1, CRAFTER_STEP_COUNT, false, false));
            case STEALTH, PARKOUR -> {}
        }
        return new PuzzleRoomTiers.Plan(List.copyOf(lanes), 2, List.of());
    }

    /**
     * Three arrows in frames; each must point straight up (rotation 7, a comparator signal of 8).
     */
    private static void frames(final @NotNull StructureBuilder builder) {
        for (int i = 0; i < THREE_LANE_COLUMNS.length; i++) {
            final int x = THREE_LANE_COLUMNS[i];
            builder.dataMarker(
                    x,
                    CONTROL_Y,
                    ROOM_BACK_Z,
                    DungeonPuzzleRooms.FRAME_MARKER + FRAME_START_ROTATIONS[i]);
            exactSignalLane(builder, x, FRAME_TARGET_THRESHOLD);
            onLane(builder, x);
        }
        andGate(builder);
        sign(builder, ROOM_CENTER_X, SIGN_Y, "Aim every", "arrow at", "the sky.");
    }

    /**
     * Three chiseled bookshelves, each missing its last volume; the last book touched on each must
     * be the bottom-right one (slot 6, the highest comparator signal a shelf gives).
     */
    private static void bookshelves(final @NotNull StructureBuilder builder) {
        for (final int x : THREE_LANE_COLUMNS) {
            final CompoundTag nbt = new CompoundTag();
            final ListTag items = new ListTag();
            for (int slot = 0; slot < ChiseledBookShelfBlockEntity.MAX_BOOKS_IN_STORAGE; slot++) {
                items.add(item(slot, "minecraft:book", 1));
            }
            nbt.put("Items", items);
            nbt.putInt("last_interacted_slot", 0);
            nbt.putString("id", "minecraft:chiseled_bookshelf");
            builder.blockEntity(
                    x,
                    CONTROL_Y,
                    PUZZLE_WALL_Z,
                    "minecraft:chiseled_bookshelf",
                    properties(
                            "facing",
                            "north",
                            "slot_0_occupied",
                            "true",
                            "slot_1_occupied",
                            "true",
                            "slot_2_occupied",
                            "true",
                            "slot_3_occupied",
                            "true",
                            "slot_4_occupied",
                            "true",
                            "slot_5_occupied",
                            "true"),
                    nbt);
            exactSignalLane(builder, x, SHELF_TARGET_THRESHOLD);
            onLane(builder, x);
        }
        andGate(builder);
        barrel(
                builder,
                BOOK_BARREL_X,
                2,
                BOOK_BARREL_Z,
                "minecraft:book",
                BOOK_BARREL_STACK_SIZE,
                ChiseledBookShelfBlockEntity.MAX_BOOKS_IN_STORAGE);
        sign(builder, ROOM_CENTER_X, SIGN_Y, "Every shelf", "ends with its", "last volume.");
    }

    /** A barrel of {@code count} of {@code id} in each of {@code slots} slots, at a room corner. */
    static void barrel(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final @NotNull String id,
            final int count,
            final int slots) {
        final CompoundTag nbt = new CompoundTag();
        final ListTag items = new ListTag();
        for (int slot = 0; slot < slots; slot++) {
            items.add(item(slot, id, count));
        }
        nbt.put("Items", items);
        nbt.putString("id", "minecraft:barrel");
        builder.blockEntity(
                x, y, z, "minecraft:barrel", properties("facing", "up", "open", "false"), nbt);
    }

    /** Three targets, each toggling the copper bulb above it; every bulb must be lit. */
    private static void targets(final @NotNull StructureBuilder builder) {
        for (final int x : THREE_LANE_COLUMNS) {
            builder.block(
                    x, CONTROL_Y, PUZZLE_WALL_Z, "minecraft:target", properties("power", "0"));
            builder.block(
                    x,
                    UPPER_CONTROL_Y,
                    PUZZLE_WALL_Z,
                    "minecraft:waxed_copper_bulb",
                    properties("lit", "false", "powered", "false"));
            comparator(builder, x, UPPER_CONTROL_Y, MACHINE_FRONT_Z, "north", "compare");
            builder.block(x, UPPER_CONTROL_Y, MACHINE_MID_Z, DUST);
            builder.block(x, UPPER_CONTROL_Y, LANE_INPUT_Z, DUST);
            onLane(builder, x);
        }
        andGate(builder);
        sign(builder, ROOM_CENTER_X, SIGN_Y, "Light every", "lamp once.");
    }

    /** Five levers, each ringing a note block; only the first, third and fourth may stay on. */
    private static void chord(final @NotNull StructureBuilder builder) {
        for (int i = 0; i < CHORD_NOTE_PITCHES.length; i++) {
            final int x = CHORD_START_X + i;
            builder.block(
                    x,
                    CONTROL_Y,
                    ROOM_BACK_Z,
                    "minecraft:lever",
                    properties("face", "wall", "facing", "north", "powered", "false"));
            builder.block(x, CONTROL_Y, PUZZLE_WALL_Z, "minecraft:clay");
            builder.block(
                    x,
                    UPPER_CONTROL_Y,
                    PUZZLE_WALL_Z,
                    "minecraft:note_block",
                    properties(
                            "instrument",
                            "flute",
                            "note",
                            Integer.toString(CHORD_NOTE_PITCHES[i]),
                            "powered",
                            "false"));
            repeater(builder, x, CONTROL_Y, MACHINE_FRONT_Z, "north");
            repeater(builder, x, CONTROL_Y, MACHINE_MID_Z, "north");
            if (i == 1 || i == CHORD_LAST_SILENT_INDEX) {
                offLane(builder, x);
            } else {
                onLane(builder, x);
            }
        }
        andGate(builder);
        sign(builder, ROOM_CENTER_X, SIGN_Y, "Silence the", "second and", "the last.");
    }

    /**
     * A stream that must reach and wash away the torch at the end of its channel: both sluice gates
     * open, the drain shut. The levers start on, so every gate is closed and the drain is covered.
     */
    private static void sluice(final @NotNull StructureBuilder builder) {
        // Raised trough (z 1-5, water at y 3) that drops into a floor channel (z 6-10, water at y
        // 2). The channel is
        // smooth stone, which neither decays nor takes a theme's blocks, so no gap can open and
        // divert the stream.
        builder.fill(1, 1, 1, SLUICE_CHANNEL_MAX_X, 1, ROOM_BACK_Z, SUPPORT);
        builder.fill(1, 2, 1, SLUICE_CHANNEL_MAX_X, SLUICE_TROUGH_Y, SLUICE_TROUGH_MAX_Z, SUPPORT);
        builder.block(2, SLUICE_TROUGH_Y, 2, "minecraft:water", properties("level", "0"));
        builder.fill(
                2,
                SLUICE_TROUGH_Y,
                SLUICE_TROUGH_MIN_Z,
                2,
                SLUICE_TROUGH_Y,
                SLUICE_TROUGH_MAX_Z,
                AIR);
        builder.block(2, SLUICE_TROUGH_Y, SLUICE_FLOOR_CHANNEL_MIN_Z, AIR);
        builder.fill(
                1, 2, SLUICE_FLOOR_CHANNEL_MIN_Z, SLUICE_CHANNEL_MAX_X, 2, ROOM_BACK_Z, SUPPORT);
        builder.fill(2, 2, SLUICE_FLOOR_CHANNEL_MIN_Z, 2, 2, ROOM_BACK_Z, AIR);

        gate(builder, SLUICE_CHANNEL_MAX_X, SLUICE_TROUGH_Y, SLUICE_UPPER_GATE_Z);
        gate(builder, SLUICE_CHANNEL_MAX_X, 2, SLUICE_LOWER_GATE_Z);
        // The drain: a gap in the channel wall over a pit, covered by the head of a piston.
        builder.block(SLUICE_CHANNEL_MAX_X, 1, SLUICE_DRAIN_Z, AIR);
        gate(builder, SLUICE_DRAIN_PISTON_X, 2, SLUICE_DRAIN_Z);

        // The torch at the channel end powers the face block above it while it stands. It stands in
        // a one-block recess
        // in the puzzle wall, which the stream washes into; the wall block behind it keeps the
        // machine hidden, so only
        // the torch - the room's own indicator - shows through the recess.
        builder.block(2, 2, MACHINE_FRONT_Z, FACE);
        builder.block(2, 2, PUZZLE_WALL_Z, "minecraft:redstone_torch", properties("lit", "true"));
        repeater(builder, 2, CONTROL_Y, MACHINE_FRONT_Z, "north");
        repeater(builder, 2, CONTROL_Y, MACHINE_MID_Z, "north");
        offLane(builder, 2);
        andGate(builder);
        sign(builder, ROOM_CENTER_X, SIGN_Y, "Open the", "sluices, but", "spare the drain.");
    }

    /**
     * A piston at {@code pistonX} whose head closes the cell to its west while the lever on the
     * block to its east is on. The piston is not sticky, so retracting leaves the cell open instead
     * of pulling a wall block into it.
     */
    private static void gate(
            final @NotNull StructureBuilder builder, final int pistonX, final int y, final int z) {
        builder.block(
                pistonX,
                y,
                z,
                "minecraft:piston",
                properties("facing", "west", "extended", "true"));
        builder.block(
                pistonX - 1,
                y,
                z,
                "minecraft:piston_head",
                properties("facing", "west", "short", "false", "type", "normal"));
        builder.block(pistonX + 1, y, z, SUPPORT);
        builder.block(
                pistonX + 1,
                y + 1,
                z,
                "minecraft:lever",
                properties("face", "floor", "facing", "north", "powered", "true"));
    }

    /**
     * A crafter wired to a jukebox: craft Music Disc 5 from the nine fragments in the barrel, and
     * the disc plays.
     */
    private static void crafter(final @NotNull StructureBuilder builder) {
        final CompoundTag crafter = new CompoundTag();
        crafter.putString("id", "minecraft:crafter");
        builder.blockEntity(
                ROOM_CENTER_X,
                CONTROL_Y,
                PUZZLE_WALL_Z,
                "minecraft:crafter",
                properties("orientation", "south_up", "crafting", "false", "triggered", "false"),
                crafter);
        builder.block(
                ROOM_CENTER_X,
                CONTROL_Y,
                ROOM_BACK_Z,
                "minecraft:stone_button",
                properties("face", "wall", "facing", "north", "powered", "false"));
        final CompoundTag jukebox = new CompoundTag();
        jukebox.putString("id", "minecraft:jukebox");
        builder.blockEntity(
                ROOM_CENTER_X,
                CONTROL_Y,
                MACHINE_FRONT_Z,
                "minecraft:jukebox",
                properties("has_record", "false"),
                jukebox);
        comparator(builder, ROOM_CENTER_X, CONTROL_Y, MACHINE_MID_Z, "north", "compare");
        onLane(builder, ROOM_CENTER_X);
        andGate(builder);

        final CompoundTag barrel = new CompoundTag();
        final ListTag items = new ListTag();
        items.add(item(0, "minecraft:disc_fragment_5", CrafterBlockEntity.CONTAINER_SIZE));
        barrel.put("Items", items);
        barrel.putString("id", "minecraft:barrel");
        builder.blockEntity(
                CRAFTER_BARREL_X,
                2,
                CRAFTER_BARREL_Z,
                "minecraft:barrel",
                properties("facing", "up", "open", "false"),
                barrel);
        sign(builder, ROOM_CENTER_X, SIGN_Y, "Mend the", "broken song,", "then press.");
    }

    /**
     * Sculk sensors across the floor and shriekers that can summon the Warden. The chest is
     * unguarded by redstone: reaching it quietly is the puzzle.
     */
    private static void stealth(final @NotNull StructureBuilder builder) {
        builder.fill(1, 1, 2, ROOM_MAX_X, 1, HAZARD_MAX_Z, "minecraft:sculk");
        for (int x = 2; x <= STEALTH_SENSOR_MAX_X; x += 2) {
            for (int z = STEALTH_SENSOR_MIN_Z; z <= STEALTH_SENSOR_MAX_Z; z += 2) {
                builder.block(
                        x,
                        1,
                        z,
                        "minecraft:sculk_sensor",
                        properties(
                                "sculk_sensor_phase",
                                "inactive",
                                "power",
                                "0",
                                "waterlogged",
                                "false"));
            }
        }
        builder.block(
                1,
                1,
                HAZARD_MAX_Z,
                "minecraft:sculk_shrieker",
                properties("can_summon", "true", "shrieking", "false", "waterlogged", "false"));
        builder.block(
                ROOM_MAX_X,
                1,
                HAZARD_MAX_Z,
                "minecraft:sculk_shrieker",
                properties("can_summon", "true", "shrieking", "false", "waterlogged", "false"));
        sign(builder, ROOM_CENTER_X, SIGN_Y, "Tread softly.");
    }

    /**
     * A lava pit crossed on stepping stones and a slime block. The stones are smooth stone, which
     * never decays.
     */
    private static void parkour(final @NotNull StructureBuilder builder) {
        builder.fill(1, 1, PARKOUR_PIT_MIN_Z, ROOM_MAX_X, 1, HAZARD_MAX_Z, "minecraft:lava");
        builder.block(ROOM_CENTER_X, 1, PARKOUR_FIRST_STONE_Z, SUPPORT);
        builder.block(PARKOUR_SECOND_STONE_X, 1, PARKOUR_SECOND_STONE_Z, SUPPORT);
        builder.block(ROOM_CENTER_X, 1, PARKOUR_SLIME_Z, "minecraft:slime_block");
        sign(builder, ROOM_CENTER_X, SIGN_Y, "Mind the gap.");
    }

    private static @NotNull StructureBuilder shell() {
        final StructureBuilder builder = new StructureBuilder(X_SIZE, Y_SIZE, Z_SIZE);
        builder.fill(0, 0, 0, X_SIZE - 1, Y_SIZE - 1, ROOM_BACK_Z, WALL);
        builder.fill(1, 2, 1, ROOM_MAX_X, ROOM_CEILING_Y, ROOM_BACK_Z, AIR);
        builder.fill(DOORWAY_MIN_X, 2, 0, DOORWAY_MAX_X, DOORWAY_MAX_Y, 0, AIR);
        builder.jigsaw(
                ROOM_CENTER_X,
                1,
                0,
                "north_up",
                "minecraft:room",
                "minecraft:empty",
                "minecraft:empty",
                WALL,
                "rollable");

        builder.fill(0, 0, PUZZLE_WALL_Z, X_SIZE - 1, Y_SIZE - 1, Z_SIZE - 1, FACE);
        builder.fill(1, 1, MACHINE_FRONT_Z, ROOM_MAX_X, ROOM_CEILING_Y, MACHINE_BACK_Z, FILLER);

        final CompoundTag chest = new CompoundTag();
        chest.putString("LootTable", "procedural_dungeon:" + DungeonPuzzleRooms.LOOT_TABLE);
        chest.put("components", new CompoundTag());
        chest.putString("id", "minecraft:chest");
        // The chest stands on the room's floor against the puzzle wall, not in a niche: a solid
        // block above a chest
        // stops it opening (ChestBlock.isBlockedChestByBlock), and any opening in the wall above it
        // would show the
        // machine behind. The wall stays unbroken, so only the room's own controls are in sight.
        builder.blockEntity(
                ROOM_MAX_X,
                2,
                ROOM_BACK_Z,
                "minecraft:chest",
                properties("facing", "north", "type", "single", "waterlogged", "false"),
                chest);

        builder.block(
                LANTERN_WEST_X,
                ROOM_CEILING_Y,
                LANTERN_Z,
                "minecraft:lantern",
                properties("hanging", "true", "waterlogged", "false"));
        builder.block(
                LANTERN_EAST_X,
                ROOM_CEILING_Y,
                LANTERN_Z,
                "minecraft:lantern",
                properties("hanging", "true", "waterlogged", "false"));
        return builder;
    }

    /**
     * Lane input that is satisfied only while the comparator reading the face block at x reaches
     * {@code threshold + 1}: a subtracting comparator whose side input is a comparator reading a
     * barrel filled to give {@code threshold}. Uses columns x to x + 2 of the machine's first row.
     */
    private static void exactSignalLane(
            final @NotNull StructureBuilder builder, final int x, final int threshold) {
        comparator(builder, x, CONTROL_Y, MACHINE_FRONT_Z, "north", "subtract");
        comparator(builder, x + 1, CONTROL_Y, MACHINE_FRONT_Z, "east", "compare");
        // A container gives floor(1 + 14 * fullness); a barrel's 27 slots fill in whole stacks.
        final int stacks =
                (int) Math.ceil((threshold - 1) * BARREL_SLOT_COUNT / COMPARATOR_SIGNAL_SPAN);
        final CompoundTag barrel = new CompoundTag();
        final ListTag items = new ListTag();
        for (int slot = 0; slot < stacks; slot++) {
            items.add(item(slot, "minecraft:cobblestone", Item.DEFAULT_MAX_STACK_SIZE));
        }
        barrel.put("Items", items);
        barrel.putString("id", "minecraft:barrel");
        builder.blockEntity(
                x + 2,
                CONTROL_Y,
                MACHINE_FRONT_Z,
                "minecraft:barrel",
                properties("facing", "up", "open", "false"),
                barrel);
        repeater(builder, x, CONTROL_Y, MACHINE_MID_Z, "north");
    }

    private static void onLane(final @NotNull StructureBuilder builder, final int x) {
        builder.block(x, CONTROL_Y, LANE_INPUT_Z, SUPPORT);
        builder.block(
                x,
                CONTROL_Y,
                MACHINE_BACK_Z,
                "minecraft:redstone_wall_torch",
                properties("facing", "south", "lit", "true"));
    }

    private static void offLane(final @NotNull StructureBuilder builder, final int x) {
        builder.block(x, CONTROL_Y, LANE_INPUT_Z, SUPPORT);
        builder.block(x, 2, LANE_INPUT_Z, DUST);
    }

    private static void andGate(final @NotNull StructureBuilder builder) {
        builder.fill(2, 2, MACHINE_BACK_Z, ROOM_MAX_X, 2, MACHINE_BACK_Z, DUST);
        builder.block(ROOM_MAX_X, 1, LANE_INPUT_Z, SUPPORT);
        builder.block(ROOM_MAX_X, 2, LANE_INPUT_Z, DUST);
        builder.block(
                ROOM_MAX_X,
                1,
                MACHINE_MID_Z,
                "minecraft:redstone_wall_torch",
                properties("facing", "north", "lit", "false"));
        repeater(builder, ROOM_MAX_X, 1, MACHINE_FRONT_Z, "south");
        // One more repeater carries the output to the block under the chest, which is the room's
        // floor on the far side
        // of the wall. It sits in the wall's bottom row, a cell the room cannot see into.
        repeater(builder, ROOM_MAX_X, 1, PUZZLE_WALL_Z, "south");
    }

    /** A repeater whose facing points at its input. */
    private static void repeater(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final @NotNull String facing) {
        builder.block(
                x,
                y,
                z,
                "minecraft:repeater",
                properties("delay", "1", "facing", facing, "locked", "false", "powered", "false"));
    }

    /** A comparator whose facing points at its rear input. */
    private static void comparator(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final @NotNull String facing,
            final @NotNull String mode) {
        final CompoundTag nbt = new CompoundTag();
        nbt.putString("id", "minecraft:comparator");
        nbt.putInt("OutputSignal", 0);
        builder.blockEntity(
                x,
                y,
                z,
                "minecraft:comparator",
                properties("facing", facing, "mode", mode, "powered", "false"),
                nbt);
    }

    /** A waxed sign on the puzzle wall, facing into the room. */
    private static void sign(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final @NotNull String... lines) {
        sign(builder, x, y, ROOM_BACK_Z, "north", lines);
    }

    /** A waxed sign on the wall {@code facing} points away from, at {@code z}. */
    private static void sign(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final @NotNull String facing,
            final @NotNull String... lines) {
        for (final String line : lines) {
            if (SignText.width(line) > SignText.MAX_LINE_WIDTH) {
                throw new IllegalStateException("A sign line is cut off in the client: " + line);
            }
        }
        final ListTag messages = new ListTag();
        for (int i = 0; i < SIGN_LINE_COUNT; i++) {
            messages.add(StringTag.valueOf(i < lines.length ? lines[i] : ""));
        }
        final CompoundTag front = new CompoundTag();
        front.put("messages", messages);
        front.putString("color", "black");
        front.putBoolean("has_glowing_text", false);
        final CompoundTag back = front.copy();
        final ListTag blank = new ListTag();
        for (int i = 0; i < SIGN_LINE_COUNT; i++) {
            blank.add(StringTag.valueOf(""));
        }
        back.put("messages", blank);
        final CompoundTag nbt = new CompoundTag();
        nbt.put("front_text", front);
        nbt.put("back_text", back);
        nbt.putBoolean("is_waxed", true);
        nbt.putString("id", "minecraft:sign");
        builder.blockEntity(
                x,
                y,
                z,
                "minecraft:oak_wall_sign",
                properties("facing", facing, "waterlogged", "false"),
                nbt);
    }

    private static @NotNull CompoundTag item(
            final int slot, final @NotNull String id, final int count) {
        final CompoundTag item = new CompoundTag();
        item.putByte("Slot", (byte) slot);
        item.putString("id", id);
        item.putInt("count", count);
        return item;
    }

    @Override
    public @NotNull String getName() {
        return "Procedural Dungeon Puzzle Rooms";
    }
}
