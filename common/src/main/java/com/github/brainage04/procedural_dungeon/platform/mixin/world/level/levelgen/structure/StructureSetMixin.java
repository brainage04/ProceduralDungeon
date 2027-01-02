package com.github.brainage04.procedural_dungeon.platform.mixin.world.level.levelgen.structure;

import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonStructure;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureSet.class)
public class StructureSetMixin {
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private static void tryGenerateStructure$naturalGeneration(
            final @NotNull Holder<Structure> structure,
            final @NotNull ChunkGenerator chunkGenerator,
            final HolderGetter.@NotNull Provider registries,
            final @NotNull RandomState randomState,
            final @NotNull StructureTemplateManager templateManager,
            final long seed,
            final @NotNull ChunkPos chunkPos,
            final @NotNull LevelHeightAccessor heightAccessor,
            final @NotNull ResourceKey<Level> dimension,
            final Climate.@NotNull Sampler climateSampler,
            final @NotNull CallbackInfoReturnable<@Nullable StructureStart> cir) {
        if (structure.value() instanceof StagedDungeonStructure
                && !DungeonSwitches.naturalGeneration(dimension)) {
            cir.setReturnValue(null);
        }
    }
}
