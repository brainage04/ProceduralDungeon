package com.github.brainage04.procedural_dungeon.datagen.structure;

import static com.github.brainage04.procedural_dungeon.datagen.structure.StructureBuilder.properties;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonSwarmRooms;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypeIds;
import org.jetbrains.annotations.NotNull;

/**
 * Generates the boss room, boss key vault, miniboss room and phantom roost templates. Each room is
 * a dead end entered through one "minecraft:room" jigsaw on its north wall: miniboss rooms and
 * phantom roosts join the ordinary room pool, while the layout compiler attaches the boss room and
 * vault to free room sockets or hallway ends. Their interiors and doorways are cave air, which the
 * placement processor never rots, so a room buried in solid ground is carved out completely.
 */
public final class ProgressionRoomStructureProvider implements DataProvider {
    private static final @NotNull String WALL = "minecraft:cobblestone";
    private static final @NotNull String AIR = "minecraft:cave_air";
    private static final int DOORWAY_TOP_Y = 3;

    private static final int BOSS_ROOM_SIZE = 17;
    private static final int BOSS_ROOM_HEIGHT = 9;
    private static final int BOSS_ROOM_INTERIOR_MAX = BOSS_ROOM_SIZE - 2;
    private static final int BOSS_ROOM_CENTER = BOSS_ROOM_SIZE / 2;
    private static final int BOSS_LANTERN_Y = BOSS_ROOM_HEIGHT - 2;
    private static final int BOSS_DAIS_MIN_X = 6;
    private static final int BOSS_DAIS_MAX_X = 10;
    private static final int BOSS_DAIS_FRONT_Z = 14;
    private static final int BOSS_LEFT_CHEST_X = BOSS_ROOM_CENTER - 1;
    private static final int BOSS_RIGHT_CHEST_X = BOSS_ROOM_CENTER + 1;
    private static final int @NotNull [][] BOSS_PILLAR_POSITIONS = {
        {3, 3},
        {13, 3},
        {3, 13},
        {13, 13}
    };
    private static final int @NotNull [][] BOSS_LANTERN_POSITIONS = {
        {8, 4},
        {8, 12},
        {4, 8},
        {12, 8}
    };

    private static final int VAULT_SIZE = 7;
    private static final int VAULT_HEIGHT = 7;
    private static final int VAULT_CENTER = VAULT_SIZE / 2;
    private static final int VAULT_PLINTH_Z = 4;
    private static final int VAULT_RIGHT_LANTERN_X = VAULT_SIZE - 2;
    private static final int VAULT_LANTERN_Y = VAULT_HEIGHT - 2;

    private static final int MINIBOSS_ROOM_SIZE = 15;
    private static final int MINIBOSS_ROOM_HEIGHT = 7;
    private static final int MINIBOSS_ROOM_CENTER = MINIBOSS_ROOM_SIZE / 2;
    private static final int MINIBOSS_ROOM_INTERIOR_MAX = MINIBOSS_ROOM_SIZE - 2;
    private static final int MINIBOSS_LANTERN_Y = MINIBOSS_ROOM_HEIGHT - 2;
    private static final int MINIBOSS_NEAR_LANTERN_Z = 4;
    private static final int MINIBOSS_FAR_LANTERN_Z = 10;
    private static final int @NotNull [][] MINIBOSS_PILLAR_POSITIONS = {
        {3, 3},
        {11, 3},
        {3, 11},
        {11, 11}
    };

    private static final int PHANTOM_ROOST_SIZE = 21;
    private static final int PHANTOM_ROOST_HEIGHT = 24;
    private static final int PHANTOM_ROOST_INTERIOR_MAX = PHANTOM_ROOST_SIZE - 2;
    private static final int PHANTOM_ROOST_CENTER = PHANTOM_ROOST_SIZE / 2;
    private static final int PHANTOM_ROOST_LANTERN_Y = PHANTOM_ROOST_HEIGHT - 2;
    private static final int PHANTOM_ROOST_SPAWNER_Z = 14;
    private static final int @NotNull [][] PHANTOM_ROOST_LANTERN_POSITIONS = {
        {5, 5},
        {15, 5},
        {5, 15},
        {15, 15}
    };
    private static final @NotNull List<Integer> PHANTOM_ROOST_SPAWNER_COLUMNS = List.of(6, 14);

    private final PackOutput.@NotNull PathProvider structureResolver;

    public ProgressionRoomStructureProvider(final @NotNull FabricPackOutput output) {
        this.structureResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "structure");
    }

    @Override
    public @NotNull CompletableFuture<?> run(final @NotNull CachedOutput writer) {
        final List<CompletableFuture<?>> futures =
                new ArrayList<>(
                        List.of(
                                this.save(writer, DungeonProgressionRooms.BOSS_ROOM, bossRoom()),
                                this.save(
                                        writer,
                                        DungeonProgressionRooms.BOSS_KEY_VAULT,
                                        bossKeyVault()),
                                this.save(
                                        writer,
                                        DungeonProgressionRooms.MINIBOSS_ROOM,
                                        minibossRoom())));
        for (int tier = DungeonSwarmRooms.PHANTOM_ROOST_MIN_TIER;
                tier <= EnumDungeonTier.values().length;
                tier++) {
            futures.add(
                    this.save(writer, DungeonSwarmRooms.phantomRoost(tier), phantomRoost(tier)));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private @NotNull CompletableFuture<?> save(
            final @NotNull CachedOutput writer,
            final @NotNull Identifier template,
            final @NotNull CompoundTag nbt) {
        return StructureBuilder.save(writer, nbt, this.structureResolver.file(template, "nbt"));
    }

    private static @NotNull CompoundTag bossRoom() {
        final StructureBuilder builder = shell(BOSS_ROOM_SIZE, BOSS_ROOM_HEIGHT, BOSS_ROOM_SIZE);
        for (int x = 1; x <= BOSS_ROOM_INTERIOR_MAX; x++) {
            for (int z = 1; z <= BOSS_ROOM_INTERIOR_MAX; z++) {
                builder.block(x, 0, z, (x + z) % 2 == 0 ? "minecraft:stone_bricks" : WALL);
            }
        }
        builder.block(BOSS_ROOM_CENTER, 0, BOSS_ROOM_CENTER, "minecraft:chiseled_stone_bricks");
        // Two blocks high, so a player can step over them and no pillar makes a full-height dead
        // corner: the fight stays about the guardian, not about the room's geometry.
        for (final int[] pillar : BOSS_PILLAR_POSITIONS) {
            builder.fill(
                    pillar[0], 1, pillar[1], pillar[0], 2, pillar[1], "minecraft:stone_bricks");
            builder.block(pillar[0], 1, pillar[1], "minecraft:chiseled_stone_bricks");
        }
        for (final int[] lantern : BOSS_LANTERN_POSITIONS) {
            hangingLantern(
                    builder, lantern[0], BOSS_LANTERN_Y, lantern[1], "minecraft:soul_lantern");
        }

        builder.fill(
                BOSS_DAIS_MIN_X,
                1,
                BOSS_DAIS_FRONT_Z,
                BOSS_DAIS_MAX_X,
                1,
                BOSS_ROOM_INTERIOR_MAX,
                "minecraft:chiseled_stone_bricks");
        chest(builder, BOSS_LEFT_CHEST_X, 2, BOSS_ROOM_INTERIOR_MAX, "boss_room");
        builder.block(BOSS_ROOM_CENTER, 2, BOSS_ROOM_INTERIOR_MAX, "minecraft:gold_block");
        chest(builder, BOSS_RIGHT_CHEST_X, 2, BOSS_ROOM_INTERIOR_MAX, "boss_room");

        builder.dataMarker(
                BOSS_ROOM_CENTER, 1, BOSS_ROOM_CENTER, EnumDungeonGuardian.BOSS.marker());
        guardedEntrance(builder, BOSS_ROOM_CENTER);
        return builder.build();
    }

    private static @NotNull CompoundTag bossKeyVault() {
        final StructureBuilder builder = shell(VAULT_SIZE, VAULT_HEIGHT, VAULT_SIZE);
        builder.fill(VAULT_CENTER - 1, 1, 0, VAULT_CENTER + 1, DOORWAY_TOP_Y, 0, AIR);
        builder.block(VAULT_CENTER, 1, VAULT_PLINTH_Z, "minecraft:chiseled_stone_bricks");
        chest(builder, VAULT_CENTER, 2, VAULT_PLINTH_Z, "boss_key_vault");
        builder.block(
                1,
                1,
                VAULT_PLINTH_Z,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        builder.block(
                VAULT_RIGHT_LANTERN_X,
                1,
                VAULT_PLINTH_Z,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        hangingLantern(builder, VAULT_CENTER, VAULT_LANTERN_Y, 2, "minecraft:lantern");
        entranceJigsaw(builder, VAULT_CENTER);
        return builder.build();
    }

    private static @NotNull CompoundTag minibossRoom() {
        final StructureBuilder builder =
                shell(MINIBOSS_ROOM_SIZE, MINIBOSS_ROOM_HEIGHT, MINIBOSS_ROOM_SIZE);
        for (final int[] pillar : MINIBOSS_PILLAR_POSITIONS) {
            builder.fill(
                    pillar[0], 1, pillar[1], pillar[0], 2, pillar[1], "minecraft:stone_bricks");
        }
        hangingLantern(
                builder,
                MINIBOSS_ROOM_CENTER,
                MINIBOSS_LANTERN_Y,
                MINIBOSS_NEAR_LANTERN_Z,
                "minecraft:lantern");
        hangingLantern(
                builder,
                MINIBOSS_ROOM_CENTER,
                MINIBOSS_LANTERN_Y,
                MINIBOSS_FAR_LANTERN_Z,
                "minecraft:lantern");
        chest(builder, MINIBOSS_ROOM_CENTER, 1, MINIBOSS_ROOM_INTERIOR_MAX, "miniboss_room");
        builder.dataMarker(
                MINIBOSS_ROOM_CENTER,
                1,
                MINIBOSS_ROOM_CENTER,
                EnumDungeonGuardian.MINIBOSS.marker());
        guardedEntrance(builder, MINIBOSS_ROOM_CENTER);
        return builder.build();
    }

    /**
     * A tall open hall for phantoms to circle and swoop in. Two phantom spawners stand on plinths
     * in its far half, low enough for a player to walk up to them and break them; they share the
     * tier's room cap and release the tier's spawn count each cycle.
     */
    private static @NotNull CompoundTag phantomRoost(final int tier) {
        final StructureBuilder builder =
                shell(PHANTOM_ROOST_SIZE, PHANTOM_ROOST_HEIGHT, PHANTOM_ROOST_SIZE);
        for (int x = 1; x <= PHANTOM_ROOST_INTERIOR_MAX; x++) {
            for (int z = 1; z <= PHANTOM_ROOST_INTERIOR_MAX; z++) {
                builder.block(x, 0, z, (x + z) % 2 == 0 ? "minecraft:stone_bricks" : WALL);
            }
        }
        for (final int[] lantern : PHANTOM_ROOST_LANTERN_POSITIONS) {
            hangingLantern(
                    builder, lantern[0], PHANTOM_ROOST_LANTERN_Y, lantern[1], "minecraft:lantern");
        }
        final CompoundTag spawner =
                DungeonSpawners.spawnerTag(
                        EntityTypeIds.PHANTOM.identifier(),
                        tier,
                        PHANTOM_ROOST_SPAWNER_COLUMNS.size());
        for (final int x : PHANTOM_ROOST_SPAWNER_COLUMNS) {
            builder.block(x, 1, PHANTOM_ROOST_SPAWNER_Z, "minecraft:chiseled_stone_bricks");
            builder.blockEntity(
                    x, 2, PHANTOM_ROOST_SPAWNER_Z, "minecraft:spawner", Map.of(), spawner.copy());
        }
        builder.fill(
                PHANTOM_ROOST_CENTER - 1, 1, 0, PHANTOM_ROOST_CENTER + 1, DOORWAY_TOP_Y, 0, AIR);
        entranceJigsaw(builder, PHANTOM_ROOST_CENTER);
        return builder.build();
    }

    /** A closed room: solid walls, floor, and ceiling around a cave air interior. */
    private static @NotNull StructureBuilder shell(
            final int xSize, final int ySize, final int zSize) {
        final StructureBuilder builder = new StructureBuilder(xSize, ySize, zSize);
        builder.fill(0, 0, 0, xSize - 1, ySize - 1, zSize - 1, WALL);
        builder.fill(1, 1, 1, xSize - 2, ySize - 2, zSize - 2, AIR);
        return builder;
    }

    /**
     * Fills the 3x3 doorway above the entrance jigsaw with a reinforced deepslate frame around a
     * locked iron door.
     */
    private static void guardedEntrance(
            final @NotNull StructureBuilder builder, final int centerX) {
        builder.fill(
                centerX - 1, 1, 0, centerX - 1, DOORWAY_TOP_Y, 0, "minecraft:reinforced_deepslate");
        builder.fill(
                centerX + 1, 1, 0, centerX + 1, DOORWAY_TOP_Y, 0, "minecraft:reinforced_deepslate");
        builder.block(centerX, DOORWAY_TOP_Y, 0, "minecraft:reinforced_deepslate");
        builder.block(centerX, 1, 0, "minecraft:iron_door", door("lower"));
        builder.block(centerX, 2, 0, "minecraft:iron_door", door("upper"));
        entranceJigsaw(builder, centerX);
    }

    private static void entranceJigsaw(final @NotNull StructureBuilder builder, final int centerX) {
        builder.jigsaw(
                centerX,
                0,
                0,
                "north_up",
                "minecraft:room",
                "minecraft:empty",
                "minecraft:empty",
                WALL,
                "rollable");
    }

    private static void chest(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final @NotNull String lootTable) {
        final CompoundTag nbt = new CompoundTag();
        nbt.putString("LootTable", "procedural_dungeon:" + lootTable);
        nbt.put("components", new CompoundTag());
        nbt.putString("id", "minecraft:chest");
        builder.blockEntity(
                x,
                y,
                z,
                "minecraft:chest",
                properties("facing", "north", "type", "single", "waterlogged", "false"),
                nbt);
    }

    private static void hangingLantern(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final @NotNull String lantern) {
        builder.block(x, y, z, lantern, properties("hanging", "true", "waterlogged", "false"));
    }

    private static @NotNull Map<String, String> door(final @NotNull String half) {
        return properties(
                "facing", "south", "half", half, "hinge", "left", "open", "false", "powered",
                "false");
    }

    @Override
    public @NotNull String getName() {
        return "Procedural Dungeon Progression Rooms";
    }
}
