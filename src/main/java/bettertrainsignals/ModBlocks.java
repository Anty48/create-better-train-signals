package bettertrainsignals;

import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.track.TrackTargetingBlockItem;

import bettertrainsignals.block.CabezaSemaforoBlock;
import bettertrainsignals.block.CabezaSemaforoBlockEntity;
import bettertrainsignals.block.SoporteBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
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

    /** Cabeza del semaforo: la que se enlaza a la via. Hace de senal de Create (misma frontera, mismo bloqueo). */
    public static final RegistryObject<CabezaSemaforoBlock> CABEZA_SEMAFORO = BLOCKS.register("cabeza_semaforo",
            () -> new CabezaSemaforoBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()));

    /** Se coloca como la senal de Create: primero clic en la via, luego donde va la cabeza. */
    public static final RegistryObject<Item> CABEZA_SEMAFORO_ITEM = ITEMS.register("cabeza_semaforo",
            () -> new TrackTargetingBlockItem(CABEZA_SEMAFORO.get(), new Item.Properties(), EdgePointType.SIGNAL));

    /** Soporte (mastil, mensula, base): puramente decorativo, tipo y color en el blockstate. */
    public static final RegistryObject<SoporteBlock> SOPORTE = BLOCKS.register("soporte_semaforo",
            () -> new SoporteBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final RegistryObject<Item> SOPORTE_ITEM = ITEMS.register("soporte_semaforo",
            () -> new BlockItem(SOPORTE.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<CabezaSemaforoBlockEntity>> CABEZA_SEMAFORO_BE =
            BLOCK_ENTITIES.register("cabeza_semaforo",
                    () -> BlockEntityType.Builder.of(CabezaSemaforoBlockEntity::new, CABEZA_SEMAFORO.get()).build(null));

    public static final RegistryObject<CreativeModeTab> PESTANA = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + BetterTrainSignals.MOD_ID))
                    .icon(() -> CABEZA_SEMAFORO_ITEM.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(CABEZA_SEMAFORO_ITEM.get());
                        output.accept(SOPORTE_ITEM.get());
                    })
                    .build());

    private ModBlocks() {}
}
