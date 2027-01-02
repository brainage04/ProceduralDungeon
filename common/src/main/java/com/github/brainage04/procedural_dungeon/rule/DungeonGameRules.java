package com.github.brainage04.procedural_dungeon.rule;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.mojang.serialization.Codec;
import java.util.function.BiConsumer;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import org.jetbrains.annotations.NotNull;

public enum DungeonGameRules {
    ;

    public static final @NotNull GameRule<Boolean> NATURAL_GENERATION =
            bool(GameRuleCategory.SPAWNING);

    public static final @NotNull GameRule<Boolean> GRINDSTONE_SALVAGE =
            bool(GameRuleCategory.PLAYER);

    public static final @NotNull GameRule<Boolean> GUARDIAN_NAME_TAGS =
            bool(GameRuleCategory.MOBS, false);

    public static void register(final @NotNull BiConsumer<Identifier, GameRule<?>> registry) {
        registry.accept(ProceduralDungeon.of("natural_generation"), NATURAL_GENERATION);
        registry.accept(ProceduralDungeon.of("grindstone_salvage"), GRINDSTONE_SALVAGE);
        registry.accept(ProceduralDungeon.of("guardian_name_tags"), GUARDIAN_NAME_TAGS);
    }

    private static @NotNull GameRule<Boolean> bool(final @NotNull GameRuleCategory category) {
        return bool(category, true);
    }

    private static @NotNull GameRule<Boolean> bool(
            final @NotNull GameRuleCategory category, final boolean defaultValue) {
        return new GameRule<>(
                category,
                GameRuleType.BOOL,
                BooleanArgument.INSTANCE,
                GameRuleTypeVisitor::visitBoolean,
                Codec.BOOL,
                value -> value ? 1 : 0,
                defaultValue,
                FeatureFlagSet.of());
    }
}
