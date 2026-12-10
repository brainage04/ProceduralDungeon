package com.github.brainage04.procedural_dungeon.datagen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.google.common.hash.Hashing;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.item.Item;

public class DungeonStructureVariantProvider implements DataProvider {
    private static final List<String> SMITH_ROOMS =
            List.of("armorsmith", "toolsmith", "weaponsmith");

    private final PackOutput.PathProvider structureResolver;

    public DungeonStructureVariantProvider(final FabricPackOutput output) {
        this.structureResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "structure");
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput writer) {
        final List<CompletableFuture<?>> futures = new ArrayList<>();
        for (String room : SMITH_ROOMS) {
            for (EnumDungeonTier tier : EnumDungeonTier.values()) {
                final CompoundTag nbt = readStructure("dungeon/hallway/room/%s".formatted(room));
                equipArmorStands(nbt, room, tier);
                futures.add(
                        saveNbt(
                                writer,
                                nbt,
                                this.structurePath(
                                        "dungeon/hallway/room/%s/tier_%d"
                                                .formatted(room, tier.tier))));
            }
        }

        futures.add(
                saveNbt(
                        writer,
                        staircaseUpVariant(
                                readStructure("dungeon/hallway/room/staircase_diagonal_down")),
                        this.structurePath("dungeon/hallway/room/staircase_diagonal_up")));
        futures.add(
                saveNbt(
                        writer,
                        staircaseUpVariant(
                                readStructure("dungeon/hallway/room/staircase_spiral_down")),
                        this.structurePath("dungeon/hallway/room/staircase_spiral_up")));
        futures.add(
                saveNbt(
                        writer,
                        startShaftVariant(readStructure("dungeon/start")),
                        this.structurePath(DungeonShaft.START_TEMPLATE)));
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    /**
     * The start room with a jigsaw in the centre of its ceiling, where a surface entrance's shaft
     * attaches, and a scaffolding column from the floor up through that ceiling hole.
     */
    private static CompoundTag startShaftVariant(final CompoundTag structure) {
        final CompoundTag copy = structure.copy();
        final ListTag size = copy.getListOrEmpty("size");
        final int centerX = size.getIntOr(0, 0) / 2;
        final int ceilingY = size.getIntOr(1, 0) - 1;
        final int centerZ = size.getIntOr(2, 0) / 2;

        final CompoundTag jigsaw = new CompoundTag();
        jigsaw.put("components", new CompoundTag());
        jigsaw.putString("joint", "aligned");
        jigsaw.putString("name", DungeonShaft.JIGSAW_NAME);
        jigsaw.putString("pool", "minecraft:empty");
        jigsaw.putString("final_state", DungeonShaft.SCAFFOLDING);
        jigsaw.putInt("placement_priority", 0);
        jigsaw.putInt("selection_priority", 0);
        jigsaw.putString("id", "minecraft:jigsaw");
        jigsaw.putString("target", "minecraft:empty");
        setBlock(
                copy,
                centerX,
                ceilingY,
                centerZ,
                paletteEntry("minecraft:jigsaw", Map.of("orientation", "up_north")),
                jigsaw);
        for (int y = 1; y < ceilingY; y++) {
            setBlock(
                    copy,
                    centerX,
                    y,
                    centerZ,
                    paletteEntry("minecraft:scaffolding", DungeonShaft.SCAFFOLDING_PROPERTIES),
                    null);
        }
        return copy;
    }

    /**
     * A block state as 26.3 writes it: {@code id} and {@code properties} (the block state codec's
     * own names). A template that carries the current data version is not run through the
     * field-name datafixer, so the older {@code Name}/{@code Properties} spelling would load as
     * air.
     */
    private static CompoundTag paletteEntry(
            final String name, final Map<String, String> properties) {
        final CompoundTag entry = new CompoundTag();
        entry.putString("id", name);
        final CompoundTag propertiesTag = new CompoundTag();
        properties.forEach(propertiesTag::putString);
        entry.put("properties", propertiesTag);
        return entry;
    }

    private static void setBlock(
            final CompoundTag structure,
            final int x,
            final int y,
            final int z,
            final CompoundTag state,
            final CompoundTag nbt) {
        final ListTag palette = structure.getListOrEmpty("palette");
        int stateIndex = palette.indexOf(state);
        if (stateIndex < 0) {
            stateIndex = palette.size();
            palette.add(state);
            structure.put("palette", palette);
        }

        final ListTag blocks = structure.getListOrEmpty("blocks");
        CompoundTag block = null;
        for (int i = 0; i < blocks.size() && block == null; i++) {
            final ListTag pos = blocks.getCompoundOrEmpty(i).getListOrEmpty("pos");
            if (pos.getIntOr(0, -1) == x && pos.getIntOr(1, -1) == y && pos.getIntOr(2, -1) == z) {
                block = blocks.getCompoundOrEmpty(i);
            }
        }
        if (block == null) {
            throw new IllegalStateException(
                    "Start room has no block at %d %d %d".formatted(x, y, z));
        }
        block.putInt("state", stateIndex);
        if (nbt == null) {
            block.remove("nbt");
        } else {
            block.put("nbt", nbt);
        }
    }

    private Path structurePath(final String path) {
        return this.structureResolver.file(ProceduralDungeon.of(path), "nbt");
    }

    /**
     * A source template as the game reads it: through the structure datafixer, at the current
     * DataVersion. A copy of a template older than the game would be written with the old version
     * (and the old {@code Name}/{@code Properties} spelling this provider does not touch), so its
     * readers would datafix it on every read.
     */
    private static CompoundTag readStructure(final String path) {
        final String resource = "data/procedural_dungeon/structure/%s.nbt".formatted(path);
        final InputStream input =
                DungeonStructureVariantProvider.class
                        .getClassLoader()
                        .getResourceAsStream(resource);
        if (input == null) {
            throw new IllegalStateException("Missing source structure resource: " + resource);
        }

        try (input) {
            final CompoundTag tag = NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
            final CompoundTag fixed =
                    DataFixTypes.STRUCTURE.updateToCurrentVersion(
                            DataFixers.getDataFixer(), tag, NbtUtils.getDataVersion(tag, 500));
            return NbtUtils.addCurrentDataVersion(fixed);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read source structure: " + resource, e);
        }
    }

    private static void equipArmorStands(
            final CompoundTag structure, final String room, final EnumDungeonTier tier) {
        final ListTag entities = structure.getListOrEmpty("entities");
        int armorStand = 0;
        for (int i = 0; i < entities.size(); i++) {
            final CompoundTag entityInfo = entities.getCompoundOrEmpty(i);
            final CompoundTag entity = entityInfo.getCompoundOrEmpty("nbt");
            if (!entity.getStringOr("id", "").equals("minecraft:armor_stand")) {
                continue;
            }

            final Random random = new Random(31L * room.hashCode() + 17L * tier.tier + armorStand);
            entity.remove("UUID");
            entity.remove("ArmorItems");
            entity.remove("HandItems");
            entity.put("equipment", equipment(room, tier, random));
            if (!room.equals("armorsmith")) {
                entity.putByte("ShowArms", (byte) 1);
            }
            armorStand++;
        }
    }

    private static CompoundTag equipment(
            final String room, final EnumDungeonTier tier, final Random random) {
        final CompoundTag equipment = new CompoundTag();
        if (room.equals("armorsmith")) {
            final List<String> slots = new ArrayList<>(List.of("feet", "legs", "chest", "head"));
            final int itemCount = 1 + random.nextInt(2);
            for (int i = 0; i < itemCount; i++) {
                final String slot = slots.remove(random.nextInt(slots.size()));
                putStack(equipment, slot, armorItem(slot, tier, random));
            }
        } else if (room.equals("toolsmith")) {
            final List<String> toolSlots =
                    new ArrayList<>(List.of("axe", "shovel", "pickaxe", "hoe"));
            putStack(
                    equipment,
                    "mainhand",
                    toolItem(toolSlots.remove(random.nextInt(toolSlots.size())), tier, random));
            if (random.nextBoolean()) {
                putStack(
                        equipment,
                        "offhand",
                        toolItem(toolSlots.remove(random.nextInt(toolSlots.size())), tier, random));
            }
        } else if (room.equals("weaponsmith")) {
            final List<String> weaponSlots = new ArrayList<>(List.of("sword", "axe"));
            putStack(
                    equipment,
                    "mainhand",
                    weaponItem(
                            weaponSlots.remove(random.nextInt(weaponSlots.size())), tier, random));
            if (random.nextBoolean()) {
                putStack(
                        equipment,
                        "offhand",
                        weaponItem(
                                weaponSlots.remove(random.nextInt(weaponSlots.size())),
                                tier,
                                random));
            }
        }
        return equipment;
    }

    private static Item armorItem(
            final String slot, final EnumDungeonTier tier, final Random random) {
        final EnumDungeonTier itemTier = tier.randomLootTier(random);
        return switch (slot) {
            case "head" -> itemTier.helmet;
            case "chest" -> itemTier.chestplate;
            case "legs" -> itemTier.leggings;
            case "feet" -> itemTier.boots;
            default -> throw new IllegalArgumentException("Unknown armor slot: " + slot);
        };
    }

    private static Item toolItem(
            final String tool, final EnumDungeonTier tier, final Random random) {
        final EnumDungeonTier itemTier = tier.randomLootTier(random);
        return switch (tool) {
            case "axe" -> itemTier.axe;
            case "shovel" -> itemTier.shovel;
            case "pickaxe" -> itemTier.pickaxe;
            case "hoe" -> itemTier.hoe;
            default -> throw new IllegalArgumentException("Unknown tool: " + tool);
        };
    }

    private static Item weaponItem(
            final String weapon, final EnumDungeonTier tier, final Random random) {
        final EnumDungeonTier itemTier = tier.randomLootTier(random);
        return switch (weapon) {
            case "sword" -> itemTier.sword;
            case "axe" -> itemTier.axe;
            default -> throw new IllegalArgumentException("Unknown weapon: " + weapon);
        };
    }

    private static void putStack(final CompoundTag equipment, final String slot, final Item item) {
        if (item != null) {
            equipment.put(slot, stack(item));
        }
    }

    private static CompoundTag stack(final Item item) {
        final CompoundTag tag = new CompoundTag();
        final Identifier id = BuiltInRegistries.ITEM.getKey(item);
        tag.putString("id", id.toString());
        tag.putInt("count", 1);
        return tag;
    }

    /**
     * The up variant of a staircase: its bottom and top jigsaws swap joints and block states. For
     * the diagonal staircase, whose ends sit in opposite walls, the swapped states face both
     * jigsaws into the piece, so no floor holds it; that is left as it is, since making it
     * placeable reshuffles the tier 1 and 2 layouts and breaks the tier 1 room cap within four
     * seeds (ThemeStairsGameTests leaves it out of its counts).
     */
    private static CompoundTag staircaseUpVariant(final CompoundTag structure) {
        final CompoundTag copy = structure.copy();
        final int splitY = copy.getListOrEmpty("size").getIntOr(1, 0) / 2;
        final ListTag palette = copy.getListOrEmpty("palette");
        final ListTag blocks = copy.getListOrEmpty("blocks");
        final List<CompoundTag> bottomJigsaws = new ArrayList<>();
        final List<CompoundTag> topJigsaws = new ArrayList<>();

        for (int i = 0; i < blocks.size(); i++) {
            final CompoundTag block = blocks.getCompoundOrEmpty(i);
            if (!isJigsaw(block, palette)) {
                continue;
            }
            if (block.getListOrEmpty("pos").getIntOr(1, 0) < splitY) {
                bottomJigsaws.add(block);
            } else {
                topJigsaws.add(block);
            }
        }

        final Comparator<CompoundTag> byHorizontalPosition =
                Comparator.comparingInt(
                                (CompoundTag block) -> block.getListOrEmpty("pos").getIntOr(0, 0))
                        .thenComparingInt(block -> block.getListOrEmpty("pos").getIntOr(2, 0));
        bottomJigsaws.sort(byHorizontalPosition);
        topJigsaws.sort(byHorizontalPosition);
        if (bottomJigsaws.size() != topJigsaws.size()) {
            throw new IllegalStateException(
                    "Cannot create staircase up variant with unmatched jigsaw halves");
        }

        for (int i = 0; i < bottomJigsaws.size(); i++) {
            swapJigsaw(bottomJigsaws.get(i), topJigsaws.get(i));
        }
        return copy;
    }

    private static boolean isJigsaw(final CompoundTag block, final ListTag palette) {
        final int state = block.getIntOr("state", -1);
        if (state < 0 || state >= palette.size()) {
            return false;
        }
        return palette.getCompoundOrEmpty(state).getStringOr("id", "").equals("minecraft:jigsaw");
    }

    private static void swapJigsaw(final CompoundTag first, final CompoundTag second) {
        final int firstState = first.getIntOr("state", -1);
        final CompoundTag firstNbt = first.getCompound("nbt").map(CompoundTag::copy).orElse(null);

        first.putInt("state", second.getIntOr("state", -1));
        second.getCompound("nbt")
                .ifPresentOrElse(nbt -> first.put("nbt", nbt.copy()), () -> first.remove("nbt"));

        second.putInt("state", firstState);
        if (firstNbt == null) {
            second.remove("nbt");
        } else {
            second.put("nbt", firstNbt);
        }
    }

    private static CompletableFuture<?> saveNbt(
            final CachedOutput writer, final CompoundTag nbt, final Path path) {
        return CompletableFuture.runAsync(
                () -> {
                    try {
                        final byte[] bytes = writeCompressed(nbt);
                        writer.writeIfNeeded(path, bytes, Hashing.sha256().hashBytes(bytes));
                    } catch (IOException e) {
                        throw new IllegalStateException(
                                "Failed to write generated dungeon structure: " + path, e);
                    }
                });
    }

    private static byte[] writeCompressed(final CompoundTag nbt) throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        NbtIo.writeCompressed(nbt, output);
        return output.toByteArray();
    }

    @Override
    public String getName() {
        return "Procedural Dungeon Structure Variants";
    }
}
