package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;

/**
 * The hallway lava trap, a 7x7x3 slice with a smooth-stone rim round a lava strip across the
 * corridor, is in no theme's trap pool (owner, 5 Nov 2026: remove the lava-pit trap). Dungeons
 * saved before still hold pending lava traps, which are built from their saved element: the
 * template and its processor lists stay, and the trap still takes the floor's theme. Smooth stone
 * is one of the blocks {@link
 * com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor} never rots and
 * the theme's frame rules never touched, so a crimson corridor once showed a raw grey patch.
 */
public final class LavaTrapGameTests {
    private static final @NotNull Identifier LAVA_TRAP =
            ProceduralDungeon.of("dungeon/hallway/trap/lava");
    private static final @NotNull AtomicInteger REGIONS = new AtomicInteger();

    /** The placed trap's box and the cells its smooth-stone slab occupied in the template. */
    private record Placed(@NotNull BoundingBox box, @NotNull List<BlockPos> stoneCells) {}

    private LavaTrapGameTests() {}

    /**
     * No theme's trap pool, at any tier, offers the lava trap, and every trap pool still offers a
     * trap.
     */
    public static void lavaTrapIsInNoTrapPool(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final List<String> offered = new ArrayList<>();
        final List<String> empty = new ArrayList<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final Identifier poolId =
                        ProceduralDungeon.of(
                                RegistryKeyUtils.getKeyString(theme, tier) + "/hallway/trap");
                final StructureTemplatePool pool =
                        level.registryAccess()
                                .lookupOrThrow(Registries.TEMPLATE_POOL)
                                .get(poolId)
                                .orElseThrow(
                                        () -> new AssertionError("Missing trap pool " + poolId))
                                .value();
                final List<Pair<StructurePoolElement, Integer>> templates = pool.getTemplates();
                if (templates.isEmpty()) {
                    empty.add(poolId.toString());
                }
                for (final Pair<StructurePoolElement, Integer> entry : templates) {
                    if (entry.getFirst() instanceof VariantSinglePoolElement variant
                            && variant.templateLocation().equals(LAVA_TRAP)) {
                        offered.add(poolId.toString());
                    }
                }
            }
        }
        helper.assertTrue(offered.isEmpty(), "Trap pools must not offer the lava trap: " + offered);
        helper.assertTrue(empty.isEmpty(), "Trap pools must offer a trap: " + empty);
        helper.succeed();
    }

    /**
     * A lava trap saved before its removal (its element as the tier 1 trap pools held it) still
     * decodes for every theme, and places with its slab in the theme's rock, its three lava cells
     * kept, and every slab cell a full block a player can walk on. A flooded theme is left out: it
     * came after the removal, so no saved dungeon of it holds the trap, and lava beside its water
     * turns to obsidian ({@code LiquidBlock.shouldSpreadLiquid}, LiquidBlock.java:196 in 26.3).
     */
    public static void lavaTrapTakesTheThemeAndKeepsItsLava(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            if (theme.flooded) {
                continue;
            }
            final Placed trapPlaced = placeTrap(level, savedLavaTrap(helper, theme));
            checkPlacedTrap(helper, level, theme, trapPlaced);
        }
        helper.succeed();
    }

    /** The lava trap element a tier 1 dungeon of {@code theme} saved before the removal. */
    private static @NotNull VariantSinglePoolElement savedLavaTrap(
            final @NotNull GameTestHelper helper, final @NotNull EnumDungeonTheme theme) {
        final JsonObject json = new JsonObject();
        json.addProperty("branch_limit", 1);
        json.addProperty("element_type", "procedural_dungeon:variant_single_pool_element");
        json.addProperty("location", LAVA_TRAP.toString());
        json.addProperty("override_liquid_settings", "ignore_waterlogging");
        json.addProperty(
                "processors",
                "procedural_dungeon:dungeon/profile/%s/hallway/trap/lava"
                        .formatted(theme.getSerializedName()));
        json.addProperty("projection", "rigid");
        json.addProperty("spawner_tier", 1);
        json.addProperty(
                "variant",
                ProceduralDungeon.of(RegistryKeyUtils.getKeyString(theme, EnumDungeonTier.TIER_1))
                        .toString());
        final StructurePoolElement element =
                StructurePoolElement.CODEC
                        .parse(
                                helper.getLevel()
                                        .registryAccess()
                                        .createSerializationContext(JsonOps.INSTANCE),
                                json)
                        .getOrThrow(
                                error ->
                                        new AssertionError(
                                                "A saved %s lava trap must decode: %s"
                                                        .formatted(
                                                                theme.getSerializedName(), error)));
        if (!(element instanceof VariantSinglePoolElement variant)) {
            throw new AssertionError("A saved lava trap must decode as a variant: " + element);
        }
        return variant;
    }

    /** Fills ground under the trap and pastes it, returning its placed box and slab cells. */
    private static @NotNull Placed placeTrap(
            final @NotNull ServerLevel level, final @NotNull VariantSinglePoolElement trap) {
        final int region = REGIONS.getAndIncrement();
        final BlockPos origin =
                new BlockPos(-49152 + (region % 8) * 4096, 60, -49152 + (region / 8) * 4096);
        final BoundingBox box =
                trap.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        final List<BlockPos> stoneCells = new ArrayList<>();
        for (final StructureTemplate.StructureBlockInfo stone :
                level.getStructureTemplateManager()
                        .getOrCreate(LAVA_TRAP)
                        .filterBlocks(
                                origin,
                                new StructurePlaceSettings().setRotation(Rotation.NONE),
                                Blocks.SMOOTH_STONE)) {
            stoneCells.add(stone.pos());
        }
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            level.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x = (box.minX() >> 4) - 1; x <= (box.maxX() >> 4) + 1; x++) {
            for (int z = (box.minZ() >> 4) - 1; z <= (box.maxZ() >> 4) + 1; z++) {
                level.getChunk(x, z);
            }
        }
        StagedDungeonGenerationManager.placeSynchronously(
                level,
                List.of(new StagedDungeonPieceSpec(trap, origin, Rotation.NONE, box, 0)),
                LiquidSettings.IGNORE_WATERLOGGING);
        return new Placed(box, stoneCells);
    }

    private static void checkPlacedTrap(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull Placed placed) {
        final String label = theme.getSerializedName();
        final BoundingBox box = placed.box();
        final List<String> notThemed = new ArrayList<>();
        final List<String> notWalkable = new ArrayList<>();
        int smoothStone = 0;
        int lava = 0;
        final Identifier fallback = Identifier.parse(theme.shapeReplacements.fallback());
        final Block groundBlock = BuiltInRegistries.BLOCK.getValue(fallback);
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            final BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.SMOOTH_STONE)) {
                smoothStone++;
            }
            if (state.is(Blocks.LAVA)) {
                lava++;
                continue;
            }
            if (state.isAir()) {
                continue;
            }
        }
        for (final BlockPos pos : placed.stoneCells()) {
            final BlockState state = level.getBlockState(pos);
            if (groundBlock == null || !state.is(groundBlock)) {
                notThemed.add(
                        "%s=%s"
                                .formatted(
                                        pos.immutable()
                                                .offset(-box.minX(), -box.minY(), -box.minZ()),
                                        BuiltInRegistries.BLOCK
                                                .getKey(state.getBlock())
                                                .getPath()));
            }
            if (!state.isCollisionShapeFullBlock(level, pos)) {
                notWalkable.add(
                        pos.immutable()
                                .offset(-box.minX(), -box.minY(), -box.minZ())
                                .toShortString());
            }
        }
        final TreeMap<String, Integer> counts = new TreeMap<>();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            counts.merge(
                    BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath(),
                    1,
                    Integer::sum);
        }
        ProceduralDungeon.LOGGER.info("LAVATRAP theme={} box={} blocks={}", label, box, counts);
        helper.assertTrue(
                lava == 3,
                String.format(
                        "The placed %s lava trap must keep its three lava cells (the jigsaw's"
                                + " final state included), found %d: %s",
                        label, lava, counts));
        helper.assertTrue(
                smoothStone == 0,
                String.format(
                        "The placed %s lava trap must take the floor's theme, found %d raw"
                                + " smooth stone: %s",
                        label, smoothStone, counts));
        helper.assertTrue(
                notThemed.isEmpty(),
                String.format(
                        "The %s lava trap's stone slab must become the theme's rock (%s), but %s:"
                                + " %s",
                        label, fallback, notThemed, counts));
        helper.assertTrue(
                notWalkable.isEmpty(),
                String.format(
                        "The %s lava trap's stone slab must stay walkable and full blocks at %s:"
                                + " %s",
                        label, notWalkable, counts));
    }
}
