package com.github.brainage04.procedural_dungeon.neoforge;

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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Mod(ProceduralDungeon.MOD_ID)
public final class ProceduralDungeonNeoForge {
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
    private static final @NotNull DeferredHolder<
                    StructurePoolElementType<?>, StructurePoolElementType<VariantSinglePoolElement>>
            VARIANT_SINGLE_POOL_ELEMENT =
                    POOL_ELEMENTS.<StructurePoolElementType<VariantSinglePoolElement>>register(
                            "variant_single_pool_element",
                            () -> () -> VariantSinglePoolElement.CODEC);
    private static final @NotNull DeferredHolder<
                    StructureType<?>, StructureType<StagedDungeonStructure>>
            STAGED_DUNGEON =
                    STRUCTURES.<StructureType<StagedDungeonStructure>>register(
                            "staged_dungeon", () -> () -> StagedDungeonStructure.CODEC);
    private static final @NotNull DeferredHolder<StructurePieceType, StructurePieceType>
            STAGED_DUNGEON_MARKER =
                    PIECES.register(
                            ModStructureTypes.STAGED_DUNGEON_MARKER_NAME,
                            () -> StagedDungeonMarkerPiece::new);
    private static final @NotNull DeferredHolder<StructurePieceType, StructurePieceType>
            STAGED_DUNGEON_BOUNDS =
                    PIECES.register(
                            ModStructureTypes.STAGED_DUNGEON_BOUNDS_NAME,
                            () -> StagedDungeonBoundsPiece::new);
    private static final @NotNull DeferredRegister<TicketType> TICKET_TYPES =
            DeferredRegister.create(Registries.TICKET_TYPE, ProceduralDungeon.MOD_ID);
    private static final @NotNull DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(
                    NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ProceduralDungeon.MOD_ID);
    private static final @NotNull DeferredHolder<
                    AttachmentType<?>, AttachmentType<DungeonChunkLedger.Data>>
            PLACED =
                    ATTACHMENT_TYPES.register(
                            DungeonChunkLedger.ATTACHMENT_NAME,
                            () ->
                                    AttachmentType.builder(() -> DungeonChunkLedger.Data.EMPTY)
                                            .serialize(
                                                    DungeonChunkLedger.MAP_CODEC,
                                                    data -> !data.isEmpty())
                                            .build());

    public ProceduralDungeonNeoForge(final @NotNull IEventBus modBus) {
        PROCESSORS.register(modBus);
        POOL_ELEMENTS.register(modBus);
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        TICKET_TYPES.register(
                DungeonChunkTickets.TICKET_NAME, () -> DungeonChunkTickets.TICKET_TYPE);
        TICKET_TYPES.register(modBus);
        ATTACHMENT_TYPES.register(modBus);
        DungeonChunkLedger.setBackend(
                new DungeonChunkLedger.IBackend() {
                    @Override
                    public DungeonChunkLedger.@Nullable Data get(final @NotNull LevelChunk chunk) {
                        return chunk.getExistingDataOrNull(PLACED.get());
                    }

                    @Override
                    public void set(
                            final @NotNull LevelChunk chunk,
                            final DungeonChunkLedger.@Nullable Data data) {
                        if (data == null) {
                            chunk.removeData(PLACED.get());
                        } else {
                            chunk.setData(PLACED.get(), data);
                        }
                    }
                });
        GAME_RULES.register(modBus);
        DungeonGameRules.register((id, rule) -> GAME_RULES.register(id.getPath(), () -> rule));
        ModStructureProcessorTypes.registerAll(
                (name, codec) -> PROCESSORS.register(name, () -> codec));
        modBus.addListener(
                (FMLCommonSetupEvent event) ->
                        event.enqueueWork(
                                () -> {
                                    ModStructurePoolElementTypes.setVariantSinglePoolElement(
                                            VARIANT_SINGLE_POOL_ELEMENT.get());
                                    ModStructureTypes.setStagedDungeon(STAGED_DUNGEON.get());
                                    ModStructureTypes.setStagedDungeonMarker(
                                            STAGED_DUNGEON_MARKER.get());
                                    ModStructureTypes.setStagedDungeonBounds(
                                            STAGED_DUNGEON_BOUNDS.get());
                                    ProceduralDungeon.initialize();
                                }));
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::registerCommands);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::serverAboutToStart);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::serverStopped);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::useBlock);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::chunkLoad);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::breakBlock);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::serverTickPre);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::serverTickPost);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::serverStarted);
        NeoForge.EVENT_BUS.addListener(ProceduralDungeonNeoForge::serverStopping);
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

    private static void useBlock(final PlayerInteractEvent.@NotNull RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel level) {
            final InteractionResult result =
                    DungeonLockManager.useBlock(
                            event.getEntity(), level, event.getPos(), event.getHand());
            // A refusal is FAIL, which does not consume the action; any non-PASS result must stop
            // vanilla's interaction.
            if (result != InteractionResult.PASS) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
        }
    }

    private static void chunkLoad(final ChunkEvent.@NotNull Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            DungeonLockManager.onChunkLoad(level, event.getChunk());
        }
    }

    private static void breakBlock(final @NotNull BreakBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level
                && !DungeonLockManager.canBreak(event.getPlayer(), level, event.getPos())) {
            event.setNotifyClient(true);
            event.setCanceled(true);
        }
    }

    private static void serverTickPre(final ServerTickEvent.@NotNull Pre event) {
        StagedDungeonGenerationManager.beginServerTick();
    }

    private static void serverTickPost(final ServerTickEvent.@NotNull Post event) {
        StagedDungeonGenerationManager.runServerTick(event.getServer());
        DungeonLocksCommand.tickRevealMarkers();
        DungeonBossKeys.tick(event.getServer());
        GuardianBossBar.tick(event.getServer());
        PuzzleSolveFanfare.tick(event.getServer());
        PuzzleWrongAnswers.tick(event.getServer());
    }

    private static void serverStarted(final @NotNull ServerStartedEvent event) {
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
