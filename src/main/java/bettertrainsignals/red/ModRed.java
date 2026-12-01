package bettertrainsignals.red;

import bettertrainsignals.BetterTrainSignals;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Canal de red del mod: la ventana del semaforo (abrir, guardar, predeterminado) y el mapa de senales. */
public final class ModRed {
    private static final String VERSION = "3";
    public static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BetterTrainSignals.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void registrar() {
        CANAL.messageBuilder(AbrirVentana.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AbrirVentana::encode)
                .decoder(AbrirVentana::decode)
                .consumerMainThread(AbrirVentana::handle)
                .add();
        CANAL.messageBuilder(GuardarSemaforo.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GuardarSemaforo::encode)
                .decoder(GuardarSemaforo::decode)
                .consumerMainThread(GuardarSemaforo::handle)
                .add();
        CANAL.messageBuilder(GuardarDefecto.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GuardarDefecto::encode)
                .decoder(GuardarDefecto::decode)
                .consumerMainThread(GuardarDefecto::handle)
                .add();
        CANAL.messageBuilder(DatosMapa.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DatosMapa::encode)
                .decoder(DatosMapa::decode)
                .consumerMainThread(DatosMapa::handle)
                .add();
        CANAL.messageBuilder(PedirMapa.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PedirMapa::encode)
                .decoder(PedirMapa::decode)
                .consumerMainThread(PedirMapa::handle)
                .add();
        CANAL.messageBuilder(BloqueoEmergencia.class, 5, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BloqueoEmergencia::encode)
                .decoder(BloqueoEmergencia::decode)
                .consumerMainThread(BloqueoEmergencia::handle)
                .add();
        CANAL.messageBuilder(GuardarPlaca.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GuardarPlaca::encode)
                .decoder(GuardarPlaca::decode)
                .consumerMainThread(GuardarPlaca::handle)
                .add();
    }

    private ModRed() {}
}
