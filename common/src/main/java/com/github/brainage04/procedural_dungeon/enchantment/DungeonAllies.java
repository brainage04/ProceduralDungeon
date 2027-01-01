package com.github.brainage04.procedural_dungeon.enchantment;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DungeonAllies {
    private static final @NotNull ThreadLocal<LivingEntity> BLAST_OWNER = new ThreadLocal<>();

    private DungeonAllies() {}

    public static boolean spares(final @NotNull LivingEntity owner, final @NotNull Entity target) {
        if (target == owner || target.isAlliedTo(owner) || owner.isAlliedTo(target)) {
            return true;
        }
        return owner instanceof Player attacker
                && target instanceof Player victim
                && !attacker.canHarmPlayer(victim);
    }

    public static void beginBlast(final @Nullable LivingEntity owner) {
        BLAST_OWNER.set(owner);
    }

    public static void endBlast() {
        BLAST_OWNER.remove();
    }

    public static boolean sparedByCurrentBlast(final @NotNull Entity target) {
        final LivingEntity owner = BLAST_OWNER.get();
        return owner != null && spares(owner, target);
    }
}
