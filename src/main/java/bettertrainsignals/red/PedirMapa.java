package bettertrainsignals.red;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;


import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Cliente -> servidor: el mapa abierto pide los datos otra vez (cada pocos segundos, para ver las luces al dia). */
public record PedirMapa() implements CustomPacketPayload {
    public static final Type<PedirMapa> TYPE = new Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(bettertrainsignals.BetterTrainSignals.MOD_ID, "pedir_mapa"));
    public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, PedirMapa> STREAM_CODEC =
            StreamCodec.of((buf, m) -> encode(m, buf), PedirMapa::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public static void encode(PedirMapa m, FriendlyByteBuf buf) {}

    public static PedirMapa decode(FriendlyByteBuf buf) {
        return new PedirMapa();
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> manejar(this, ctx.player()));
    }

    private static void manejar(PedirMapa m, net.minecraft.world.entity.player.Player jugadorCtx) {
        ServerPlayer jugador = jugadorCtx instanceof ServerPlayer p ? p : null;
        if (jugador != null)
            DatosMapa.enviar(jugador, false);
    }
}
