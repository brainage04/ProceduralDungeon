package com.github.brainage04.procedural_dungeon.platform.mixin.world.level.levelgen.structure;

import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonStructure;
import com.mojang.datafixers.DataFixer;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.storage.ChunkScanAccess;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureCheck.class)
public class StructureCheckMixin {
    @Unique private ResourceKey<Level> procedural_dungeon$dimension;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void init$captureDimension(
            final ChunkScanAccess storageAccess,
            final HolderGetter.Provider registryAccess,
            final StructureTemplateManager structureTemplateManager,
            final ResourceKey<Level> dimension,
            final ChunkGenerator chunkGenerator,
            final RandomState randomState,
            final LevelHeightAccessor heightAccessor,
            final BiomeSource biomeSource,
            final long seed,
            final DataFixer fixerUpper,
            final CallbackInfo ci) {
        this.procedural_dungeon$dimension = dimension;
    }

    @Inject(method = "canCreateStructure", at = @At("HEAD"), cancellable = true)
    private void canCreateStructure$naturalGeneration(
            final @NotNull ChunkPos pos,
            final @NotNull Structure structure,
            final @NotNull CallbackInfoReturnable<Boolean> cir) {
        if (structure instanceof StagedDungeonStructure
                && this.procedural_dungeon$dimension != null
                && !DungeonSwitches.naturalGeneration(this.procedural_dungeon$dimension)) {
            cir.setReturnValue(false);
        }
    }
}
