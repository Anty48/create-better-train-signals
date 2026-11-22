package bettertrainsignals.client;

import bettertrainsignals.ModBlocks;
import bettertrainsignals.ponder.PonderSemaforos;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ClientSetup {

    public static void registrar(IEventBus bus) {
        bus.addListener(ClientSetup::alRegistrarRenderers);
        bus.addListener(ClientSetup::alRegistrarModelos);
        bus.addListener(ClientSetup::alIniciar);
    }

    private static void alRegistrarRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.SEMAFORO_BE.get(), SemaforoRenderer::new);
    }

    /** Las bombillas no son parte de ningun bloque: hay que pedir que se carguen sus modelos. */
    private static void alRegistrarModelos(ModelEvent.RegisterAdditional event) {
        event.register(SemaforoRenderer.NUCLEO);
        event.register(SemaforoRenderer.CRISTAL);
        event.register(SemaforoRenderer.NUCLEO_APAGADO);
        event.register(SemaforoRenderer.CRISTAL_APAGADO);
    }

    private static void alIniciar(FMLClientSetupEvent event) {
        event.enqueueWork(() -> PonderIndex.addPlugin(new PonderSemaforos()));
    }

    private ClientSetup() {}
}
