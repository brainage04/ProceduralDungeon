package com.github.brainage04.procedural_dungeon.forge;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.command.DungeonLocksCommand;
import com.github.brainage04.procedural_dungeon.command.StructureGalleryCommand;
import com.github.brainage04.procedural_dungeon.command.core.ModCommands;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonElites;
import com.github.brainage04.procedural_dungeon.guardian.GuardianBossBar;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import com.github.brainage04.procedural_dungeon.lock.DungeonBossKeys;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.PuzzleSolveFanfare;
import com.github.brainage04.procedural_dungeon.lock.PuzzleWrongAnswers;
import com.github.brainage04.procedural_dungeon.rule.DungeonGameRules;
import com.github.brainage04.procedural_dungeon.rule.DungeonSwitches;
import com.github.brainage04.procedural_dungeon.worldgen.processor.ModStructureProcessorTypes;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkLedger;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkTickets;
import com.github.brainage04.procedural_dungeon.worldgen.structure.ModStructurePoolElementTypes;
import com.github.brainage04.procedural_dungeon.worldgen.structure.ModStructureTypes;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonBoundsPiece;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonMarkerPiece;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonStructure;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.NotNull;

@Mod(ProceduralDungeon.MOD_ID)
public final class ProceduralDungeonForge {
    private static final @NotNull DeferredRegister<MapCodec<? extends StructureProcessor>>
            PROCESSORS =
                    DeferredRegister.create(
                            Registries.STRUCTURE_PROCESSOR, ProceduralDungeon.MOD_ID);
    private static final @NotNull DeferredRegister<StructurePoolElementType<?>> POOL_ELEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_POOL_ELEMENT, ProceduralDungeon.MOD_ID);
    private static final @NotNull DeferredRegister<StructureType<?>> STRUCTURES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, ProceduralDungeon.MOD_ID);
    private static final @NotNull DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, ProceduralDungeon.MOD_ID);
    private static final @NotNull DeferredRegister<GameRule<?>> GAME_RULES =
            DeferredRegister.create(Registries.GAME_RULE, ProceduralDungeon.MOD_ID);
    private static final @NotNull RegistryObject<StructurePoolElementType<VariantSinglePoolElement>>
            VARIANT_SINGLE_POOL_ELEMENT =
                    POOL_ELEMENTS.register(
                            "variant_single_pool_element",
                            () -> () -> VariantSinglePoolElement.CODEC);
    private static final @NotNull RegistryObject<StructureType<StagedDungeonStructure>>
            STAGED_DUNGEON =
                    STRUCTURES.register("staged_dungeon", () -> () -> StagedDungeonStructure.CODEC);
    private static final @NotNull RegistryObject<StructurePieceType> STAGED_DUNGEON_MARKER =
            PIECES.register(
                    ModStructureTypes.STAGED_DUNGEON_MARKER_NAME,
                    () -> StagedDungeonMarkerPiece::new);
    private static final @NotNull RegistryObject<StructurePieceType> STAGED_DUNGEON_BOUNDS =
            PIECES.register(
                    ModStructureTypes.STAGED_DUNGEON_BOUNDS_NAME,
                    () -> StagedDungeonBoundsPiece::new);
    private static final @NotNull DeferredRegister<TicketType> TICKET_TYPES =
            DeferredRegister.create(Registries.TICKET_TYPE, ProceduralDungeon.MOD_ID);

    public ProceduralDungeonForge(final @NotNull FMLJavaModLoadingContext context) {
        final BusGroup modBus = context.getModBusGroup();
        PROCESSORS.register(modBus);
        POOL_ELEMENTS.register(modBus);
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        TICKET_TYPES.register(
                DungeonChunkTickets.TICKET_NAME, () -> DungeonChunkTickets.TICKET_TYPE);
        TICKET_TYPES.register(modBus);
        DungeonChunkLedger.setBackend(new ForgeChunkLedgerStorage());
        GAME_RULES.register(modBus);
        DungeonGameRules.register((id, rule) -> GAME_RULES.register(id.getPath(), () -> rule));
        ModStructureProcessorTypes.registerAll(
                (name, codec) -> PROCESSORS.register(name, () -> codec));
        FMLCommonSetupEvent.getBus(modBus)
                .addListener(
                        event ->
                                event.enqueueWork(
                                        () -> {
                                            ModStructurePoolElementTypes
                                                    .setVariantSinglePoolElement(
                                                            VARIANT_SINGLE_POOL_ELEMENT.get());
                                            ModStructureTypes.setStagedDungeon(
                                                    STAGED_DUNGEON.get());
                                            ModStructureTypes.setStagedDungeonMarker(
                                                    STAGED_DUNGEON_MARKER.get());
                                            ModStructureTypes.setStagedDungeonBounds(
                                                    STAGED_DUNGEON_BOUNDS.get());
                                            ProceduralDungeon.initialize();
                                        }));
        RegisterCommandsEvent.BUS.addListener(ProceduralDungeonForge::registerCommands);
        ServerAboutToStartEvent.BUS.addListener(ProceduralDungeonForge::serverAboutToStart);
        ServerStoppedEvent.BUS.addListener(ProceduralDungeonForge::serverStopped);
        PlayerInteractEvent.RightClickBlock.BUS.addListener(ProceduralDungeonForge::useBlock);
        ChunkEvent.Load.BUS.addListener(ProceduralDungeonForge::chunkLoad);
        BlockEvent.BreakEvent.BUS.addListener(ProceduralDungeonForge::breakBlock);
        TickEvent.ServerTickEvent.Pre.BUS.addListener(ProceduralDungeonForge::serverTickPre);
        TickEvent.ServerTickEvent.Post.BUS.addListener(ProceduralDungeonForge::serverTickPost);
        ServerStartedEvent.BUS.addListener(ProceduralDungeonForge::serverStarted);
        ServerStoppingEvent.BUS.addListener(ProceduralDungeonForge::serverStopping);
    }

    private static void registerCommands(final @NotNull RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
    }

    private static void serverAboutToStart(final @NotNull ServerAboutToStartEvent event) {
        DungeonSwitches.serverStarting(event.getServer());
    }

    private static void serverStopped(final @NotNull ServerStoppedEvent event) {
        DungeonSwitches.serverStopped(event.getServer());
    }

    private static boolean useBlock(final PlayerInteractEvent.@NotNull RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel level) {
            final InteractionResult result =
                    DungeonLockManager.useBlock(
                            event.getEntity(), level, event.getPos(), event.getHand());
            if (result != InteractionResult.PASS) {
                event.setCancellationResult(result);
                return true;
            }
        }
        return false;
    }

    private static void chunkLoad(final ChunkEvent.@NotNull Load event) {
        if (event.getLevel() instanceof ServerLevel level
                && event.getChunk() instanceof LevelChunk chunk) {
            DungeonLockManager.onChunkLoad(level, chunk);
        }
    }

    private static boolean breakBlock(final BlockEvent.@NotNull BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level
                && !DungeonLockManager.canBreak(event.getPlayer(), level, event.getPos())) {
            event.setResult(Result.DENY);
            return true;
        }
        return false;
    }

    private static void serverTickPre(final TickEvent.ServerTickEvent.@NotNull Pre event) {
        StagedDungeonGenerationManager.beginServerTick();
    }

    private static void serverTickPost(final TickEvent.ServerTickEvent.@NotNull Post event) {
        StagedDungeonGenerationManager.runServerTick(event.server());
        DungeonLocksCommand.tickRevealMarkers();
        DungeonBossKeys.tick(event.server());
        GuardianBossBar.tick(event.server());
        PuzzleSolveFanfare.tick(event.server());
        PuzzleWrongAnswers.tick(event.server());
    }

    private static void serverStarted(final @NotNull ServerStartedEvent event) {
        DungeonSwitches.serverStarting(event.getServer());
        StagedDungeonGenerationManager.resetSession();
        StructureGalleryCommand.initializeAutobuild(event.getServer());
    }

    private static void serverStopping(final @NotNull ServerStoppingEvent event) {
        DungeonLocksCommand.clearRevealMarkers();
        DungeonBossKeys.clear();
        GuardianBossBar.clear();
        GuardianCombat.clear();
        DungeonElites.clear();
        PuzzleSolveFanfare.clear();
        PuzzleWrongAnswers.clear();
        StagedDungeonGenerationManager.serverStopping(event.getServer());
    }
}
