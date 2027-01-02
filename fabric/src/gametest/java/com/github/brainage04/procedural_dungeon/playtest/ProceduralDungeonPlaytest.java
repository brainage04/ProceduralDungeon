package com.github.brainage04.procedural_dungeon.playtest;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.Optional;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ProceduralDungeonPlaytest implements ModInitializer {
    private static final @NotNull String STARTED_TAG = "procedural_dungeon_playtest";

    static boolean enabled() {
        return Boolean.getBoolean("procedural_dungeon.playtest");
    }

    @Override
    public void onInitialize() {
        if (!enabled()) {
            return;
        }
        ServerTickEvents.END_SERVER_TICK.register(server -> PlaytestDungeon.tick());
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> {
                    final ServerPlayer player = handler.getPlayer();
                    if (player.addTag(STARTED_TAG)) {
                        server.execute(
                                () ->
                                        PlaytestDungeon.start(
                                                player,
                                                property("theme")
                                                        .map(ProceduralDungeonPlaytest::theme),
                                                property("tier")
                                                        .map(
                                                                tier ->
                                                                        EnumDungeonTier.values()[
                                                                                Integer.parseInt(
                                                                                                tier)
                                                                                        - 1])));
                    }
                });

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) ->
                        dispatcher.register(
                                literal("playtest")
                                        .requires(
                                                Commands.hasPermission(
                                                        CommandPermissionLevels.LEVEL_GAMEMASTERS))
                                        .executes(
                                                context ->
                                                        run(
                                                                context.getSource(),
                                                                Optional.empty(),
                                                                Optional.empty()))
                                        .then(
                                                argument("theme", StringArgument.word())
                                                        .suggests(
                                                                SuggestionProviders.serverOnly(
                                                                        (server,
                                                                                context,
                                                                                builder) ->
                                                                                SuggestionContext
                                                                                        .suggest(
                                                                                                Arrays
                                                                                                        .stream(
                                                                                                                EnumDungeonTheme
                                                                                                                        .values())
                                                                                                        .map(
                                                                                                                EnumDungeonTheme
                                                                                                                        ::getSerializedName),
                                                                                                builder)))
                                                        .executes(
                                                                context ->
                                                                        run(
                                                                                context.getSource(),
                                                                                Optional.of(
                                                                                        StringArgument
                                                                                                .getString(
                                                                                                        context,
                                                                                                        "theme")),
                                                                                Optional.empty()))
                                                        .then(
                                                                argument(
                                                                                "tier",
                                                                                IntegerArgument
                                                                                        .integer(
                                                                                                1,
                                                                                                EnumDungeonTier
                                                                                                        .values()
                                                                                                        .length))
                                                                        .executes(
                                                                                context ->
                                                                                        run(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                Optional
                                                                                                        .of(
                                                                                                                StringArgument
                                                                                                                        .getString(
                                                                                                                                context,
                                                                                                                                "theme")),
                                                                                                Optional
                                                                                                        .of(
                                                                                                                IntegerArgument
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "tier"))))))));
    }

    private static int run(
            final @NotNull CommandSourceStack source,
            final @NotNull Optional<String> theme,
            final @NotNull Optional<Integer> tier)
            throws CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        final Optional<EnumDungeonTheme> chosenTheme = theme.map(ProceduralDungeonPlaytest::theme);
        if (theme.isPresent() && chosenTheme.isEmpty()) {
            source.sendFailure(Component.literal("Unknown dungeon theme: " + theme.get()));
            return 0;
        }
        return PlaytestDungeon.start(
                        player, chosenTheme, tier.map(value -> EnumDungeonTier.values()[value - 1]))
                ? 1
                : 0;
    }

    private static @Nullable EnumDungeonTheme theme(final @NotNull String name) {
        return Arrays.stream(EnumDungeonTheme.values())
                .filter(theme -> theme.getSerializedName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    private static @NotNull Optional<String> property(final @NotNull String name) {
        return Optional.ofNullable(System.getProperty("procedural_dungeon.playtest." + name))
                .filter(value -> !value.isBlank());
    }
}
