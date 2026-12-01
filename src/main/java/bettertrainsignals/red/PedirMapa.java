package bettertrainsignals.red;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Cliente -> servidor: el mapa abierto pide los datos otra vez (cada pocos segundos, para ver las luces al dia). */
public record PedirMapa() {

    public static void encode(PedirMapa m, FriendlyByteBuf buf) {}

    public static PedirMapa decode(FriendlyByteBuf buf) {
        return new PedirMapa();
    }

    public static void handle(PedirMapa m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer jugador = ctx.get().getSender();
        ctx.get().setPacketHandled(true);
        if (jugador != null)
            DatosMapa.enviar(jugador, false);
    }
}
