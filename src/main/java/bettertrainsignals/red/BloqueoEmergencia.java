package bettertrainsignals.red;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;


import bettertrainsignals.block.SemaforoBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * Cliente -> servidor: bloqueo de emergencia de un semaforo (desde el centro de control) o quitarlo (desde el
 * centro de control o desde la ventana del propio semaforo). Bloqueado, el semaforo esta en rojo pase lo que pase.
 */
public record BloqueoEmergencia(BlockPos pos, boolean bloquear) implements CustomPacketPayload {
    public static final Type<BloqueoEmergencia> TYPE = new Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(bettertrainsignals.BetterTrainSignals.MOD_ID, "bloqueo_emergencia"));
    public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, BloqueoEmergencia> STREAM_CODEC =
            StreamCodec.of((buf, m) -> encode(m, buf), BloqueoEmergencia::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public static void encode(BloqueoEmergencia m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.bloquear);
    }

    public static BloqueoEmergencia decode(FriendlyByteBuf buf) {
        return new BloqueoEmergencia(buf.readBlockPos(), buf.readBoolean());
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> manejar(this, ctx.player()));
    }

    private static void manejar(BloqueoEmergencia m, net.minecraft.world.entity.player.Player jugadorCtx) {
        ServerPlayer jugador = jugadorCtx instanceof ServerPlayer p ? p : null;
        if (jugador == null || !jugador.level().isLoaded(m.pos))
            return;
        if (jugador.level().getBlockEntity(m.pos) instanceof SemaforoBlockEntity be)
            be.setBloqueado(m.bloquear);
    }
}
