package com.github.brainage04.procedural_dungeon.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

final class EntrancePaletteTest {
    private static final int ENTRANCE_TEMPLATE_COUNT = 15;
    private static final int MAX_REPORTED_FAULTS = 20;
    private static final @NotNull Set<String> BASE_PALETTE =
            Set.of(
                    "minecraft:cobblestone",
                    "minecraft:cobblestone_slab",
                    "minecraft:stone_bricks",
                    "minecraft:cobblestone_stairs",
                    "minecraft:cobblestone_wall");
    private static final @NotNull Set<String> SHARED_FURNISHINGS =
            Set.of(
                    "minecraft:air",
                    "minecraft:barrel",
                    "minecraft:bone_block",
                    "minecraft:campfire",
                    "minecraft:candle",
                    "minecraft:cauldron",
                    "minecraft:chain",
                    "minecraft:chipped_anvil",
                    "minecraft:crafting_table",
                    "minecraft:damaged_anvil",
                    "minecraft:grindstone",
                    "minecraft:iron_bars",
                    "minecraft:jigsaw",
                    "minecraft:ladder",
                    "minecraft:lantern",
                    "minecraft:scaffolding",
                    "minecraft:skeleton_skull",
                    "minecraft:smithing_table",
                    "minecraft:soul_lantern",
                    "minecraft:water");

    private static @NotNull Path root() {
        return Path.of(System.getProperty("procedural_dungeon.repo_root", ".."))
                .toAbsolutePath()
                .normalize();
    }

    private static @NotNull Path entranceRoot() {
        return root().resolve(
                        "common/src/main/generated/data/procedural_dungeon/structure/dungeon/entrance");
    }

    @Test
    void everyEntranceTemplateUsesOnlyBasePlaceholdersAndSharedFurnishings() throws IOException {
        final List<Path> templates = new ArrayList<>();
        try (Stream<Path> files = Files.walk(entranceRoot())) {
            files.filter(path -> path.toString().endsWith(".nbt")).sorted().forEach(templates::add);
        }
        assertEquals(ENTRANCE_TEMPLATE_COUNT, templates.size(), "Entrance template count changed");
        assertFalse(templates.isEmpty(), "No entrance templates under " + entranceRoot());

        final Set<String> baseBlocks = new HashSet<>();
        final List<String> faults = new ArrayList<>();
        for (final Path template : templates) {
            final Path relative = root().relativize(template);
            final CompoundTag tag = NbtIo.readCompressed(template, NbtAccounter.unlimitedHeap());
            final ListTag palette = tag.getListOrEmpty("palette");
            for (int index = 0; index < palette.size(); index++) {
                final CompoundTag entry = palette.getCompoundOrEmpty(index);
                final String block =
                        entry.getString("id")
                                .or(() -> entry.getString("Name"))
                                .orElse("<missing block id>");
                if (BASE_PALETTE.contains(block)) {
                    baseBlocks.add(block);
                } else if (!SHARED_FURNISHINGS.contains(block)) {
                    faults.add(relative + ": " + block);
                }
            }
        }
        assertTrue(
                faults.isEmpty(),
                "Entrance templates must use only theme-processed base and support placeholders"
                        + " and shared furnishings, found: "
                        + faults.subList(0, Math.min(MAX_REPORTED_FAULTS, faults.size())));
        assertTrue(
                baseBlocks.contains("minecraft:cobblestone"),
                "No entrance template uses the base cobblestone placeholder");
    }

    @Test
    void everyRaisedEntranceBlockConnectsDownToItsSupport() throws IOException {
        final List<Path> templates = new ArrayList<>();
        try (Stream<Path> files = Files.walk(entranceRoot())) {
            files.filter(path -> path.toString().endsWith(".nbt")).sorted().forEach(templates::add);
        }
        assertEquals(ENTRANCE_TEMPLATE_COUNT, templates.size(), "Entrance template count changed");

        final int[][] neighbours = {
            {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
        };
        final List<String> faults = new ArrayList<>();
        for (final Path template : templates) {
            final Path relative = root().relativize(template);
            final CompoundTag tag = NbtIo.readCompressed(template, NbtAccounter.unlimitedHeap());
            final ListTag palette = tag.getListOrEmpty("palette");
            final ListTag blocks = tag.getListOrEmpty("blocks");
            final Map<BlockPos, String> solid = new HashMap<>();
            int highestJigsawY = Integer.MIN_VALUE;
            for (int index = 0; index < blocks.size(); index++) {
                final CompoundTag block = blocks.getCompoundOrEmpty(index);
                final ListTag posTag = block.getListOrEmpty("pos");
                final BlockPos pos =
                        new BlockPos(
                                posTag.getIntOr(0, 0),
                                posTag.getIntOr(1, 0),
                                posTag.getIntOr(2, 0));
                final String name = blockName(palette, block.getIntOr("state", -1));
                if (name.equals("minecraft:jigsaw")) {
                    highestJigsawY = Math.max(highestJigsawY, pos.getY());
                } else if (!name.equals("minecraft:air")) {
                    solid.put(pos, name);
                }
            }
            assertTrue(highestJigsawY > 0, relative + " has no start jigsaw above ground");
            final int surfaceY = highestJigsawY - 1;
            final Set<BlockPos> connected = new HashSet<>();
            final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            for (final BlockPos pos : solid.keySet()) {
                if (pos.getY() <= surfaceY && connected.add(pos)) {
                    queue.add(pos);
                }
            }
            while (!queue.isEmpty()) {
                final BlockPos current = queue.removeFirst();
                for (final int[] offset : neighbours) {
                    final BlockPos next =
                            new BlockPos(
                                    current.getX() + offset[0],
                                    current.getY() + offset[1],
                                    current.getZ() + offset[2]);
                    if (solid.containsKey(next) && connected.add(next)) {
                        queue.add(next);
                    }
                }
            }
            for (final Map.Entry<BlockPos, String> entry : solid.entrySet()) {
                final BlockPos pos = entry.getKey();
                if (pos.getY() > surfaceY && !connected.contains(pos)) {
                    faults.add(relative + ": " + entry.getValue() + " at " + pos.toShortString());
                }
            }
        }
        assertTrue(
                faults.isEmpty(),
                "Entrance blocks above the surface must connect down to support: "
                        + faults.subList(0, Math.min(MAX_REPORTED_FAULTS, faults.size())));
    }

    private static @NotNull String blockName(final @NotNull ListTag palette, final int index) {
        if (index < 0 || index >= palette.size()) {
            return "<invalid palette index>";
        }
        final CompoundTag entry = palette.getCompoundOrEmpty(index);
        return entry.getString("id").or(() -> entry.getString("Name")).orElse("<missing block id>");
    }
}
