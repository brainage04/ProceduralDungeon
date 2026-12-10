package com.github.brainage04.procedural_dungeon.enchantment;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.NotNull;

/**
 * Applies the {@link DungeonEnchantments#NOVAS} when a living entity dies to a weapon carrying
 * them.
 */
public enum DungeonKillEffects {
    ;

    private static final int NOVA_PARTICLES_PER_SQ_BLOCK = 6;
    private static final double VICTIM_MID_HEIGHT_FACTOR = 0.5;
    private static final double NOVA_PARTICLE_Y_SPREAD = 0.5;
    private static final double NOVA_PARTICLE_SPEED = 0.02;

    public static void onKill(
            final @NotNull ServerLevel level,
            final @NotNull LivingEntity victim,
            final @NotNull DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity killer)) {
            return;
        }
        ItemStack weapon = source.getWeaponItem();
        if (weapon == null || weapon.isEmpty()) {
            weapon = killer.getMainHandItem();
        }
        final ItemEnchantments enchantments =
                weapon.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (final DungeonEnchantments.Nova nova : DungeonEnchantments.NOVAS) {
            final int enchantmentLevel = levelOf(enchantments, nova);
            if (enchantmentLevel > 0) {
                burst(level, victim, killer, nova, enchantmentLevel);
            }
        }
    }

    private static int levelOf(
            final @NotNull ItemEnchantments enchantments,
            final @NotNull DungeonEnchantments.Nova nova) {
        for (final Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            if (entry.getKey().is(nova.key())) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    private static void burst(
            final @NotNull ServerLevel level,
            final @NotNull LivingEntity victim,
            final @NotNull LivingEntity killer,
            final @NotNull DungeonEnchantments.Nova nova,
            final int enchantmentLevel) {
        final double radius = DungeonEnchantments.Nova.radius(enchantmentLevel);
        final int seconds = DungeonEnchantments.Nova.seconds(enchantmentLevel);
        for (final LivingEntity target :
                level.getEntitiesOfClass(
                        LivingEntity.class,
                        victim.getBoundingBox().inflate(radius),
                        entity ->
                                entity != victim
                                        && entity.isAlive()
                                        && !(entity instanceof ArmorStand)
                                        && entity.distanceToSqr(victim) <= radius * radius
                                        && !DungeonAllies.spares(killer, entity))) {
            if (nova.ignites()) {
                target.igniteForSeconds(seconds);
            }
            for (final Holder<MobEffect> effect : nova.effects()) {
                target.addEffect(
                        new MobEffectInstance(
                                effect,
                                seconds * SharedConstants.TICKS_PER_SECOND,
                                enchantmentLevel - 1),
                        killer);
            }
        }
        final int particles = (int) (radius * radius * NOVA_PARTICLES_PER_SQ_BLOCK);
        level.sendParticles(
                nova.particle(),
                victim.getX(),
                victim.getY(VICTIM_MID_HEIGHT_FACTOR),
                victim.getZ(),
                particles,
                radius / 2,
                NOVA_PARTICLE_Y_SPREAD,
                radius / 2,
                NOVA_PARTICLE_SPEED);
        level.playSound(
                null,
                victim.getX(),
                victim.getY(),
                victim.getZ(),
                nova.sound(),
                SoundSource.PLAYERS,
                1.0F,
                1.0F);
    }
}
