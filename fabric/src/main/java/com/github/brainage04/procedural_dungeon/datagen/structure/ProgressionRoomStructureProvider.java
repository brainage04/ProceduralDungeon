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

/**
 * Generates the boss room, boss key vault, miniboss room and phantom roost templates. Each room is
 * a dead end entered through one "minecraft:room" jigsaw on its north wall: miniboss rooms and
 * phantom roosts join the ordinary room pool, while the layout compiler attaches the boss room and
 * vault to free room sockets or hallway ends. Their interiors and doorways are cave air, which the
 * placement processor never rots, so a room buried in solid ground is carved out completely.
 */
public class ProgressionRoomStructureProvider implements DataProvider {
    private static final String WALL = "minecraft:cobblestone";
    private static final String AIR = "minecraft:cave_air";

    private final PackOutput.PathProvider structureResolver;

    public ProgressionRoomStructureProvider(final FabricPackOutput output) {
        this.structureResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "structure");
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput writer) {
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

    private CompletableFuture<?> save(
            final CachedOutput writer, final Identifier template, final CompoundTag nbt) {
        return StructureBuilder.save(writer, nbt, this.structureResolver.file(template, "nbt"));
    }

    private static CompoundTag bossRoom() {
        final StructureBuilder builder = shell(17, 9, 17);
        for (int x = 1; x <= 15; x++) {
            for (int z = 1; z <= 15; z++) {
                builder.block(x, 0, z, (x + z) % 2 == 0 ? "minecraft:stone_bricks" : WALL);
            }
        }
        builder.block(8, 0, 8, "minecraft:chiseled_stone_bricks");
        // Two blocks high, so a player can step over them and no pillar makes a full-height dead
        // corner: the fight stays about the guardian, not about the room's geometry.
        for (int[] pillar :
                List.of(
                        new int[] {3, 3},
                        new int[] {13, 3},
                        new int[] {3, 13},
                        new int[] {13, 13})) {
            builder.fill(
                    pillar[0], 1, pillar[1], pillar[0], 2, pillar[1], "minecraft:stone_bricks");
            builder.block(pillar[0], 1, pillar[1], "minecraft:chiseled_stone_bricks");
        }
        for (int[] lantern :
                List.of(new int[] {8, 4}, new int[] {8, 12}, new int[] {4, 8}, new int[] {12, 8})) {
            hangingLantern(builder, lantern[0], 7, lantern[1], "minecraft:soul_lantern");
        }

        builder.fill(6, 1, 14, 10, 1, 15, "minecraft:chiseled_stone_bricks");
        chest(builder, 7, 2, 15, "boss_room");
        builder.block(8, 2, 15, "minecraft:gold_block");
        chest(builder, 9, 2, 15, "boss_room");

        builder.dataMarker(8, 1, 8, EnumDungeonGuardian.BOSS.marker());
        guardedEntrance(builder, 8);
        return builder.build();
    }

    private static CompoundTag bossKeyVault() {
        final StructureBuilder builder = shell(7, 7, 7);
        builder.fill(2, 1, 0, 4, 3, 0, AIR);
        builder.block(3, 1, 4, "minecraft:chiseled_stone_bricks");
        chest(builder, 3, 2, 4, "boss_key_vault");
        builder.block(
                1,
                1,
                4,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        builder.block(
                5,
                1,
                4,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        hangingLantern(builder, 3, 5, 2, "minecraft:lantern");
        entranceJigsaw(builder, 3);
        return builder.build();
    }

    private static CompoundTag minibossRoom() {
        final StructureBuilder builder = shell(15, 7, 15);
        for (int[] pillar :
                List.of(
                        new int[] {3, 3},
                        new int[] {11, 3},
                        new int[] {3, 11},
                        new int[] {11, 11})) {
            builder.fill(
                    pillar[0], 1, pillar[1], pillar[0], 2, pillar[1], "minecraft:stone_bricks");
        }
        hangingLantern(builder, 7, 5, 4, "minecraft:lantern");
        hangingLantern(builder, 7, 5, 10, "minecraft:lantern");
        chest(builder, 7, 1, 13, "miniboss_room");
        builder.dataMarker(7, 1, 7, EnumDungeonGuardian.MINIBOSS.marker());
        guardedEntrance(builder, 7);
        return builder.build();
    }

    /**
     * A tall open hall for phantoms to circle and swoop in. Two phantom spawners stand on plinths
     * in its far half, low enough for a player to walk up to them and break them; they share the
     * tier's room cap and release the tier's spawn count each cycle.
     */
    private static CompoundTag phantomRoost(final int tier) {
        final StructureBuilder builder = shell(21, 24, 21);
        for (int x = 1; x <= 19; x++) {
            for (int z = 1; z <= 19; z++) {
                builder.block(x, 0, z, (x + z) % 2 == 0 ? "minecraft:stone_bricks" : WALL);
            }
        }
        for (int[] lantern :
                List.of(
                        new int[] {5, 5},
                        new int[] {15, 5},
                        new int[] {5, 15},
                        new int[] {15, 15})) {
            hangingLantern(builder, lantern[0], 22, lantern[1], "minecraft:lantern");
        }
        final List<Integer> spawnerColumns = List.of(6, 14);
        final CompoundTag spawner =
                DungeonSpawners.spawnerTag(
                        EntityTypeIds.PHANTOM.identifier(), tier, spawnerColumns.size());
        for (int x : spawnerColumns) {
            builder.block(x, 1, 14, "minecraft:chiseled_stone_bricks");
            builder.blockEntity(x, 2, 14, "minecraft:spawner", Map.of(), spawner.copy());
        }
        builder.fill(9, 1, 0, 11, 3, 0, AIR);
        entranceJigsaw(builder, 10);
        return builder.build();
    }

    /** A closed room: solid walls, floor, and ceiling around a cave air interior. */
    private static StructureBuilder shell(final int xSize, final int ySize, final int zSize) {
        final StructureBuilder builder = new StructureBuilder(xSize, ySize, zSize);
        builder.fill(0, 0, 0, xSize - 1, ySize - 1, zSize - 1, WALL);
        builder.fill(1, 1, 1, xSize - 2, ySize - 2, zSize - 2, AIR);
        return builder;
    }

    /**
     * Fills the 3x3 doorway above the entrance jigsaw with a reinforced deepslate frame around a
     * locked iron door.
     */
    private static void guardedEntrance(final StructureBuilder builder, final int centerX) {
        builder.fill(centerX - 1, 1, 0, centerX - 1, 3, 0, "minecraft:reinforced_deepslate");
        builder.fill(centerX + 1, 1, 0, centerX + 1, 3, 0, "minecraft:reinforced_deepslate");
        builder.block(centerX, 3, 0, "minecraft:reinforced_deepslate");
        builder.block(centerX, 1, 0, "minecraft:iron_door", door("lower"));
        builder.block(centerX, 2, 0, "minecraft:iron_door", door("upper"));
        entranceJigsaw(builder, centerX);
    }

    private static void entranceJigsaw(final StructureBuilder builder, final int centerX) {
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
            final StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final String lootTable) {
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
            final StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final String lantern) {
        builder.block(x, y, z, lantern, properties("hanging", "true", "waterlogged", "false"));
    }

    private static Map<String, String> door(final String half) {
        return properties(
                "facing", "south", "half", half, "hinge", "left", "open", "false", "powered",
                "false");
    }

    @Override
    public String getName() {
        return "Procedural Dungeon Progression Rooms";
    }
}
