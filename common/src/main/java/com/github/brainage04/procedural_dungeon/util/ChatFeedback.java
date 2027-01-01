package com.github.brainage04.procedural_dungeon.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/** The mod's chat messages, each with the mod label in gray. */
public final class ChatFeedback {
    public static final @NotNull String LABEL = "[ProceduralDungeon] ";

    private ChatFeedback() {}

    public static @NotNull Component info(final @NotNull String message) {
        return prefixed(ChatFormatting.WHITE, message);
    }

    public static @NotNull Component success(final @NotNull String message) {
        return prefixed(ChatFormatting.GREEN, message);
    }

    public static @NotNull Component error(final @NotNull String message) {
        return prefixed(ChatFormatting.RED, message);
    }

    private static @NotNull Component prefixed(
            final @NotNull ChatFormatting formatting, final @NotNull String message) {
        return Component.literal(LABEL)
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(message).withStyle(formatting));
    }
}
