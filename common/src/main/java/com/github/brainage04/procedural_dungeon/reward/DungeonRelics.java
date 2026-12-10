package com.github.brainage04.procedural_dungeon.reward;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.enchantment.DungeonEnchantments;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.DeathProtection;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.NotNull;

/**
 * Boss-room rewards found nowhere else: named, unbreakable relics whose enchantments exceed vanilla
 * maximums and whose attribute bonuses stack on top of the base item's own. Everything is vanilla
 * item components, so vanilla clients render them. Attribute bonuses are appended to the base
 * item's own modifiers when the loot rolls.
 */
public enum DungeonRelics {
    ;

    /** The line every Victor's Feast starts its lore with. */
    private static final @NotNull String FEAST_LORE = "Eaten only by those who beat the dungeon.";

    private static final int FEAST_BASE_BUFF_SECONDS = 30;
    private static final int FEAST_BUFF_SECONDS_PER_TIER = 15;

    /** How many seconds a Victor's Feast's Regeneration lasts, whatever the tier. */
    private static final int FEAST_REGENERATION_SECONDS = 10;

    private static final int FEAST_NUTRITION = 10;

    private static final @NotNull List<String> ROMAN_NUMERALS =
            List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    /**
     * Tiers past the built tiers for each step of relic strength: a relic grows at half slope past
     * them (DESIGN.md 3.1, {@code t = 5 + floor((tier - 5) / 2)}).
     */
    public static final int DEEP_TIERS_PER_RELIC_STRENGTH = 2;

    /**
     * The strength a relic of a {@code tier} dungeon is made at: the tier itself up to {@link
     * ProceduralDungeonApi#MAX_BUILT_TIER}, then one more every {@link
     * #DEEP_TIERS_PER_RELIC_STRENGTH} tiers past it, with no top.
     */
    public static int relicStrength(final int tier) {
        final int built = ProceduralDungeonApi.MAX_BUILT_TIER;
        return tier <= built ? tier : built + (tier - built) / DEEP_TIERS_PER_RELIC_STRENGTH;
    }

    /**
     * Every relic a boss chest of {@code tier} can hold, one of which is picked per chest. Their
     * base material is the dungeon tier's own equipment and their bonuses grow with the tier. Each
     * relic also rolls one random affix from its pool; every relic is equally likely whatever the
     * size of its pool.
     */
    public static @NotNull List<Reward> bossRelics(
            final @NotNull EnumDungeonTier tier, final @NotNull HolderLookup.Provider registries) {
        return bossRelics(tier, tier.tier, registries);
    }

    /**
     * As above, for a dungeon of {@code dungeonTier} whose relics are made of {@code tier}'s
     * equipment at {@link #relicStrength}.
     */
    private static @NotNull List<Reward> bossRelics(
            final @NotNull EnumDungeonTier tier,
            final int dungeonTier,
            final @NotNull HolderLookup.Provider registries) {
        final HolderLookup.RegistryLookup<Enchantment> enchantments =
                registries.lookupOrThrow(Registries.ENCHANTMENT);
        final int t = relicStrength(dungeonTier);
        final List<List<Reward>> relics =
                List.of(
                        relic(
                                "wardens_cleaver",
                                "Warden's Cleaver",
                                "Pried from the grip of a dungeon's warden.",
                                tier.axe,
                                t,
                                dungeonTier,
                                Map.of(enchantments.getOrThrow(Enchantments.SHARPNESS), 3 + t),
                                List.of(
                                        new Bonus(
                                                Attributes.ATTACK_DAMAGE,
                                                t,
                                                AttributeModifier.Operation.ADD_VALUE,
                                                EquipmentSlotGroup.MAINHAND)),
                                COMBAT_AFFIXES,
                                EquipmentSlotGroup.MAINHAND),
                        relic(
                                "aegis_of_the_depths",
                                "Aegis of the Depths",
                                "It has turned aside worse than you.",
                                tier.chestplate,
                                t,
                                dungeonTier,
                                Map.of(enchantments.getOrThrow(Enchantments.PROTECTION), 2 + t),
                                List.of(
                                        new Bonus(
                                                Attributes.MAX_HEALTH,
                                                2.0 * t,
                                                AttributeModifier.Operation.ADD_VALUE,
                                                EquipmentSlotGroup.CHEST),
                                        new Bonus(
                                                Attributes.KNOCKBACK_RESISTANCE,
                                                0.05 * t,
                                                AttributeModifier.Operation.ADD_VALUE,
                                                EquipmentSlotGroup.CHEST)),
                                ARMOR_AFFIXES,
                                EquipmentSlotGroup.CHEST),
                        relic(
                                "stridewalkers",
                                "Stridewalkers",
                                "Every stair is a single step.",
                                tier.boots,
                                t,
                                dungeonTier,
                                Map.of(
                                        enchantments.getOrThrow(Enchantments.FEATHER_FALLING),
                                        3 + t),
                                List.of(
                                        new Bonus(
                                                Attributes.MOVEMENT_SPEED,
                                                0.04 * t,
                                                AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                                                EquipmentSlotGroup.FEET),
                                        new Bonus(
                                                Attributes.STEP_HEIGHT,
                                                0.6,
                                                AttributeModifier.Operation.ADD_VALUE,
                                                EquipmentSlotGroup.FEET)),
                                ARMOR_AFFIXES,
                                EquipmentSlotGroup.FEET),
                        relic(
                                "crown_of_the_fallen",
                                "Crown of the Fallen",
                                "Fortune favours whoever wears it next.",
                                tier.helmet,
                                t,
                                dungeonTier,
                                Map.of(
                                        enchantments.getOrThrow(Enchantments.PROTECTION),
                                        1 + t,
                                        enchantments.getOrThrow(Enchantments.RESPIRATION),
                                        3),
                                List.of(
                                        new Bonus(
                                                Attributes.MAX_HEALTH,
                                                t,
                                                AttributeModifier.Operation.ADD_VALUE,
                                                EquipmentSlotGroup.HEAD),
                                        new Bonus(
                                                Attributes.LUCK,
                                                t,
                                                AttributeModifier.Operation.ADD_VALUE,
                                                EquipmentSlotGroup.HEAD)),
                                ARMOR_AFFIXES,
                                EquipmentSlotGroup.HEAD),
                        relic(
                                "delvers_pick",
                                "Delver's Pick",
                                "It remembers every seam it ever opened.",
                                tier.pickaxe,
                                t,
                                dungeonTier,
                                Map.of(
                                        enchantments.getOrThrow(Enchantments.EFFICIENCY),
                                        4 + t,
                                        enchantments.getOrThrow(Enchantments.FORTUNE),
                                        3),
                                List.of(
                                        new Bonus(
                                                Attributes.BLOCK_BREAK_SPEED,
                                                0.1 * t,
                                                AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                                                EquipmentSlotGroup.MAINHAND)),
                                MINING_AFFIXES,
                                EquipmentSlotGroup.MAINHAND),
                        relic(
                                "stormstring",
                                "Stormstring",
                                "Every arrow carries the storm.",
                                Items.BOW,
                                t,
                                dungeonTier,
                                Map.of(
                                        enchantments.getOrThrow(Enchantments.POWER),
                                        3 + t,
                                        enchantments.getOrThrow(DungeonEnchantments.STORMCALLER),
                                        (t + 1) / 2),
                                List.of(),
                                MOBILITY_AFFIXES,
                                EquipmentSlotGroup.MAINHAND),
                        List.of(phylactery()));

        final int weightPerRelic =
                relics.stream().mapToInt(List::size).reduce(1, DungeonRelics::lcm);
        final List<Reward> weighted = new ArrayList<>();
        for (final List<Reward> variants : relics) {
            for (final Reward variant : variants) {
                weighted.add(
                        new Reward(
                                variant.item(),
                                variant.components(),
                                variant.bonuses(),
                                weightPerRelic / variants.size()));
            }
        }
        return List.copyOf(weighted);
    }

    /**
     * A guaranteed boss-room food: a golden carrot that feeds like a feast and grants combat buffs
     * that scale with tier. Its lore names the tier and repeats how long every buff lasts, read
     * from the consumable's own effects, so a feast from a deeper dungeon shows its longer buffs.
     */
    public static @NotNull Reward victorsFeast(final @NotNull EnumDungeonTier tier) {
        return victorsFeast(tier.tier);
    }

    /** As above, for a dungeon of {@code tier}, which may be past the built tiers. */
    public static @NotNull Reward victorsFeast(final int tier) {
        final int seconds = FEAST_BASE_BUFF_SECONDS + FEAST_BUFF_SECONDS_PER_TIER * tier;
        final List<MobEffectInstance> effects =
                List.of(
                        new MobEffectInstance(
                                MobEffects.STRENGTH, SharedConstants.TICKS_PER_SECOND * seconds, 0),
                        new MobEffectInstance(
                                MobEffects.RESISTANCE,
                                SharedConstants.TICKS_PER_SECOND * seconds,
                                0),
                        new MobEffectInstance(
                                MobEffects.FIRE_RESISTANCE,
                                SharedConstants.TICKS_PER_SECOND * seconds,
                                0),
                        new MobEffectInstance(
                                MobEffects.REGENERATION,
                                SharedConstants.TICKS_PER_SECOND * FEAST_REGENERATION_SECONDS,
                                1));
        final Consumable consumable =
                Consumable.builder()
                        .onConsume(new ApplyStatusEffectsConsumeEffect(effects))
                        .build();
        final List<Component> lore = new ArrayList<>();
        lore.add(lore(FEAST_LORE));
        lore.add(
                lore("Tier %d feast".formatted(tier)).copy().withStyle(ChatFormatting.DARK_PURPLE));
        lore.addAll(feastEffectLines(effects));
        lore.add(lore("Effects do not stack with another feast."));
        final DataComponentMap components =
                named("Victor's Feast", FEAST_LORE, Rarity.EPIC)
                        .set(DataComponents.LORE, new ItemLore(List.copyOf(lore)))
                        .set(
                                DataComponents.FOOD,
                                new FoodProperties(
                                        FEAST_NUTRITION, FoodConstants.MAX_SATURATION, true))
                        .set(DataComponents.CONSUMABLE, consumable)
                        .build();
        return new Reward(Items.GOLDEN_CARROT, components);
    }

    /**
     * {@code stack}, rolled from the deepest built tier's boss table, remade for a dungeon of
     * {@code tier} ({@link DeepBossTables}): a relic gets that tier's {@link #relicStrength} and
     * lore with the affix it rolled, a Victor's Feast that tier's buffs. Anything else, a
     * Phylactery included, is returned as it is.
     */
    public static @NotNull ItemStack deepen(
            final @NotNull ItemStack stack,
            final int tier,
            final @NotNull HolderLookup.Provider registries) {
        if (feast(stack)) {
            stack.applyComponents(victorsFeast(tier).components());
            return stack;
        }
        final ItemAttributeModifiers modifiers =
                stack.getOrDefault(
                        DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        Identifier affix = null;
        for (final ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            if (relicBonus(entry.modifier().id())
                    && entry.modifier().id().getPath().contains("/affix/")) {
                affix = entry.modifier().id();
            }
        }
        if (affix == null) {
            return stack;
        }
        final EnumDungeonTier gear =
                EnumDungeonTier.values()[ProceduralDungeonApi.MAX_BUILT_TIER - 1];
        for (final Reward relic : bossRelics(gear, tier, registries)) {
            final Identifier rolled = affix;
            if (!stack.is(relic.item())
                    || relic.bonuses().stream().noneMatch(bonus -> bonus.id().equals(rolled))) {
                continue;
            }
            stack.applyComponents(relic.components());
            ItemAttributeModifiers remade =
                    new ItemAttributeModifiers(
                            modifiers.modifiers().stream()
                                    .filter(entry -> !relicBonus(entry.modifier().id()))
                                    .toList());
            for (final Reward.AttributeBonus bonus : relic.bonuses()) {
                // As the boss table's set_attributes function adds it: its amount is a float.
                remade =
                        remade.withModifierAdded(
                                bonus.attribute(),
                                new AttributeModifier(
                                        bonus.id(), (float) bonus.amount(), bonus.operation()),
                                bonus.slot());
            }
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, remade);
            return stack;
        }
        return stack;
    }

    /** Whether {@code stack} is a Victor's Feast, by the first line of its lore. */
    private static boolean feast(final @NotNull ItemStack stack) {
        if (!stack.is(Items.GOLDEN_CARROT)) {
            return false;
        }
        final List<Component> lines =
                stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
        return !lines.isEmpty() && lines.getFirst().getString().equals(FEAST_LORE);
    }

    /** Whether {@code id} names one of a relic's own bonuses. */
    private static boolean relicBonus(final @NotNull Identifier id) {
        return id.getNamespace().equals(ProceduralDungeon.MOD_ID)
                && id.getPath().startsWith("relic/");
    }

    /**
     * One lore line per run of adjacent effects that share an amplifier and a duration, naming each
     * effect and how long it lasts, e.g. {@code Strength I, Resistance I: 1:15}.
     */
    private static @NotNull List<Component> feastEffectLines(
            final @NotNull List<MobEffectInstance> effects) {
        final List<Component> lines = new ArrayList<>();
        for (int i = 0; i < effects.size(); ) {
            final MobEffectInstance first = effects.get(i);
            final List<String> names = new ArrayList<>();
            do {
                final MobEffectInstance effect = effects.get(i++);
                names.add(effectName(effect) + " " + roman(effect.getAmplifier() + 1));
            } while (i < effects.size()
                    && effects.get(i).getAmplifier() == first.getAmplifier()
                    && effects.get(i).getDuration() == first.getDuration());
            lines.add(
                    lore("%s: %s".formatted(String.join(", ", names), clock(first.getDuration()))));
        }
        return lines;
    }

    /**
     * An effect's name as its id spells it, e.g. {@code fire_resistance} is Fire Resistance. Read
     * from the id rather than the translation, which datagen cannot resolve, so the lore keeps its
     * words whatever language the pack is generated in.
     */
    private static @NotNull String effectName(final @NotNull MobEffectInstance effect) {
        final String path = effect.getEffect().unwrapKey().orElseThrow().identifier().getPath();
        final StringBuilder name = new StringBuilder();
        for (final String word : path.split("_")) {
            if (!name.isEmpty()) {
                name.append(' ');
            }
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.toString();
    }

    /** Ticks as a {@code m:ss} clock, the way a tooltip states an effect's time. */
    private static @NotNull String clock(final int ticks) {
        final int seconds = ticks / SharedConstants.TICKS_PER_SECOND;
        return "%d:%02d"
                .formatted(
                        seconds / TimeUtil.SECONDS_PER_MINUTE,
                        seconds % TimeUtil.SECONDS_PER_MINUTE);
    }

    /** An amplifier as the numeral a tooltip shows: 1 is I, 2 is II, and so on. */
    private static @NotNull String roman(final int number) {
        return number >= 1 && number <= ROMAN_NUMERALS.size()
                ? ROMAN_NUMERALS.get(number - 1)
                : Integer.toString(number);
    }

    private static @NotNull Reward phylactery() {
        final DataComponentMap components =
                named("Phylactery", "Hold it, and death lets go of you once.", Rarity.EPIC)
                        .set(DataComponents.DEATH_PROTECTION, DeathProtection.TOTEM_OF_UNDYING)
                        .set(DataComponents.MAX_STACK_SIZE, 1)
                        .build();
        return new Reward(Items.HEART_OF_THE_SEA, components);
    }

    /**
     * One variant of the relic per affix in {@code affixes} that does not repeat a signature bonus.
     */
    private static @NotNull List<Reward> relic(
            final @NotNull String id,
            final @NotNull String name,
            final @NotNull String lore,
            final @NotNull Item item,
            final int tier,
            final int dungeonTier,
            final @NotNull Map<Holder.Reference<Enchantment>, Integer> enchantmentLevels,
            final @NotNull List<Bonus> bonuses,
            final @NotNull List<Affix> affixes,
            final @NotNull EquipmentSlotGroup slot) {
        final ItemEnchantments.Mutable enchantments =
                new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantmentLevels.forEach(enchantments::set);

        final DataComponentMap components =
                named(name, lore, Rarity.EPIC)
                        .set(
                                DataComponents.LORE,
                                new ItemLore(
                                        List.of(
                                                lore(lore),
                                                lore("Relic of a tier %d dungeon"
                                                                .formatted(dungeonTier))
                                                        .copy()
                                                        .withStyle(ChatFormatting.DARK_PURPLE))))
                        .set(DataComponents.ENCHANTMENTS, enchantments.toImmutable())
                        .set(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                        .build();

        final List<Reward.AttributeBonus> signature =
                bonuses.stream()
                        .map(
                                bonus ->
                                        bonus.toReward(
                                                "relic/%s/%s"
                                                        .formatted(
                                                                id,
                                                                attributeName(bonus.attribute()))))
                        .toList();
        return affixes.stream()
                .filter(
                        affix ->
                                bonuses.stream()
                                        .noneMatch(
                                                bonus ->
                                                        bonus.attribute()
                                                                .equals(affix.attribute())))
                .map(
                        affix -> {
                            final List<Reward.AttributeBonus> all = new ArrayList<>(signature);
                            all.add(
                                    affix.at(tier, slot)
                                            .toReward(
                                                    "relic/%s/affix/%s"
                                                            .formatted(
                                                                    id,
                                                                    attributeName(
                                                                            affix.attribute()))));
                            return new Reward(item, components, List.copyOf(all), 1);
                        })
                .toList();
    }

    private static int lcm(final int a, final int b) {
        int x = a;
        int y = b;
        while (y != 0) {
            final int r = x % y;
            x = y;
            y = r;
        }
        return a / x * b;
    }

    private static @NotNull DataComponentMap.Builder named(
            final @NotNull String name, final @NotNull String lore, final @NotNull Rarity rarity) {
        return DataComponentMap.builder()
                .set(DataComponents.ITEM_NAME, Component.literal(name))
                .set(DataComponents.RARITY, rarity)
                .set(DataComponents.LORE, new ItemLore(List.of(lore(lore))));
    }

    private static @NotNull Component lore(final @NotNull String text) {
        return Component.literal(text)
                .withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY));
    }

    private static @NotNull String attributeName(final @NotNull Holder<Attribute> attribute) {
        return attribute.unwrapKey().map(ResourceKey::identifier).orElseThrow().getPath();
    }

    private record Bonus(
            @NotNull Holder<Attribute> attribute,
            double amount,
            AttributeModifier.@NotNull Operation operation,
            @NotNull EquipmentSlotGroup slot) {
        @NotNull
        Reward.AttributeBonus toReward(final @NotNull String path) {
            return new Reward.AttributeBonus(
                    ProceduralDungeon.of(path),
                    this.attribute,
                    this.amount,
                    this.operation,
                    this.slot);
        }
    }

    /** A random relic bonus worth {@code flat + perTier * tier}. */
    private record Affix(
            @NotNull Holder<Attribute> attribute,
            double flat,
            double perTier,
            AttributeModifier.@NotNull Operation operation) {
        @NotNull
        Bonus at(final int tier, final @NotNull EquipmentSlotGroup slot) {
            return new Bonus(this.attribute, this.flat + this.perTier * tier, this.operation, slot);
        }
    }

    private static @NotNull Affix add(
            final @NotNull Holder<Attribute> attribute, final double perTier) {
        return new Affix(attribute, 0.0, perTier, AttributeModifier.Operation.ADD_VALUE);
    }

    private static @NotNull Affix scale(
            final @NotNull Holder<Attribute> attribute, final double perTier) {
        return new Affix(attribute, 0.0, perTier, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static final @NotNull List<Affix> ARMOR_AFFIXES =
            List.of(
                    add(Attributes.MAX_HEALTH, 1.0),
                    add(Attributes.MAX_ABSORPTION, 1.0),
                    add(Attributes.ARMOR, 0.5),
                    add(Attributes.ARMOR_TOUGHNESS, 0.5),
                    add(Attributes.KNOCKBACK_RESISTANCE, 0.04),
                    add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0.1),
                    scale(Attributes.MOVEMENT_SPEED, 0.02),
                    scale(Attributes.SNEAKING_SPEED, 0.1),
                    scale(Attributes.JUMP_STRENGTH, 0.03),
                    new Affix(
                            Attributes.STEP_HEIGHT,
                            0.5,
                            0.0,
                            AttributeModifier.Operation.ADD_VALUE),
                    add(Attributes.SAFE_FALL_DISTANCE, 1.0),
                    scale(Attributes.FALL_DAMAGE_MULTIPLIER, -0.08),
                    add(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.1),
                    add(Attributes.OXYGEN_BONUS, 1.0),
                    scale(Attributes.BURNING_TIME, -0.1),
                    add(Attributes.LUCK, 0.5));
    private static final @NotNull List<Affix> COMBAT_AFFIXES =
            List.of(
                    add(Attributes.ATTACK_DAMAGE, 0.5),
                    add(Attributes.ATTACK_SPEED, 0.1),
                    add(Attributes.ATTACK_KNOCKBACK, 0.2),
                    add(Attributes.SWEEPING_DAMAGE_RATIO, 0.1),
                    add(Attributes.ENTITY_INTERACTION_RANGE, 0.25));
    private static final @NotNull List<Affix> MINING_AFFIXES =
            List.of(
                    add(Attributes.BLOCK_INTERACTION_RANGE, 0.5),
                    add(Attributes.MINING_EFFICIENCY, 2.0),
                    scale(Attributes.BLOCK_BREAK_SPEED, 0.1),
                    add(Attributes.SUBMERGED_MINING_SPEED, 0.16));
    private static final @NotNull List<Affix> MOBILITY_AFFIXES =
            List.of(
                    scale(Attributes.MOVEMENT_SPEED, 0.02),
                    scale(Attributes.SNEAKING_SPEED, 0.1),
                    scale(Attributes.JUMP_STRENGTH, 0.03),
                    add(Attributes.SAFE_FALL_DISTANCE, 1.0));
}
