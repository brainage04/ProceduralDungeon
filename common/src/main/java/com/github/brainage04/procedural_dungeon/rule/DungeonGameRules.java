package com.github.brainage04.procedural_dungeon.rule;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.serialization.Codec;
import java.util.function.BiConsumer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import org.jetbrains.annotations.NotNull;

/**
 * The server-wide switches an operator sets with {@code /gamerule}. Mods that embed Procedural
 * Dungeon narrow them per dimension through {@link DungeonSwitches}.
 */
public enum DungeonGameRules {
    ;

    /**
     * {@code procedural_dungeon:natural_generation}: dungeons generate in new chunks. Chunks that
     * already hold a dungeon start keep it.
     */
    public static final @NotNull GameRule<Boolean> NATURAL_GENERATION =
            bool(GameRuleCategory.SPAWNING);

    /**
     * {@code procedural_dungeon:grindstone_salvage}: a grindstone turns an enchanted item and a
     * book into an enchanted book, and a dungeon item into relic essence.
     */
    public static final @NotNull GameRule<Boolean> GRINDSTONE_SALVAGE =
            bool(GameRuleCategory.PLAYER);

    /**
     * {@code procedural_dungeon:guardian_name_tags}: boss and miniboss guardians carry a name tag
     * every client renders from a distance, through walls. Off, a guardian keeps its custom name
     * (death messages still name it) but has no always-visible tag, so the boss room is not given
     * away before it is entered. Read when a guardian spawns, like its health.
     */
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
                BoolArgumentType.bool(),
                GameRuleTypeVisitor::visitBoolean,
                Codec.BOOL,
                value -> value ? 1 : 0,
                defaultValue,
                FeatureFlagSet.of());
    }
}
