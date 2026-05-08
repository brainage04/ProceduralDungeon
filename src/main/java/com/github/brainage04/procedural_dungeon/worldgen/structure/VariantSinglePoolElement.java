package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public class VariantSinglePoolElement extends StructurePoolElement {
    private static final Identifier EMPTY_POOL = Identifier.withDefaultNamespace("empty");
    private static final String BAKED_TEMPLATE_PREFIX = "dungeon/baked/";
    private static final Comparator<StructureTemplate.JigsawBlockInfo> HIGHEST_SELECTION_PRIORITY_FIRST =
            Comparator.comparingInt(StructureTemplate.JigsawBlockInfo::selectionPriority).reversed();

    public static final MapCodec<VariantSinglePoolElement> CODEC =
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    SinglePoolElement.CODEC.forGetter(element -> element.delegate),
                    Identifier.CODEC.fieldOf("variant").forGetter(element -> element.variant),
                    Codec.INT.fieldOf("spawner_tier").forGetter(element -> element.spawnerTier),
                    Codec.INT.optionalFieldOf("branch_limit", Integer.MAX_VALUE).forGetter(element -> element.branchLimit)
            ).apply(instance, VariantSinglePoolElement::new));

    private final SinglePoolElement delegate;
    private final Identifier graphTemplate;
    private final Identifier variant;
    private final int spawnerTier;
    private final int branchLimit;
    private final Map<ResourceKey<StructureTemplatePool>, ResourceKey<StructureTemplatePool>> poolReplacementCache =
            new ConcurrentHashMap<>();

    public VariantSinglePoolElement(SinglePoolElement delegate, Identifier variant, int spawnerTier, int branchLimit) {
        super(delegate.getProjection());
        this.delegate = delegate;
        this.graphTemplate = graphTemplateLocation(delegate.getTemplateLocation());
        this.variant = variant;
        this.spawnerTier = spawnerTier;
        this.branchLimit = branchLimit;
    }

    public Identifier templateLocation() {
        return delegate.getTemplateLocation();
    }

    @Override
    public Vec3i getSize(StructureTemplateManager structureTemplateManager, Rotation rotation) {
        return graphTemplate(structureTemplateManager).getSize(rotation);
    }

    @Override
    public List<StructureTemplate.JigsawBlockInfo> getShuffledJigsawBlocks(
            StructureTemplateManager structureTemplateManager,
            BlockPos pos,
            Rotation rotation,
            RandomSource random
    ) {
        long jigsawStart = DungeonGenerationProfiler.start();
        List<StructureTemplate.JigsawBlockInfo> delegateJigsaws = graphTemplate(structureTemplateManager).getJigsaws(pos, rotation);
        Util.shuffle(delegateJigsaws, random);
        delegateJigsaws.sort(HIGHEST_SELECTION_PRIORITY_FIRST);
        if (jigsawStart != 0L) {
            DungeonGenerationProfiler.recordJigsawBlockLookup(System.nanoTime() - jigsawStart);
        }

        long replacementStart = DungeonGenerationProfiler.start();
        ArrayList<StructureTemplate.JigsawBlockInfo> replacedJigsaws = null;
        int expandableJigsaws = 0;
        for (int i = 0; i < delegateJigsaws.size(); i++) {
            StructureTemplate.JigsawBlockInfo original = delegateJigsaws.get(i);
            StructureTemplate.JigsawBlockInfo replaced = replacePool(original);
            if (replacedJigsaws != null) {
                replacedJigsaws.add(replaced);
            } else if (replaced != original) {
                replacedJigsaws = new ArrayList<>(delegateJigsaws.size());
                for (int previous = 0; previous < i; previous++) {
                    replacedJigsaws.add(delegateJigsaws.get(previous));
                }
                replacedJigsaws.add(replaced);
            }
            if (isExpandable(replaced)) {
                expandableJigsaws++;
            }
        }
        List<StructureTemplate.JigsawBlockInfo> jigsaws = replacedJigsaws == null ? delegateJigsaws : replacedJigsaws;
        if (replacementStart != 0L) {
            DungeonGenerationProfiler.recordPoolReplacement(System.nanoTime() - replacementStart);
        }

        if (branchLimit == Integer.MAX_VALUE || pos.equals(BlockPos.ZERO)) {
            DungeonGenerationProfiler.recordJigsaws(jigsaws.size(), expandableJigsaws, jigsaws.size(), expandableJigsaws);
            return jigsaws;
        }

        long branchStart = DungeonGenerationProfiler.start();
        List<StructureTemplate.JigsawBlockInfo> limited = new ArrayList<>(jigsaws.size());
        int branches = 0;
        int keptExpandable = 0;
        for (StructureTemplate.JigsawBlockInfo info : jigsaws) {
            if (!isExpandable(info) || branches++ < branchLimit) {
                limited.add(info);
                if (isExpandable(info)) {
                    keptExpandable++;
                }
            }
        }
        if (branchStart != 0L) {
            DungeonGenerationProfiler.recordBranchLimit(System.nanoTime() - branchStart);
        }

        DungeonGenerationProfiler.recordJigsaws(jigsaws.size(), expandableJigsaws, limited.size(), keptExpandable);
        return limited;
    }

    private static boolean isExpandable(StructureTemplate.JigsawBlockInfo info) {
        return !info.pool().identifier().equals(EMPTY_POOL);
    }

    private StructureTemplate.JigsawBlockInfo replacePool(StructureTemplate.JigsawBlockInfo info) {
        ResourceKey<StructureTemplatePool> pool = info.pool();
        ResourceKey<StructureTemplatePool> replacement = poolReplacementCache.computeIfAbsent(pool, this::replacementPool);
        if (replacement == pool) {
            return info;
        }

        return new StructureTemplate.JigsawBlockInfo(
                info.info(),
                info.jointType(),
                info.name(),
                replacement,
                info.target(),
                info.placementPriority(),
                info.selectionPriority()
        );
    }

    private ResourceKey<StructureTemplatePool> replacementPool(ResourceKey<StructureTemplatePool> pool) {
        Identifier replacement = DungeonJigsawPoolReplacements.getReplacement(pool.identifier(), variant, spawnerTier);
        if (replacement.equals(pool.identifier())) {
            return pool;
        }

        return ResourceKey.create(Registries.TEMPLATE_POOL, replacement);
    }

    @Override
    public BoundingBox getBoundingBox(StructureTemplateManager structureTemplateManager, BlockPos pos, Rotation rotation) {
        long start = DungeonGenerationProfiler.start();
        BoundingBox box = graphTemplate(structureTemplateManager)
                .getBoundingBox(new StructurePlaceSettings().setRotation(rotation), pos);
        if (start != 0L) {
            DungeonGenerationProfiler.recordBoundingBoxLookup(System.nanoTime() - start);
        }
        return box;
    }

    @Override
    public boolean place(
            StructureTemplateManager structureTemplateManager,
            WorldGenLevel world,
            StructureManager structureAccessor,
            ChunkGenerator chunkGenerator,
            BlockPos pos,
            BlockPos pivot,
            Rotation rotation,
            BoundingBox box,
            RandomSource random,
            LiquidSettings liquidSettings,
            boolean keepJigsaws
    ) {
        if (!DungeonGenerationProfiler.isActive()) {
            return delegate.place(structureTemplateManager, world, structureAccessor, chunkGenerator, pos, pivot, rotation, box, random, liquidSettings, keepJigsaws);
        }

        long boundingBoxStart = DungeonGenerationProfiler.start();
        BoundingBox boundingBox = graphTemplate(structureTemplateManager)
                .getBoundingBox(new StructurePlaceSettings().setRotation(rotation), pos);
        if (boundingBoxStart != 0L) {
            DungeonGenerationProfiler.recordBoundingBoxLookup(System.nanoTime() - boundingBoxStart);
        }
        long placementStart = System.nanoTime();
        boolean placed = delegate.place(structureTemplateManager, world, structureAccessor, chunkGenerator, pos, pivot, rotation, box, random, liquidSettings, keepJigsaws);
        DungeonGenerationProfiler.recordPiece(variant, delegate.getTemplateLocation(), boundingBox, placed, System.nanoTime() - placementStart);
        return placed;
    }

    @Override
    public StructurePoolElement setProjection(StructureTemplatePool.Projection projection) {
        delegate.setProjection(projection);
        return super.setProjection(projection);
    }

    @Override
    public StructurePoolElementType<?> getType() {
        return ModStructurePoolElementTypes.VARIANT_SINGLE_POOL_ELEMENT;
    }

    @Override
    public String toString() {
        return "VariantSingle[" + delegate + " -> " + variant + ", branches <= " + branchLimit + "]";
    }

    private StructureTemplate graphTemplate(StructureTemplateManager structureTemplateManager) {
        return structureTemplateManager.getOrCreate(graphTemplate);
    }

    private static Identifier graphTemplateLocation(Identifier templateLocation) {
        String path = templateLocation.getPath();
        if (!path.startsWith(BAKED_TEMPLATE_PREFIX)) {
            return templateLocation;
        }

        int themeEnd = path.indexOf('/', BAKED_TEMPLATE_PREFIX.length());
        if (themeEnd < 0 || themeEnd + 1 >= path.length()) {
            return templateLocation;
        }

        return Identifier.fromNamespaceAndPath(
                templateLocation.getNamespace(),
                "dungeon/%s".formatted(path.substring(themeEnd + 1))
        );
    }
}
