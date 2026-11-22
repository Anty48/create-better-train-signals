package bettertrainsignals.red;

import bettertrainsignals.BetterTrainSignals;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Canal de red del mod: abrir la ventana del semaforo y guardar lo que se cambia en ella. */
public final class ModRed {
    private static final String VERSION = "1";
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
    }

    private ModRed() {}
}
