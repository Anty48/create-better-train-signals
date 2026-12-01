package bettertrainsignals;

import java.util.function.ToIntFunction;

import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.track.TrackTargetingBlockItem;

import bettertrainsignals.block.CopiaBlockEntity;
import bettertrainsignals.block.MedioPosteBlock;
import bettertrainsignals.block.MedioPosteCopiaBlock;
import bettertrainsignals.block.PosteBlock;
import bettertrainsignals.block.PosteCopiaBlock;
import bettertrainsignals.item.MapaSenalesItem;
import bettertrainsignals.block.SemaforoBajoBlock;
import bettertrainsignals.block.SemaforoCopiaBlock;
import bettertrainsignals.block.SemaforoBlock;
import bettertrainsignals.block.SemaforoBlockEntity;
import bettertrainsignals.block.SemaforoCimaBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BetterTrainSignals.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BetterTrainSignals.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BetterTrainSignals.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BetterTrainSignals.MOD_ID);

    /** Luz que dan el semaforo y su cima con alguna luz encendida. */
    private static final ToIntFunction<BlockState> LUZ = s -> s.getValue(SemaforoBlock.ENCENDIDA) ? 15 : 0;

    /** Semaforo basico espanol: se enlaza a la via y hace de senal de Create (misma frontera, mismo bloqueo). */
    public static final DeferredBlock<SemaforoBlock> SEMAFORO = BLOCKS.register("semaforo_basico",
            () -> new SemaforoBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(LUZ)
                    .noOcclusion()));

    /** Parte de arriba del semaforo, invisible: recoge los clics de la cabeza (no tiene item). */
    public static final DeferredBlock<SemaforoCimaBlock> CIMA = BLOCKS.register("semaforo_cima",
            () -> new SemaforoCimaBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(LUZ)
                    .noOcclusion()
                    .noLootTable()));

    /** Se coloca como la senal de Create: primero clic en la via, luego donde va el semaforo. */
    public static final DeferredItem<Item> SEMAFORO_ITEM = ITEMS.register("semaforo_basico",
            () -> new bettertrainsignals.item.SemaforoItem(SEMAFORO.get(), new Item.Properties()));

    /** Senal baja espanola (desvios y salidas de vias secundarias): la misma senal en pequeno, con 4 focos. */
    public static final DeferredBlock<SemaforoBajoBlock> SEMAFORO_BAJO = BLOCKS.register("semaforo_bajo",
            () -> new SemaforoBajoBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(LUZ)
                    .noOcclusion()));

    public static final DeferredItem<Item> SEMAFORO_BAJO_ITEM = ITEMS.register("semaforo_bajo",
            () -> new bettertrainsignals.item.SemaforoItem(SEMAFORO_BAJO.get(), new Item.Properties()));

    /** Semaforo basico copycat: su mastil copia la textura de un bloque. */
    public static final DeferredBlock<SemaforoCopiaBlock> SEMAFORO_COPIA = BLOCKS.register("semaforo_basico_copycat",
            () -> new SemaforoCopiaBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(LUZ)
                    .noOcclusion()));

    public static final DeferredItem<Item> SEMAFORO_COPIA_ITEM = ITEMS.register("semaforo_basico_copycat",
            () -> new bettertrainsignals.item.SemaforoItem(SEMAFORO_COPIA.get(), new Item.Properties()));

    /** Poste: el de abajo lleva base, los de encima no. */
    public static final DeferredBlock<PosteBlock> POSTE = BLOCKS.register("poste_semaforo",
            () -> new PosteBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(1.8f, 6.0f)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));

    public static final DeferredItem<Item> POSTE_ITEM = ITEMS.register("poste_semaforo",
            () -> new BlockItem(POSTE.get(), new Item.Properties()));

    private static BlockBehaviour.Properties propiedadesPoste() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .strength(1.8f, 6.0f)
                .sound(SoundType.STONE)
                .requiresCorrectToolForDrops()
                .noOcclusion();
    }

    /** Medio poste: un semaforo encima baja medio bloque. */
    public static final DeferredBlock<MedioPosteBlock> MEDIO_POSTE = BLOCKS.register("medio_poste_semaforo",
            () -> new MedioPosteBlock(propiedadesPoste()));
    public static final DeferredItem<Item> MEDIO_POSTE_ITEM = ITEMS.register("medio_poste_semaforo",
            () -> new BlockItem(MEDIO_POSTE.get(), new Item.Properties()));

    /** Postes copycat: cogen la textura del bloque que se les pone. */
    public static final DeferredBlock<PosteCopiaBlock> POSTE_COPIA = BLOCKS.register("poste_semaforo_copycat",
            () -> new PosteCopiaBlock(propiedadesPoste()));
    public static final DeferredItem<Item> POSTE_COPIA_ITEM = ITEMS.register("poste_semaforo_copycat",
            () -> new BlockItem(POSTE_COPIA.get(), new Item.Properties()));
    public static final DeferredBlock<MedioPosteCopiaBlock> MEDIO_POSTE_COPIA = BLOCKS.register("medio_poste_semaforo_copycat",
            () -> new MedioPosteCopiaBlock(propiedadesPoste()));
    public static final DeferredItem<Item> MEDIO_POSTE_COPIA_ITEM = ITEMS.register("medio_poste_semaforo_copycat",
            () -> new BlockItem(MEDIO_POSTE_COPIA.get(), new Item.Properties()));

    /** Poste con placa: placa negra con hasta 6 simbolos en blanco (y su version copycat, solo el poste). */
    public static final DeferredBlock<bettertrainsignals.block.PostePlacaBlock> POSTE_PLACA = BLOCKS.register("poste_placa_semaforo",
            () -> new bettertrainsignals.block.PostePlacaBlock(propiedadesPoste()));
    public static final DeferredItem<Item> POSTE_PLACA_ITEM = ITEMS.register("poste_placa_semaforo",
            () -> new BlockItem(POSTE_PLACA.get(), new Item.Properties()));
    public static final DeferredBlock<bettertrainsignals.block.PostePlacaCopiaBlock> POSTE_PLACA_COPIA =
            BLOCKS.register("poste_placa_semaforo_copycat",
                    () -> new bettertrainsignals.block.PostePlacaCopiaBlock(propiedadesPoste()));
    public static final DeferredItem<Item> POSTE_PLACA_COPIA_ITEM = ITEMS.register("poste_placa_semaforo_copycat",
            () -> new BlockItem(POSTE_PLACA_COPIA.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<bettertrainsignals.block.PlacaBlockEntity>> PLACA_BE =
            BLOCK_ENTITIES.register("poste_placa",
                    () -> BlockEntityType.Builder.of(bettertrainsignals.block.PlacaBlockEntity::new, POSTE_PLACA.get(),
                            POSTE_PLACA_COPIA.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopiaBlockEntity>> COPIA_BE =
            BLOCK_ENTITIES.register("poste_copycat",
                    () -> BlockEntityType.Builder.of(CopiaBlockEntity::new, POSTE_COPIA.get(), MEDIO_POSTE_COPIA.get())
                            .build(null));

    /** Mapa de senales: el mundo visto desde arriba con todos los semaforos, sus luces y sus enlaces. */
    public static final DeferredItem<Item> MAPA = ITEMS.register("mapa_senales",
            () -> new MapaSenalesItem(new Item.Properties().stacksTo(1)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SemaforoBlockEntity>> SEMAFORO_BE =
            BLOCK_ENTITIES.register("semaforo_basico",
                    () -> BlockEntityType.Builder.of(SemaforoBlockEntity::new, SEMAFORO.get(), SEMAFORO_BAJO.get(),
                                    SEMAFORO_COPIA.get())
                            .build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> PESTANA = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + BetterTrainSignals.MOD_ID))
                    .icon(() -> SEMAFORO_ITEM.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(SEMAFORO_ITEM.get());
                        output.accept(SEMAFORO_COPIA_ITEM.get());
                        output.accept(SEMAFORO_BAJO_ITEM.get());
                        output.accept(POSTE_ITEM.get());
                        output.accept(MEDIO_POSTE_ITEM.get());
                        output.accept(POSTE_COPIA_ITEM.get());
                        output.accept(MEDIO_POSTE_COPIA_ITEM.get());
                        output.accept(POSTE_PLACA_ITEM.get());
                        output.accept(POSTE_PLACA_COPIA_ITEM.get());
                        output.accept(MAPA.get());
                    })
                    .build());

    private ModBlocks() {}
}
