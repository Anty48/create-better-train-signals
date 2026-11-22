package bettertrainsignals.red;

import bettertrainsignals.BetterTrainSignals;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Red del mod: abrir la ventana del semaforo y guardar lo que se cambia en ella.
 *
 * Port a 1.21: ya no hay SimpleChannel; cada mensaje es un {@code CustomPacketPayload} que se registra
 * aqui y se envia con {@code PacketDistributor}.
 */
@EventBusSubscriber(modid = BetterTrainSignals.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ModRed {
    private static final String VERSION = "1";

    @SubscribeEvent
    public static void registrar(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToClient(AbrirVentana.TYPE, AbrirVentana.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
        registrar.playToServer(GuardarSemaforo.TYPE, GuardarSemaforo.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
        registrar.playToServer(GuardarDefecto.TYPE, GuardarDefecto.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
    }

    private ModRed() {}
}
