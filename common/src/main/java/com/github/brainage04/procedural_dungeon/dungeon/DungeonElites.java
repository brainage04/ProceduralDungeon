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

public final class DungeonElites {
    public static final int LOOT_KILLS_PER_SPAWNER = 3;

    private static final @NotNull Map<ResourceKey<Level>, Map<Long, Integer>> PAID =
            new HashMap<>();

    private DungeonElites() {}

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
        final EnumDungeonTheme theme = EnumDungeonTheme.find(parts[0]).orElse(null);
        if (theme == null) {
            return;
        }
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
                                        theme.getSerializedName(),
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

    public static int lootRolls(final int tier) {
        final long deep = Math.max(0L, (long) tier - EnumDungeonTier.values().length);
        return (int) Math.min(Integer.MAX_VALUE, 1L + (deep + 1L) / 2L);
    }

    public static void clear() {
        PAID.clear();
    }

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
