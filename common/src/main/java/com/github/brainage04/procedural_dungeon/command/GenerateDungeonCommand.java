package com.github.brainage04.procedural_dungeon.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonPlanner;
import com.github.brainage04.procedural_dungeon.command.core.ModSuggestionProviders;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayoutCompiler;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum GenerateDungeonCommand {
    ;

    public static int execute(
            final @NotNull CommandSourceStack source,
            final @NotNull Identifier themeId,
            final int tierNumber,
            final int depth)
            throws CommandSyntaxException {
        final EnumDungeonTheme theme = getTheme(themeId);
        if (theme == null) {
            source.sendFailure(Component.literal("Invalid dungeon theme!"));
            return 0;
        }

        final EnumDungeonTier tier = getTier(tierNumber);
        final String key = RegistryKeyUtils.getKeyString(theme, tier);
        final BlockPos pos = BlockPos.containing(source.getPosition());
        final ChunkPos chunkPos = ChunkPos.containing(pos);

        source.sendSuccess(
                () ->
                        Component.literal(
                                "Planning Tier %d %s dungeon at jigsaw depth %d..."
                                        .formatted(tier.tier, theme.getName().getString(), depth)),
                true);

        // The layout compiles on a worldgen worker, as natural generation does, so the command
        // never stalls the tick.
        final ServerLevel level = source.getLevel();
        DungeonPlanner.compileOffThread(
                        level.getServer(),
                        generationContext(level, pos),
                        startPool(level, theme, tier),
                        depth,
                        pos,
                        new JigsawStructure.MaxDistance(tier.maxDistanceFromCenter))
                .whenComplete(
                        (layout, failure) -> {
                            if (failure != null) {
                                ProceduralDungeon.LOGGER.error(
                                        "Failed to compile a {} layout", key, failure);
                                source.sendFailure(
                                        Component.literal(
                                                "Failed to compile dungeon layout: "
                                                        + failure.getMessage()));
                            } else if (layout.isEmpty()) {
                                source.sendFailure(
                                        Component.literal("Failed to compile dungeon layout."));
                            } else {
                                schedule(source, level, key, pos, chunkPos, layout.get());
                            }
                        });
        return depth;
    }

    private static void schedule(
            final @NotNull CommandSourceStack source,
            final @NotNull ServerLevel level,
            final @NotNull String key,
            final @NotNull BlockPos pos,
            final @NotNull ChunkPos chunkPos,
            final @NotNull StagedDungeonLayout layout) {
        final StagedDungeonGenerationManager.EnqueueResult result =
                StagedDungeonGenerationManager.enqueue(
                        level,
                        chunkPos,
                        layout.pieces(),
                        LiquidSettings.IGNORE_WATERLOGGING,
                        layout.lockPlan());
        if (!result.accepted()) {
            source.sendFailure(Component.literal("Dungeon not scheduled: " + result.rejection()));
            return;
        }

        final DungeonLockPlan lockPlan = layout.lockPlan();
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Scheduled %s (job %s) at %d %d %d with %d pieces, %d boss door(s), %d miniboss door(s), %d locked chest(s), and %d key chest(s)."
                                        .formatted(
                                                key,
                                                result.id(),
                                                pos.getX(),
                                                pos.getY(),
                                                pos.getZ(),
                                                layout.pieces().size(),
                                                lockPlan.lockedDoorCount(EnumDungeonKeyType.BOSS),
                                                lockPlan.lockedDoorCount(
                                                        EnumDungeonKeyType.MINIBOSS),
                                                lockPlan.lockedChests().size(),
                                                lockPlan.keySources().size())),
                true);
    }

    /**
     * Compiles the layout {@code /generatedungeon} would place from {@code pos}, without an
     * entrance, on the calling thread.
     */
    public static @NotNull Optional<StagedDungeonLayout> compileLayout(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier,
            final int depth,
            final @NotNull BlockPos pos) {
        return StagedDungeonLayoutCompiler.compile(
                generationContext(level, pos),
                startPool(level, theme, tier),
                Optional.of(Identifier.withDefaultNamespace("start")),
                depth,
                pos,
                Optional.empty(),
                new JigsawStructure.MaxDistance(tier.maxDistanceFromCenter),
                LiquidSettings.IGNORE_WATERLOGGING);
    }

    private static @NotNull Holder<StructureTemplatePool> startPool(
            final @NotNull ServerLevel level,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull EnumDungeonTier tier) {
        final ResourceKey<StructureTemplatePool> poolKey =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        "%s/start".formatted(RegistryKeyUtils.getKeyString(theme, tier)));
        return level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getOrThrow(poolKey);
    }

    /**
     * The context the command compiles in: the level's seed and the start chunk give the random.
     */
    private static Structure.@NotNull GenerationContext generationContext(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final ChunkGenerator chunkGenerator = level.getChunkSource().getGenerator();
        return new Structure.GenerationContext(
                level.registryAccess(),
                chunkGenerator,
                chunkGenerator.getBiomeSource(),
                level.getChunkSource()
                        .randomState()
                        .createClimateSampler(SamplerContext.EMPTY_UNCACHED),
                level.getChunkSource().randomState(),
                level.getStructureTemplateManager(),
                level.getSeed(),
                ChunkPos.containing(pos),
                level,
                ignored -> true);
    }

    public static void initialize(final @NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("generatedungeon")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                argument("theme", IdentifierArgument.id())
                                        .suggests(
                                                SuggestionProviders.cast(
                                                        ModSuggestionProviders.DUNGEON_THEMES))
                                        .then(
                                                argument(
                                                                "tier",
                                                                IntegerArgumentType.integer(
                                                                        1,
                                                                        EnumDungeonTier.values()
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
                                                                                        execute(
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
                                                                                                                "depth")))))));
        dispatcher.register(
                literal("generatedungeonstatus")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(context -> status(context.getSource())));
    }

    private static int status(final @NotNull CommandSourceStack source) {
        final StagedDungeonGenerationManager.Status status =
                StagedDungeonGenerationManager.status(source.getLevel());
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Staged dungeon jobs: %d, pending pieces: %d, failed jobs: %d."
                                        .formatted(
                                                status.jobs(),
                                                status.pendingPieces(),
                                                status.failedJobs())),
                true);
        return status.pendingPieces();
    }

    static @Nullable EnumDungeonTheme getTheme(final @NotNull Identifier id) {
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            if (theme.getId().equals(id)
                    || theme.getSerializedName().equals(id.getPath())
                    || theme.name().equalsIgnoreCase(id.getPath())) {
                return theme;
            }
        }

        return null;
    }

    static @NotNull EnumDungeonTier getTier(final int tierNumber) {
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            if (tier.tier == tierNumber) {
                return tier;
            }
        }

        throw new IllegalArgumentException("Unsupported dungeon tier: " + tierNumber);
    }
}
