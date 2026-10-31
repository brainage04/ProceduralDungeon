package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/**
 * What an elite leaves behind: twice the experience, and one guaranteed extra roll of its theme's
 * hallway loot at its own tier, so killing one is worth the extra health it carries.
 *
 * <p>An elite's tag holds its theme and tier (see {@link DungeonMobEffects}), because a spawner mob
 * otherwise knows neither: the spawner is rebuilt from a processor list that names only the theme,
 * and the tier rides in the entity tag beside it.
 */
public final class DungeonElites {
    private DungeonElites() {}

    /**
     * Pays out an elite's extra experience and loot, as vanilla pays a mob's own: only when a
     * player killed it, and only while mob drops are on. Called from the death hook.
     */
    public static void onDeath(ServerLevel level, Mob mob, DamageSource source) {
        String tag = DungeonMobEffects.eliteTag(mob);
        if (tag == null
                || mob.getLastHurtByPlayerMemoryTime() <= 0
                || !level.getGameRules().get(GameRules.MOB_DROPS)) {
            return;
        }
        int split = tag.lastIndexOf('|');
        String theme = split < 0 ? tag : tag.substring(0, split);
        int tier = 1;
        if (split >= 0) {
            try {
                tier = Integer.parseInt(tag.substring(split + 1));
            } catch (NumberFormatException ignored) {
                tier = 1;
            }
        }
        ExperienceOrb.award(
                level, mob.position(), mob.getExperienceReward(level, source.getEntity()));
        Identifier id =
                Identifier.fromNamespaceAndPath(
                        ProceduralDungeon.MOD_ID,
                        "hallway_loot/%s/tier_%d"
                                .formatted(
                                        theme, Math.clamp(tier, 1, DungeonTier.values().length)));
        LootTable table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        LootParams params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
        for (ItemStack stack : table.getRandomItems(params)) {
            if (!stack.isEmpty()) {
                Block.popResource(level, mob.blockPosition(), stack);
            }
        }
    }
}
