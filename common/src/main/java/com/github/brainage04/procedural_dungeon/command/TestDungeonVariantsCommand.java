package com.github.brainage04.procedural_dungeon.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.github.brainage04.procedural_dungeon.test.DungeonVariantSmokeTester;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.LongArgument;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

public enum TestDungeonVariantsCommand {
    ;

    private static final int MIN_SPACING = 64;
    private static final int MAX_SPACING = 1024;

    public static int execute(
            final @NotNull CommandSourceStack source,
            final int count,
            final int spacing,
            final long seed)
            throws CommandSyntaxException {
        final DungeonVariantSmokeTester.Result result =
                DungeonVariantSmokeTester.placeRandomVariants(
                        source.withSuppressedOutput(), count, spacing, seed);

        source.sendSuccess(
                () ->
                        Component.literal(
                                "Placed %d procedural dungeon variant(s) with seed %d and spacing %d."
                                        .formatted(result.attempted(), seed, spacing)),
                true);

        return result.attempted();
    }

    public static void initialize(final @NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("testdungeonvariants")
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .executes(
                                context ->
                                        execute(
                                                context.getSource(),
                                                DungeonVariantSmokeTester.DEFAULT_COUNT,
                                                DungeonVariantSmokeTester.DEFAULT_SPACING,
                                                DungeonVariantSmokeTester.DEFAULT_SEED))
                        .then(
                                argument(
                                                "count",
                                                IntegerArgument.integer(
                                                        1,
                                                        DungeonVariantSmokeTester.getVariantKeys()
                                                                .size()))
                                        .executes(
                                                context ->
                                                        execute(
                                                                context.getSource(),
                                                                IntegerArgument.getInteger(
                                                                        context, "count"),
                                                                DungeonVariantSmokeTester
                                                                        .DEFAULT_SPACING,
                                                                DungeonVariantSmokeTester
                                                                        .DEFAULT_SEED))
                                        .then(
                                                argument(
                                                                "spacing",
                                                                IntegerArgument.integer(
                                                                        MIN_SPACING, MAX_SPACING))
                                                        .executes(
                                                                context ->
                                                                        execute(
                                                                                context.getSource(),
                                                                                IntegerArgument
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "count"),
                                                                                IntegerArgument
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "spacing"),
                                                                                DungeonVariantSmokeTester
                                                                                        .DEFAULT_SEED))
                                                        .then(
                                                                argument(
                                                                                "seed",
                                                                                LongArgument
                                                                                        .longArg())
                                                                        .executes(
                                                                                context ->
                                                                                        execute(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                IntegerArgument
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "count"),
                                                                                                IntegerArgument
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "spacing"),
                                                                                                LongArgument
                                                                                                        .getLong(
                                                                                                                context,
                                                                                                                "seed")))))));
    }
}
