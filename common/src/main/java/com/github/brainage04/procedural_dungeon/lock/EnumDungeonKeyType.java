package com.github.brainage04.procedural_dungeon.lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public enum EnumDungeonKeyType implements StringRepresentable {
    RUSTED(
            "rusted_key",
            "Rusted Key",
            "Opens a locked dungeon chest",
            Items.TRIAL_KEY,
            Rarity.UNCOMMON),
    MINIBOSS(
            "miniboss_key",
            "Miniboss Key",
            "Opens a miniboss room door",
            Items.TRIAL_KEY,
            Rarity.RARE),
    BOSS("boss_key", "Boss Key", "Opens the boss room door", Items.OMINOUS_TRIAL_KEY, Rarity.EPIC);

    public static final StringRepresentable.@NotNull EnumCodec<EnumDungeonKeyType> CODEC =
            StringRepresentable.fromEnum(EnumDungeonKeyType::values);
    private static final @NotNull String KEY_TAG = "procedural_dungeon_key";
    private static final @NotNull String KEY_ID_TAG = "procedural_dungeon_key_id";
    private static final @NotNull String DUNGEON_TAG = "procedural_dungeon_key_dungeon";

    private final @NotNull String name;
    private final @NotNull String displayName;
    private final @NotNull String description;
    private final @NotNull Item item;
    private final @NotNull Rarity rarity;

    EnumDungeonKeyType(
            final @NotNull String name,
            final @NotNull String displayName,
            final @NotNull String description,
            final @NotNull Item item,
            final @NotNull Rarity rarity) {
        this.name = name;
        this.displayName = displayName;
        this.description = description;
        this.item = item;
        this.rarity = rarity;
    }

    public @NotNull String displayName() {
        return this.displayName;
    }

    public @NotNull Item item() {
        return this.item;
    }

    public @NotNull DataComponentMap components() {
        return DataComponentMap.builder()
                .set(DataComponents.ITEM_NAME, Component.literal(this.displayName))
                .set(DataComponents.RARITY, this.rarity)
                .set(
                        DataComponents.LORE,
                        new ItemLore(
                                List.of(
                                        Component.literal(this.description)
                                                .withStyle(
                                                        style ->
                                                                style.withItalic(false)
                                                                        .withColor(
                                                                                ChatFormatting
                                                                                        .GRAY)))))
                .set(DataComponents.CUSTOM_DATA, CustomData.of(this.identityTag()))
                .build();
    }

    public @NotNull ItemStack createStack() {
        final ItemStack stack = new ItemStack(this.item);
        stack.applyComponents(this.components());
        return stack;
    }

    public @NotNull ItemStack createStack(
            final @NotNull UUID id, final @NotNull ResourceKey<Level> dungeon) {
        final ItemStack stack = this.createStack();
        bind(stack, id, dungeon);
        return stack;
    }

    public static void bind(
            final @NotNull ItemStack stack,
            final @NotNull UUID id,
            final @NotNull ResourceKey<Level> dungeon) {
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> {
                    tag.store(KEY_ID_TAG, UUIDUtil.CODEC, id);
                    tag.store(DUNGEON_TAG, Level.RESOURCE_KEY_CODEC, dungeon);
                });
    }

    public boolean matches(final @NotNull ItemStack stack) {
        if (!stack.is(this.item)) {
            return false;
        }
        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.matchedBy(this.identityTag());
    }

    public static @NotNull Optional<UUID> keyId(final @NotNull ItemStack stack) {
        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? Optional.empty() : data.copyTag().read(KEY_ID_TAG, UUIDUtil.CODEC);
    }

    public static @NotNull Optional<ResourceKey<Level>> keyDungeon(final @NotNull ItemStack stack) {
        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null
                ? Optional.empty()
                : data.copyTag().read(DUNGEON_TAG, Level.RESOURCE_KEY_CODEC);
    }

    private @NotNull CompoundTag identityTag() {
        final CompoundTag tag = new CompoundTag();
        tag.putString(KEY_TAG, this.name);
        return tag;
    }

    @Override
    public @NotNull String getSerializedName() {
        return this.name;
    }
}
