package bettertrainsignals.red;

import bettertrainsignals.BetterTrainSignals;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Red del mod: la ventana del semaforo (abrir, guardar, predeterminado), el mapa de senales, el bloqueo de
 * emergencia y la placa del poste.
 *
 * Port a 1.21: ya no hay SimpleChannel; cada mensaje es un {@code CustomPacketPayload} que se registra
 * aqui y se envia con {@code PacketDistributor}.
 */
@EventBusSubscriber(modid = BetterTrainSignals.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ModRed {
    private static final String VERSION = "3";

    @SubscribeEvent
    public static void registrar(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToClient(AbrirVentana.TYPE, AbrirVentana.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
        registrar.playToServer(GuardarSemaforo.TYPE, GuardarSemaforo.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
        registrar.playToServer(GuardarDefecto.TYPE, GuardarDefecto.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
        registrar.playToClient(DatosMapa.TYPE, DatosMapa.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
        registrar.playToServer(PedirMapa.TYPE, PedirMapa.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
        registrar.playToServer(BloqueoEmergencia.TYPE, BloqueoEmergencia.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
        registrar.playToServer(GuardarPlaca.TYPE, GuardarPlaca.STREAM_CODEC, (p, ctx) -> p.handle(ctx));
    }

    private ModRed() {}
}
