package com.github.brainage04.procedural_dungeon.platform.mixin.world.level.levelgen.structure.templatesystem;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureTemplate.Palette.class)
public class StructureTemplatePaletteMixin {
    @Mutable @Shadow @Final
    private @NotNull Map<Block, List<StructureTemplate.StructureBlockInfo>> cache;

    // Worldgen workers and server thread read the same palette concurrently.
    @Inject(method = "<init>", at = @At("RETURN"))
    private void init$concurrentCache(
            final @NotNull List<StructureTemplate.StructureBlockInfo> blocks,
            final @NotNull CallbackInfo ci) {
        this.cache = new ConcurrentHashMap<>();
    }
}
