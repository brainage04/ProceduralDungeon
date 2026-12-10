package com.github.brainage04.procedural_dungeon.platform.mixin.world.entity;

import com.github.brainage04.procedural_dungeon.api.impl.DungeonEvents;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonElites;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.enchantment.DungeonKillEffects;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import com.github.brainage04.procedural_dungeon.lock.PuzzleWrongAnswers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    /**
     * A mob of a tier past the built tiers hits harder, with its own blows and its projectiles
     * alike: vanilla's arrow damage does not read the shooter's attack damage attribute
     * (AbstractArrow.java:716-717), so the scale applies to the hit itself.
     */
    @ModifyVariable(
            method =
                    "hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At("HEAD"),
            argsOnly = true)
    private float hurtServer$deepTierDamage(
            final float damage,
            final @NotNull ServerLevel level,
            final @NotNull DamageSource source) {
        return DungeonMobEffects.scaledDamage(source, damage);
    }

    /**
     * A deep mob's armour counts as much as it asked for, past vanilla's 30-point attribute and
     * 20-point reduction ({@link DungeonMobEffects#damageAfterArmour}). Vanilla only reaches this
     * call for a hit armour reduces (LivingEntity.java:1907-1910).
     */
    @WrapOperation(
            method = "getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/damagesource/DamageSource;FF)F"))
    private float getDamageAfterArmorAbsorb$deepArmour(
            final @NotNull LivingEntity victim,
            final float damage,
            final @NotNull DamageSource source,
            final float armour,
            final float toughness,
            final @NotNull Operation<Float> original) {
        if (victim instanceof Mob mob && DungeonMobEffects.deepArmour(mob)) {
            return DungeonMobEffects.damageAfterArmour(mob, damage, source, toughness);
        }
        return original.call(victim, damage, source, armour, toughness);
    }

    /**
     * A guardian or deep mob whose scaling asked for more health than vanilla's attribute holds
     * loses health in proportion ({@link DungeonMobEffects#damageTakenScale}). The scale applies to
     * the health actuallyHurt takes once armour, enchantments and absorption have had their share,
     * at its one setHealth call, which vanilla (LivingEntity.java:1973) and NeoForge 26.3.0.99's
     * patch of the method both keep.
     */
    @ModifyArg(
            method =
                    "actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private float actuallyHurt$scaledPastAttributeCaps(final float health) {
        final LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Mob mob)) {
            return health;
        }
        final float scale = DungeonMobEffects.damageTakenScale(mob);
        if (scale == 1.0F) {
            return health;
        }
        final float before = self.getHealth();
        return before - (before - health) * scale;
    }

    // After NeoForge's cancellable death event, so cancelled deaths trigger nothing.
    @Inject(
            method = "die",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;handleKillingBlow()V"))
    private void die$killEffects(
            final @NotNull DamageSource source, final @NotNull CallbackInfo ci) {
        final LivingEntity victim = (LivingEntity) (Object) this;
        if (victim.level() instanceof ServerLevel level) {
            DungeonKillEffects.onKill(level, victim, source);
            if (victim instanceof Mob mob) {
                DungeonElites.onDeath(level, mob, source);
                EnumDungeonGuardian.of(mob)
                        .ifPresent(
                                guardian -> {
                                    GuardianCombat.forget(mob);
                                    DungeonEvents.guardianKilled(
                                            level,
                                            mob,
                                            victim.getKillCredit() instanceof ServerPlayer player
                                                    ? player
                                                    : null,
                                            guardian.boss());
                                });
            }
        }
    }

    /**
     * Reports every hit a guardian survives, so it can answer a party that keeps outside its own
     * reach. The hit is read once it has landed, so a refused or absorbed hit counts for nothing.
     */
    @Inject(
            method =
                    "hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At("RETURN"))
    private void hurtServer$guardianTookAHit(
            final @NotNull ServerLevel level,
            final @NotNull DamageSource source,
            final float damage,
            final @NotNull CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ()) {
            return;
        }
        if ((Object) this instanceof Mob mob
                && source.getEntity() instanceof LivingEntity attacker) {
            GuardianCombat.recordHit(level, mob, attacker);
        }
    }

    /**
     * A wrong-answer wave mob is a cost, not a reward: it drops no loot and awards no experience,
     * so a party cannot farm a submit button. Cancelling this method also cancels the experience
     * orb it would award.
     */
    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
    private void dropAllDeathLoot$noWaveLoot(
            final @NotNull ServerLevel level,
            final @NotNull DamageSource source,
            final @NotNull CallbackInfo ci) {
        final LivingEntity victim = (LivingEntity) (Object) this;
        if (victim.entityTags().contains(PuzzleWrongAnswers.TAG)) {
            ci.cancel();
        }
    }
}
