package com.github.brainage04.procedural_dungeon.guardian;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.impl.DungeonEvents;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.rule.DungeonGameRules;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.NotNull;

public enum EnumDungeonGuardian {
    BOSS("boss", EntityTypes.WITHER_SKELETON, "Dungeon Warden", 60.0, 40.0, true, 1.0),
    MINIBOSS("miniboss", EntityTypes.VINDICATOR, "Dungeon Sentinel", 30.0, 15.0, false, 0.8);

    public static final @NotNull String TAG = ProceduralDungeon.MOD_ID + ".guardian";

    public static final @NotNull String HOME_TAG_PREFIX =
            ProceduralDungeon.MOD_ID + ".guardian_home=";

    public static final @NotNull String TIER_TAG_PREFIX =
            ProceduralDungeon.MOD_ID + ".guardian_tier=";

    public static final double ATTACK_PER_DEEP_TIER = 1.0;

    private static final double BLOCK_CENTER_OFFSET = 0.5;
    private static final @NotNull Identifier DEEP_ATTACK_ID =
            ProceduralDungeon.of("guardian_deep_tier_attack");

    private final @NotNull String name;
    private final @NotNull EntityType<? extends Mob> type;
    private final @NotNull String displayName;
    private final double baseHealth;
    private final double healthPerTier;
    private final boolean armored;
    private final double knockbackResistance;

    EnumDungeonGuardian(
            final @NotNull String name,
            final @NotNull EntityType<? extends Mob> type,
            final @NotNull String displayName,
            final double baseHealth,
            final double healthPerTier,
            final boolean armored,
            final double knockbackResistance) {
        this.name = name;
        this.type = type;
        this.displayName = displayName;
        this.baseHealth = baseHealth;
        this.healthPerTier = healthPerTier;
        this.armored = armored;
        this.knockbackResistance = knockbackResistance;
    }

    public double knockbackResistance() {
        return this.knockbackResistance;
    }

    public @NotNull String marker() {
        return ProceduralDungeon.of(this.name).toString();
    }

    public static @NotNull Optional<EnumDungeonGuardian> fromMarker(
            final @NotNull String metadata) {
        for (final EnumDungeonGuardian guardian : values()) {
            if (guardian.marker().equals(metadata)) {
                return Optional.of(guardian);
            }
        }
        return Optional.empty();
    }

    public static @NotNull Optional<EnumDungeonGuardian> of(final @NotNull Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return Optional.empty();
        }
        for (final EnumDungeonGuardian guardian : values()) {
            if (guardian.type == mob.getType()) {
                return Optional.of(guardian);
            }
        }
        return Optional.empty();
    }

    public boolean boss() {
        return this == BOSS;
    }

    public double maxHealth(final int tier) {
        return this.baseHealth + this.healthPerTier * tier;
    }

    public static double attackBonus(final int tier) {
        return ATTACK_PER_DEEP_TIER * Math.max(0, tier - EnumDungeonTier.values().length);
    }

    public static double attackBonus(final @NotNull Mob guardian) {
        final AttributeInstance damage = guardian.getAttribute(Attributes.ATTACK_DAMAGE);
        final AttributeModifier modifier =
                damage == null ? null : damage.getModifier(DEEP_ATTACK_ID);
        return modifier == null ? 0.0 : modifier.amount();
    }

    public @NotNull Optional<Mob> spawn(
            final @NotNull ServerLevelAccessor level,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final int requestedTier) {
        final Mob mob = this.type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob == null) {
            return Optional.empty();
        }

        final int tierNumber = Math.max(1, requestedTier);
        final EnumDungeonTier gear =
                EnumDungeonTier.values()[Math.min(tierNumber, EnumDungeonTier.values().length) - 1];
        final float yaw = rotation.rotate(Direction.NORTH).toYRot();
        mob.snapTo(
                pos.getX() + BLOCK_CENTER_OFFSET,
                pos.getY(),
                pos.getZ() + BLOCK_CENTER_OFFSET,
                yaw,
                0.0F);
        mob.setYHeadRot(yaw);
        mob.finalizeSpawn(
                level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);

        final AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(this.maxHealth(tierNumber));
        }
        final AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null && attackBonus(tierNumber) > 0.0) {
            attack.addOrReplacePermanentModifier(
                    new AttributeModifier(
                            DEEP_ATTACK_ID,
                            attackBonus(tierNumber),
                            AttributeModifier.Operation.ADD_VALUE));
        }
        final AttributeInstance resistance = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (resistance != null) {
            resistance.setBaseValue(this.knockbackResistance);
        }
        mob.setHealth(mob.getMaxHealth());
        equip(mob, EquipmentSlot.MAINHAND, gear.sword);
        if (this.armored) {
            equip(mob, EquipmentSlot.HEAD, gear.helmet);
            equip(mob, EquipmentSlot.CHEST, gear.chestplate);
            equip(mob, EquipmentSlot.LEGS, gear.leggings);
            equip(mob, EquipmentSlot.FEET, gear.boots);
        }
        mob.setCustomName(Component.literal(this.displayName));
        mob.setCustomNameVisible(
                level.getLevel().getGameRules().get(DungeonGameRules.GUARDIAN_NAME_TAGS));
        mob.setPersistenceRequired();
        mob.addTag(TAG);
        mob.addTag(HOME_TAG_PREFIX + pos.asLong());
        mob.addTag(TIER_TAG_PREFIX + tierNumber);
        level.addFreshEntityWithPassengers(mob);
        DungeonEvents.guardianSpawned(level.getLevel(), mob, this.boss());
        if (this.boss()) {
            GuardianBossBar.adopt(level.getLevel(), mob);
        }
        return Optional.of(mob);
    }

    public static @NotNull Optional<BlockPos> home(final @NotNull Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return Optional.empty();
        }
        for (final String tag : mob.entityTags()) {
            if (tag.startsWith(HOME_TAG_PREFIX)) {
                try {
                    return Optional.of(
                            BlockPos.of(Long.parseLong(tag.substring(HOME_TAG_PREFIX.length()))));
                } catch (NumberFormatException ignored) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    public static int tier(final @NotNull Mob mob) {
        if (!mob.entityTags().contains(TAG)) {
            return 1;
        }
        for (final String tag : mob.entityTags()) {
            if (tag.startsWith(TIER_TAG_PREFIX)) {
                try {
                    return Integer.parseInt(tag.substring(TIER_TAG_PREFIX.length()));
                } catch (NumberFormatException ignored) {
                    return 1;
                }
            }
        }
        return 1;
    }

    private static void equip(
            final @NotNull Mob mob, final @NotNull EquipmentSlot slot, final @NotNull Item item) {
        mob.setItemSlot(slot, new ItemStack(item));
        mob.setDropChance(slot, 0.0F);
    }
}
