package bettertrainsignals;

import java.util.function.ToIntFunction;

import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.track.TrackTargetingBlockItem;

import bettertrainsignals.block.PosteBlock;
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
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, BetterTrainSignals.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BetterTrainSignals.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, BetterTrainSignals.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BetterTrainSignals.MOD_ID);

    /** Luz que dan el semaforo y su cima con alguna luz encendida. */
    private static final ToIntFunction<BlockState> LUZ = s -> s.getValue(SemaforoBlock.ENCENDIDA) ? 15 : 0;

    /** Semaforo basico espanol: se enlaza a la via y hace de senal de Create (misma frontera, mismo bloqueo). */
    public static final RegistryObject<SemaforoBlock> SEMAFORO = BLOCKS.register("semaforo_basico",
            () -> new SemaforoBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(LUZ)
                    .noOcclusion()));

    /** Parte de arriba del semaforo, invisible: recoge los clics de la cabeza (no tiene item). */
    public static final RegistryObject<SemaforoCimaBlock> CIMA = BLOCKS.register("semaforo_cima",
            () -> new SemaforoCimaBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(LUZ)
                    .noOcclusion()
                    .noLootTable()));

    /** Se coloca como la senal de Create: primero clic en la via, luego donde va el semaforo. */
    public static final RegistryObject<Item> SEMAFORO_ITEM = ITEMS.register("semaforo_basico",
            () -> new TrackTargetingBlockItem(SEMAFORO.get(), new Item.Properties(), EdgePointType.SIGNAL));

    /** Poste: el de abajo lleva base, los de encima no. */
    public static final RegistryObject<PosteBlock> POSTE = BLOCKS.register("poste_semaforo",
            () -> new PosteBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(1.8f, 6.0f)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));

    public static final RegistryObject<Item> POSTE_ITEM = ITEMS.register("poste_semaforo",
            () -> new BlockItem(POSTE.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<SemaforoBlockEntity>> SEMAFORO_BE =
            BLOCK_ENTITIES.register("semaforo_basico",
                    () -> BlockEntityType.Builder.of(SemaforoBlockEntity::new, SEMAFORO.get()).build(null));

    public static final RegistryObject<CreativeModeTab> PESTANA = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + BetterTrainSignals.MOD_ID))
                    .icon(() -> SEMAFORO_ITEM.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(SEMAFORO_ITEM.get());
                        output.accept(POSTE_ITEM.get());
                    })
                    .build());

    private ModBlocks() {}
}
