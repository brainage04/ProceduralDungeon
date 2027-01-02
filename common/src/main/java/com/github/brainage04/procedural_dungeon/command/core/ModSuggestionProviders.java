package com.github.brainage04.procedural_dungeon.command.core;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.Arrays;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import org.jetbrains.annotations.NotNull;

public enum ModSuggestionProviders {
    ;

    public static final @NotNull SuggestionProvider<CommandSourceStack> DUNGEON_THEMES =
            SuggestionProviders.serverOnly(
                    (server, context, builder) ->
                            SuggestionContext.suggestResource(
                                    Arrays.stream(EnumDungeonTheme.values()),
                                    builder,
                                    EnumDungeonTheme::getId,
                                    EnumDungeonTheme::getName));
}
