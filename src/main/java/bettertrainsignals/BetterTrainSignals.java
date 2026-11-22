package bettertrainsignals;

import bettertrainsignals.client.ClientSetup;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(BetterTrainSignals.MOD_ID)
public class BetterTrainSignals {
    public static final String MOD_ID = "bettertrainsignals";

    public BetterTrainSignals(IEventBus bus) {
        ModBlocks.BLOCKS.register(bus);
        ModBlocks.ITEMS.register(bus);
        ModBlocks.BLOCK_ENTITIES.register(bus);
        ModBlocks.CREATIVE_TABS.register(bus);
        if (FMLEnvironment.dist == Dist.CLIENT)
            ClientSetup.registrar(bus);
    }
}
