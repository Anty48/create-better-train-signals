package bettertrainsignals;

import bettertrainsignals.client.ClientSetup;
import bettertrainsignals.red.ModRed;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(BetterTrainSignals.MOD_ID)
public class BetterTrainSignals {
    public static final String MOD_ID = "bettertrainsignals";

    public BetterTrainSignals() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(bus);
        ModBlocks.ITEMS.register(bus);
        ModBlocks.BLOCK_ENTITIES.register(bus);
        ModBlocks.CREATIVE_TABS.register(bus);
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(ModRed::registrar));
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSetup.registrar(bus));
    }
}
