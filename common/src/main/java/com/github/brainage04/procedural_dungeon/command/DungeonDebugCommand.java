package com.github.brainage04.procedural_dungeon.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.github.brainage04.procedural_dungeon.command.core.ModSuggestionProviders;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.JobOptions;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.JobView;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonSaveData;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonVerifier;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.NotNull;

/**
 * Operator and soak-test tools for staged dungeon jobs: {@code /dungeondebug jobs|retry|cancel} and
 * the crash-window helpers {@code build|saveprogress|savechunks|verify}.
 */
public enum DungeonDebugCommand {
    ;

    public static void initialize(final @NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("dungeondebug")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(literal("jobs").executes(context -> jobs(context.getSource())))
                        .then(
                                literal("retry")
                                        .then(
                                                argument("job", StringArgumentType.word())
                                                        .executes(
                                                                context ->
                                                                        retry(
                                                                                context.getSource(),
                                                                                job(context)))))
                        .then(
                                literal("cancel")
                                        .then(
                                                argument("job", StringArgumentType.word())
                                                        .executes(
                                                                context ->
                                                                        cancel(
                                                                                context.getSource(),
                                                                                job(context)))))
                        .then(
                                literal("build")
                                        .then(
                                                argument("theme", IdentifierArgument.id())
                                                        .suggests(
                                                                SuggestionProviders.cast(
                                                                        ModSuggestionProviders
                                                                                .DUNGEON_THEMES))
                                                        .then(
                                                                argument(
                                                                                "tier",
                                                                                IntegerArgumentType
                                                                                        .integer(
                                                                                                1,
                                                                                                EnumDungeonTier
                                                                                                        .values()
                                                                                                        .length))
                                                                        .then(
                                                                                argument(
                                                                                                "depth",
                                                                                                IntegerArgumentType
                                                                                                        .integer(
                                                                                                                1,
                                                                                                                JigsawStructure
                                                                                                                        .MAX_DEPTH))
                                                                                        .executes(
                                                                                                context ->
                                                                                                        build(
                                                                                                                context
                                                                                                                        .getSource(),
                                                                                                                IdentifierArgument
                                                                                                                        .getId(
                                                                                                                                context,
                                                                                                                                "theme"),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "tier"),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "depth")))))))
                        .then(
                                literal("saveprogress")
                                        .executes(context -> saveProgress(context.getSource())))
                        .then(
                                literal("savechunks")
                                        .executes(context -> saveChunks(context.getSource())))
                        .then(literal("verify").executes(context -> verify(context.getSource()))));
    }

    private static @NotNull UUID job(final @NotNull CommandContext<CommandSourceStack> context) {
        return UUID.fromString(StringArgumentType.getString(context, "job"));
    }

    private static int jobs(final @NotNull CommandSourceStack source) {
        final ServerLevel level = source.getLevel();
        final List<JobView> jobs = StagedDungeonGenerationManager.jobs(level);
        final List<String> unreadable = StagedDungeonGenerationManager.unreadableJobs(level);
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Staged dungeon jobs: %d, unreadable records: %d."
                                        .formatted(jobs.size(), unreadable.size())),
                false);
        for (final JobView job : jobs) {
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "%s %s %d/%d %s%s"
                                            .formatted(
                                                    job.id(),
                                                    job.state(),
                                                    job.placedPieces(),
                                                    job.totalPieces(),
                                                    job.bounds(),
                                                    job.failure() == null
                                                            ? ""
                                                            : " - " + job.failure())),
                    false);
        }
        for (final String error : unreadable) {
            source.sendSuccess(() -> Component.literal("unreadable: " + error), false);
        }
        return jobs.size() + unreadable.size();
    }

    private static int retry(final @NotNull CommandSourceStack source, final @NotNull UUID id) {
        if (!StagedDungeonGenerationManager.retry(source.getLevel(), id)) {
            source.sendFailure(Component.literal("No failed job " + id + " in this level."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Retrying " + id + "."), true);
        return 1;
    }

    private static int cancel(final @NotNull CommandSourceStack source, final @NotNull UUID id) {
        if (!StagedDungeonGenerationManager.cancel(source.getLevel(), id)) {
            source.sendFailure(Component.literal("No running job " + id + " in this level."));
            return 0;
        }
        source.sendSuccess(
                () -> Component.literal("Cancelled " + id + "; its chunk tickets are released."),
                true);
        return 1;
    }

    /** Schedules a dungeon whose record stays after completion, so {@code verify} can check it. */
    private static int build(
            final @NotNull CommandSourceStack source,
            final @NotNull Identifier themeId,
            final int tierNumber,
            final int depth) {
        final EnumDungeonTheme theme = GenerateDungeonCommand.getTheme(themeId);
        if (theme == null) {
            source.sendFailure(Component.literal("Invalid dungeon theme!"));
            return 0;
        }
        final EnumDungeonTier tier = GenerateDungeonCommand.getTier(tierNumber);
        final BlockPos pos = BlockPos.containing(source.getPosition());
        final Optional<StagedDungeonLayout> layout =
                GenerateDungeonCommand.compileLayout(source.getLevel(), theme, tier, depth, pos);
        if (layout.isEmpty()) {
            source.sendFailure(Component.literal("Failed to compile dungeon layout."));
            return 0;
        }
        final StagedDungeonGenerationManager.EnqueueResult result =
                StagedDungeonGenerationManager.enqueue(
                        source.getLevel(),
                        layout.get(),
                        LiquidSettings.IGNORE_WATERLOGGING,
                        JobOptions.DEFAULT);
        if (!result.accepted()) {
            source.sendFailure(Component.literal("Rejected: " + result.rejection()));
            return 0;
        }
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Building %s with %d pieces in %s."
                                        .formatted(
                                                result.id(),
                                                layout.get().pieces().size(),
                                                layout.get().boundingBox())),
                true);
        return layout.get().pieces().size();
    }

    /**
     * Writes this level's saved data, including the staged job record, but not its chunks, so the
     * record is ahead of the chunks on disk. It goes through the level's data storage, which orders
     * the write after any autosave still in flight.
     */
    private static int saveProgress(final @NotNull CommandSourceStack source) {
        final ServerLevel level = source.getLevel();
        final StagedDungeonSaveData data = level.getDataStorage().get(StagedDungeonSaveData.TYPE);
        if (data == null) {
            source.sendFailure(Component.literal("This level has no staged dungeon record."));
            return 0;
        }
        data.setDirty();
        level.getDataStorage().scheduleSave().join();
        final Path file =
                StagedDungeonSaveData.TYPE
                        .id()
                        .withSuffix(".dat")
                        .resolveAgainst(
                                DimensionType.getStorageFolder(
                                                level.dimension(),
                                                level.getServer().getWorldPath(LevelResource.ROOT))
                                        .resolve("data"));
        source.sendSuccess(() -> Component.literal("Wrote " + file + "."), true);
        return 1;
    }

    /**
     * Saves this level's chunks only (not the staged job record), so the chunks are ahead of the
     * record on disk.
     */
    private static int saveChunks(final @NotNull CommandSourceStack source) {
        source.getLevel().getChunkSource().save(true);
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Saved the chunks of "
                                        + source.getLevel().dimension().identifier()
                                        + "."),
                true);
        return 1;
    }

    private static int verify(final @NotNull CommandSourceStack source) {
        final List<StagedDungeonVerifier.Report> reports =
                StagedDungeonVerifier.verifyAll(source.getLevel());
        int failures = 0;
        for (final StagedDungeonVerifier.Report report : reports) {
            if (!report.ok()) {
                failures++;
            }
            source.sendSuccess(() -> Component.literal(report.toString()), false);
        }
        final int checked = reports.size();
        final int failed = failures;
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Verified %d job(s): %d failed.".formatted(checked, failed)),
                false);
        return failures == 0 ? Math.max(1, checked) : 0;
    }
}
