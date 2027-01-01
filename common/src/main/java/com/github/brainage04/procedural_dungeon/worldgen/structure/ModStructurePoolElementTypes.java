package com.github.brainage04.procedural_dungeon.worldgen.structure;

import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ModStructurePoolElementTypes {
    public static @Nullable StructurePoolElementType<VariantSinglePoolElement>
            variantSinglePoolElement;

    private ModStructurePoolElementTypes() {}

    public static void registerAll(
            final @NotNull BiConsumer<String, StructurePoolElementType<VariantSinglePoolElement>>
                            registrar) {
        registrar.accept("variant_single_pool_element", () -> VariantSinglePoolElement.CODEC);
    }

    public static void setVariantSinglePoolElement(
            final @NotNull StructurePoolElementType<VariantSinglePoolElement> type) {
        variantSinglePoolElement = Objects.requireNonNull(type);
    }
}
