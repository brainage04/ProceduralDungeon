package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import org.jetbrains.annotations.NotNull;

/**
 * What an elite leaves behind: twice the experience, and an extra roll of its theme's hallway loot
 * at its own tier, so killing one is worth the extra health it carries.
 *
 * <p>An elite's tag holds its theme, its tier and the spawner it came from (see {@link
 * DungeonMobEffects}), because a spawner mob otherwise knows none of them: the spawner is rebuilt
 * from a processor list that names only the theme, and the tier rides in the entity tag beside it.
 *
 * <p>The extra loot is capped, because a spawner never runs out: at most {@link
 * #LOOT_KILLS_PER_SPAWNER} kills pay it per spawner, and the experience is not capped. A tier-5
 * spawner casts five mobs every 100 to 200 ticks, one in twelve of them an elite, so without the
 * cap a party killing as fast as they spawn would collect about three rolls a minute for as long as
 * it stayed. With it a spawner pays three rolls in all: at most three in its first minute, none
 * after, until the server restarts. The budget is kept in memory and starts again with the server;
 * a level that no longer exists loses its own.
 */
public final class DungeonElites {
    /** Kills of one spawner's elites that pay the extra loot roll. */
    public static final int LOOT_KILLS_PER_SPAWNER = 3;

    /** The loot kills each spawner has paid, by the level it is in. */
    private static final @NotNull Map<ResourceKey<Level>, Map<Long, Integer>> PAID =
            new HashMap<>();

    private DungeonElites() {}

    /**
     * Pays out an elite's extra experience and loot, as vanilla pays a mob's own: only when a
     * player killed it, and only while mob drops are on. Called from the death hook.
     */
    public static void onDeath(
            final @NotNull ServerLevel level,
            final @NotNull Mob mob,
            final @NotNull DamageSource source) {
        final String tag = DungeonMobEffects.eliteTag(mob);
        if (tag == null
                || mob.getLastHurtByPlayerMemoryTime() <= 0
                || !level.getGameRules().get(GameRules.MOB_DROPS)) {
            return;
        }
        final String[] parts = tag.split("\\|");
        final String theme = parts[0];
        final int tier = parts.length > 1 ? parseInt(parts[1], 1) : 1;
        final long spawner =
                parts.length > 2 ? parseLong(parts[2], Long.MIN_VALUE) : Long.MIN_VALUE;
        ExperienceOrb.award(
                level, mob.position(), mob.getExperienceReward(level, source.getEntity()));
        if (!takeLootKill(level.getServer(), level.dimension(), spawner)) {
            return;
        }
        final Identifier id =
                Identifier.fromNamespaceAndPath(
                        ProceduralDungeon.MOD_ID,
                        "hallway_loot/%s/tier_%d"
                                .formatted(
                                        theme,
                                        Math.clamp(tier, 1, EnumDungeonTier.values().length)));
        final ResourceKey<LootTable> table =
                DungeonSwitches.eliteLoot(level, ResourceKey.create(Registries.LOOT_TABLE, id));
        final LootTable loot = level.getServer().reloadableRegistries().getLootTable(table);
        final LootParams params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
        for (int roll = 0; roll < lootRolls(tier); roll++) {
            for (final ItemStack stack : loot.getRandomItems(params)) {
                if (!stack.isEmpty()) {
                    Block.popResource(level, mob.blockPosition(), stack);
                }
            }
        }
    }

    /**
     * Rolls of the hallway table an elite of {@code tier} drops: one up to the last tier with
     * tables of its own, whose table a deeper elite rolls, then one more every two tiers past it,
     * with no top.
     */
    public static int lootRolls(final int tier) {
        return 1 + (Math.max(0, tier - EnumDungeonTier.values().length) + 1) / 2;
    }

    /** Forgets what every spawner has paid, when the server stops. */
    public static void clear() {
        PAID.clear();
    }

    /**
     * Counts one loot kill for {@code spawner} in {@code dimension} and answers whether it still
     * pays. An elite whose mark names no spawner pays nothing extra.
     *
     * <p>An embedder may open a fresh dimension for every run, so a level's budget is dropped as
     * soon as another level starts one and the first no longer exists. Public for the tests.
     */
    public static boolean takeLootKill(
            final @NotNull MinecraftServer server,
            final @NotNull ResourceKey<Level> dimension,
            final long spawner) {
        if (spawner == Long.MIN_VALUE) {
            return false;
        }
        if (!PAID.containsKey(dimension)) {
            PAID.keySet().removeIf(known -> server.getLevel(known) == null);
        }
        final Map<Long, Integer> paid = PAID.computeIfAbsent(dimension, key -> new HashMap<>());
        final int kills = paid.getOrDefault(spawner, 0);
        if (kills >= LOOT_KILLS_PER_SPAWNER) {
            return false;
        }
        paid.put(spawner, kills + 1);
        return true;
    }

    /** How many levels have a loot budget on record. Public for the tests. */
    public static int paidLevels() {
        return PAID.size();
    }

    private static int parseInt(final @NotNull String text, final int fallback) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long parseLong(final @NotNull String text, final long fallback) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
