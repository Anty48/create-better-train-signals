package bettertrainsignals.client;

import bettertrainsignals.ModBlocks;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

public final class ClientSetup {

    public static void registrar(IEventBus bus) {
        bus.addListener(ClientSetup::alRegistrarRenderers);
    }

    private static void alRegistrarRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.CABEZA_SEMAFORO_BE.get(), CabezaSemaforoRenderer::new);
    }

    private ClientSetup() {}
}
