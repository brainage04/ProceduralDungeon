package com.github.brainage04.procedural_dungeon.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.mojang.brigadier.CommandDispatcher;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StructureBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.NotNull;

public enum StructureGalleryCommand {
    ;

    private static final @NotNull String AUTOBUILD_PROPERTY =
            "procedural_dungeon.structureGallery.autobuild";
    private static final @NotNull String SHUTDOWN_AFTER_BUILD_PROPERTY =
            "procedural_dungeon.structureGallery.shutdownAfterBuild";
    private static final @NotNull String MARKER_FILE =
            "procedural_dungeon_structure_gallery_built.marker";
    private static final @NotNull List<Path> SOURCE_STRUCTURE_ROOTS =
            List.of(
                    Path.of("common/src/main/resources/data/procedural_dungeon/structure"),
                    Path.of("common/src/main/generated/data/procedural_dungeon/structure"));
    private static final int DEFAULT_Y = -60;
    private static final int DEFAULT_SPACING = 4;
    private static final int MAX_SPACING = 256;
    private static final int CLEAR_MARGIN = 8;
    private static final int CLEAR_HEIGHT_EXTRA = 8;
    private static final int STRUCTURE_BLOCK_OFFSET = -2;

    public static void initialize(final @NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("structuregallery")
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(
                                literal("build")
                                        .executes(
                                                context ->
                                                        build(context.getSource(), DEFAULT_SPACING))
                                        .then(
                                                argument(
                                                                "spacing",
                                                                IntegerArgument.integer(
                                                                        0, MAX_SPACING))
                                                        .executes(
                                                                context ->
                                                                        build(
                                                                                context.getSource(),
                                                                                IntegerArgument
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "spacing")))))
                        .then(literal("save").executes(context -> save(context.getSource()))));
    }

    public static void initializeAutobuild(final @NotNull MinecraftServer server) {
        if (!Boolean.getBoolean(AUTOBUILD_PROPERTY)) {
            return;
        }

        final Path marker = markerPath(server);
        if (Files.exists(marker)) {
            final int expectedStructures = baseStructureSourcePaths().size();
            final Optional<Integer> markerCount = readMarkerCount(marker);
            if (markerCount.isPresent() && markerCount.get() == expectedStructures) {
                ProceduralDungeon.LOGGER.info(
                        "Structure gallery already exists; skipping autobuild.");
                shutdownAfterBuild(server);
                return;
            }

            ProceduralDungeon.LOGGER.info(
                    "Structure gallery marker is stale; rebuilding gallery for {} structures.",
                    expectedStructures);
        }

        try {
            final BuildResult result = build(server.overworld(), DEFAULT_SPACING);
            writeMarker(marker, result);
            ProceduralDungeon.LOGGER.info(
                    "Built structure gallery with {} structures at spacing {}.",
                    result.count(),
                    result.spacing());
            shutdownAfterBuild(server);
        } catch (Exception e) {
            ProceduralDungeon.LOGGER.error("Failed to autobuild structure gallery.", e);
        }
    }

    private static int build(final @NotNull CommandSourceStack source, final int spacing) {
        try {
            final BuildResult result = build(source.getLevel(), spacing);
            writeMarker(markerPath(source.getServer()), result);

            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "Built structure gallery with %d structures at Y=%d and spacing %d."
                                            .formatted(
                                                    result.count(), DEFAULT_Y, result.spacing())),
                    true);
            return result.count();
        } catch (Exception e) {
            source.sendFailure(
                    Component.literal("Failed to build structure gallery: " + e.getMessage()));
            ProceduralDungeon.LOGGER.error("Failed to build structure gallery.", e);
            return 0;
        }
    }

    private static @NotNull BuildResult build(final @NotNull ServerLevel world, final int spacing) {
        final StructureTemplateManager templateManager = world.getStructureTemplateManager();
        final List<TemplateEntry> templates = baseTemplates(templateManager);
        if (templates.isEmpty()) {
            throw new IllegalStateException("No base procedural dungeon templates found.");
        }

        final BlockPos base = new BlockPos(0, DEFAULT_Y, 0);
        final int columns = (int) Math.ceil(Math.sqrt(templates.size()));
        final int[] columnWidths = new int[columns];
        final int[] rowDepths = new int[(int) Math.ceil(templates.size() / (double) columns)];

        for (int i = 0; i < templates.size(); i++) {
            final Vec3i size = templates.get(i).template().getSize();
            final int col = i % columns;
            final int row = i / columns;
            columnWidths[col] = Math.max(columnWidths[col], cellWidth(size.getX()));
            rowDepths[row] = Math.max(rowDepths[row], cellWidth(size.getZ()));
        }

        for (int i = 0; i < templates.size(); i++) {
            final TemplateEntry entry = templates.get(i);
            final int col = i % columns;
            final int row = i / columns;
            final BlockPos origin =
                    base.offset(
                            offsetForIndex(columnWidths, col, spacing) + CLEAR_MARGIN,
                            0,
                            offsetForIndex(rowDepths, row, spacing) + CLEAR_MARGIN);
            placeGalleryCell(world, origin, entry);
        }

        return new BuildResult(templates.size(), spacing);
    }

    private static void placeGalleryCell(
            final @NotNull ServerLevel world,
            final @NotNull BlockPos origin,
            final @NotNull TemplateEntry entry) {
        final Vec3i size = entry.template().getSize();
        ProceduralDungeon.LOGGER.info(
                "Placing gallery structure '{}' at {} with dimensions {}x{}x{}.",
                entry.id(),
                origin.toShortString(),
                size.getX(),
                size.getY(),
                size.getZ());
        if (size.getX() > StructureBlockEntity.MAX_SIZE_PER_AXIS
                || size.getY() > StructureBlockEntity.MAX_SIZE_PER_AXIS
                || size.getZ() > StructureBlockEntity.MAX_SIZE_PER_AXIS) {
            ProceduralDungeon.LOGGER.warn(
                    "Gallery structure '{}' exceeds the vanilla Structure Block axis limit of {} blocks: {}x{}x{}.",
                    entry.id(),
                    StructureBlockEntity.MAX_SIZE_PER_AXIS,
                    size.getX(),
                    size.getY(),
                    size.getZ());
        }
        final BlockPos clearMin = origin.offset(-CLEAR_MARGIN, -1, -CLEAR_MARGIN);
        final BlockPos clearMax =
                origin.offset(
                        Math.max(size.getX(), 1) + CLEAR_MARGIN,
                        Math.max(size.getY(), 1) + CLEAR_HEIGHT_EXTRA,
                        Math.max(size.getZ(), 1) + CLEAR_MARGIN);
        loadChunks(world, clearMin, clearMax);
        fill(world, clearMin, clearMax, Blocks.AIR.defaultBlockState());

        final BlockPos floorMin = origin.offset(STRUCTURE_BLOCK_OFFSET, -1, STRUCTURE_BLOCK_OFFSET);
        final BlockPos floorMax =
                origin.offset(Math.max(size.getX(), 1) + 1, -1, Math.max(size.getZ(), 1) + 1);
        fill(world, floorMin, floorMax, Blocks.SMOOTH_STONE.defaultBlockState());

        final StructurePlaceSettings settings =
                new StructurePlaceSettings()
                        .setMirror(Mirror.NONE)
                        .setRotation(Rotation.NONE)
                        .setIgnoreEntities(false)
                        .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                        .setFinalizeEntities(true);
        entry.template()
                .placeInWorld(world, origin, origin, settings, world.getRandom(), Block.UPDATE_ALL);

        placeStructureBlock(
                world,
                origin.offset(STRUCTURE_BLOCK_OFFSET, 0, STRUCTURE_BLOCK_OFFSET),
                origin,
                entry.id(),
                size);
    }

    private static int offsetForIndex(
            final int @NotNull [] sizes, final int index, final int spacing) {
        int offset = 0;
        for (int i = 0; i < index; i++) {
            offset += sizes[i] + spacing;
        }

        return offset;
    }

    private static int cellWidth(final int structureAxisSize) {
        return Math.max(structureAxisSize, 1) + (CLEAR_MARGIN * 2);
    }

    private static void placeStructureBlock(
            final @NotNull ServerLevel world,
            final @NotNull BlockPos blockPos,
            final @NotNull BlockPos structureOrigin,
            final @NotNull Identifier id,
            final @NotNull Vec3i size) {
        final BlockState state =
                Blocks.STRUCTURE_BLOCK
                        .defaultBlockState()
                        .setValue(StructureBlock.MODE, StructureMode.SAVE);
        world.setBlock(blockPos, state, Block.UPDATE_ALL);

        final BlockEntity blockEntity = world.getBlockEntity(blockPos);
        if (!(blockEntity instanceof StructureBlockEntity structureBlock)) {
            throw new IllegalStateException(
                    "Failed to create Structure Block at " + blockPos.toShortString());
        }

        structureBlock.setMode(StructureMode.SAVE);
        structureBlock.setStructureName(id);
        structureBlock.setStructurePos(structureOrigin.subtract(blockPos));
        structureBlock.setStructureSize(size);
        structureBlock.setMirror(Mirror.NONE);
        structureBlock.setRotation(Rotation.NONE);
        structureBlock.setIgnoreEntities(false);
        structureBlock.setStrict(false);
        structureBlock.setIntegrity(1.0F);
        structureBlock.setSeed(0L);
        structureBlock.setChanged();
        world.sendBlockUpdated(blockPos, state, state, Block.UPDATE_ALL);
    }

    private static int save(final @NotNull CommandSourceStack source) {
        try {
            final SaveResult result = saveChangedStructures(source.getServer());
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "Saved %d structure file(s) from the gallery world back to source structure folders."
                                            .formatted(result.saved())),
                    true);

            if (result.missing() > 0) {
                source.sendSuccess(
                        () ->
                                Component.literal(
                                        "Skipped %d base structure(s) that have not been saved from a Structure Block yet."
                                                .formatted(result.missing())),
                        false);
            }

            return result.saved();
        } catch (Exception e) {
            source.sendFailure(
                    Component.literal("Failed to save gallery structures: " + e.getMessage()));
            ProceduralDungeon.LOGGER.error("Failed to save gallery structures.", e);
            return 0;
        }
    }

    private static @NotNull SaveResult saveChangedStructures(final @NotNull MinecraftServer server)
            throws IOException {
        final Path generatedRoot =
                server.getWorldPath(LevelResource.GENERATED_DIR)
                        .resolve(ProceduralDungeon.MOD_ID)
                        .resolve("structures");
        final Map<Identifier, Path> sourceStructures = baseStructureSourcePaths();

        int saved = 0;
        int missing = 0;
        for (final Map.Entry<Identifier, Path> entry : sourceStructures.entrySet()) {
            final Identifier id = entry.getKey();
            final Path source = generatedRoot.resolve(id.getPath() + ".nbt");
            if (!Files.exists(source)) {
                missing++;
                continue;
            }

            final Path destination = entry.getValue();
            Files.createDirectories(destination.getParent());
            Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
            saved++;
        }

        return new SaveResult(saved, missing);
    }

    private static @NotNull List<TemplateEntry> baseTemplates(
            final @NotNull StructureTemplateManager templateManager) {
        final List<Identifier> ids = new ArrayList<>(baseStructureSourcePaths().keySet());
        final List<TemplateEntry> templates = new ArrayList<>();

        for (final Identifier id : ids) {
            final Optional<StructureTemplate> template = templateManager.get(id);
            if (template.isPresent()) {
                templates.add(new TemplateEntry(id, template.get()));
            } else {
                ProceduralDungeon.LOGGER.warn("Skipping missing base structure template '{}'.", id);
            }
        }

        return templates;
    }

    private static @NotNull Map<Identifier, Path> baseStructureSourcePaths() {
        final Map<Identifier, Path> structures = new LinkedHashMap<>();
        for (final Path root : SOURCE_STRUCTURE_ROOTS) {
            final Path sourceRoot = resolveProjectPath(root);
            if (!Files.isDirectory(sourceRoot)) {
                continue;
            }

            for (final Identifier id : baseStructureIds(sourceRoot)) {
                structures.putIfAbsent(id, sourceRoot.resolve(id.getPath() + ".nbt"));
            }
        }

        if (structures.isEmpty()) {
            throw new IllegalStateException(
                    "Could not find any procedural dungeon source structure directories.");
        }
        return structures;
    }

    private static @NotNull List<Identifier> baseStructureIds(final @NotNull Path sourceRoot) {
        try (Stream<Path> paths = Files.walk(sourceRoot)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".nbt"))
                    .map(sourceRoot::relativize)
                    .map(StructureGalleryCommand::toStructureId)
                    .sorted(Comparator.comparing(Identifier::toString))
                    .toList();
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to list source structures under " + sourceRoot, e);
        }
    }

    private static @NotNull Identifier toStructureId(final @NotNull Path relativePath) {
        String path = relativePath.toString().replace('\\', '/');
        path = path.substring(0, path.length() - ".nbt".length());
        return Identifier.fromNamespaceAndPath(ProceduralDungeon.MOD_ID, path);
    }

    private static @NotNull Path resolveProjectPath(final @NotNull Path relativePath) {
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            final Path candidate = current.resolve(relativePath);
            if (Files.exists(candidate)) {
                return candidate;
            }

            current = current.getParent();
        }

        return Path.of("").toAbsolutePath().resolve(relativePath);
    }

    private static void loadChunks(
            final @NotNull ServerLevel world,
            final @NotNull BlockPos min,
            final @NotNull BlockPos max) {
        final ChunkPos minChunk =
                new ChunkPos(
                        min.getX() >> SectionPos.SECTION_BITS,
                        min.getZ() >> SectionPos.SECTION_BITS);
        final ChunkPos maxChunk =
                new ChunkPos(
                        max.getX() >> SectionPos.SECTION_BITS,
                        max.getZ() >> SectionPos.SECTION_BITS);
        for (int x = minChunk.x(); x <= maxChunk.x(); x++) {
            for (int z = minChunk.z(); z <= maxChunk.z(); z++) {
                world.getChunk(x, z);
            }
        }
    }

    private static void fill(
            final @NotNull ServerLevel world,
            final @NotNull BlockPos min,
            final @NotNull BlockPos max,
            final @NotNull BlockState state) {
        BlockPos.betweenClosed(min, max)
                .forEach(pos -> world.setBlock(pos, state, Block.UPDATE_CLIENTS));
    }

    private static @NotNull Path markerPath(final @NotNull MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(MARKER_FILE);
    }

    private static void writeMarker(final @NotNull Path marker, final @NotNull BuildResult result)
            throws IOException {
        final Path parent = marker.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Files.writeString(
                marker,
                "Built %d structures at spacing %d.%n".formatted(result.count(), result.spacing()));
    }

    private static void shutdownAfterBuild(final @NotNull MinecraftServer server) {
        if (!Boolean.getBoolean(SHUTDOWN_AFTER_BUILD_PROPERTY)) {
            return;
        }

        ProceduralDungeon.LOGGER.info(
                "Saving structure gallery world and stopping preparation server.");
        server.saveEverything(false, true, true);
        server.halt(false);
    }

    private static @NotNull Optional<Integer> readMarkerCount(final @NotNull Path marker) {
        try {
            final String content = Files.readString(marker).trim();
            if (!content.startsWith("Built ")) {
                return Optional.empty();
            }

            final int end = content.indexOf(" structures");
            if (end < 0) {
                return Optional.empty();
            }

            return Optional.of(Integer.parseInt(content.substring("Built ".length(), end)));
        } catch (IOException | NumberFormatException e) {
            return Optional.empty();
        }
    }

    private record TemplateEntry(@NotNull Identifier id, @NotNull StructureTemplate template) {}

    private record BuildResult(int count, int spacing) {}

    private record SaveResult(int saved, int missing) {}
}
