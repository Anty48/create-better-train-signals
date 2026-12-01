package bettertrainsignals.red;

import java.util.function.Supplier;

import bettertrainsignals.block.SemaforoBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * Cliente -> servidor: bloqueo de emergencia de un semaforo (desde el centro de control) o quitarlo (desde el
 * centro de control o desde la ventana del propio semaforo). Bloqueado, el semaforo esta en rojo pase lo que pase.
 */
public record BloqueoEmergencia(BlockPos pos, boolean bloquear) {

    public static void encode(BloqueoEmergencia m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.bloquear);
    }

    public static BloqueoEmergencia decode(FriendlyByteBuf buf) {
        return new BloqueoEmergencia(buf.readBlockPos(), buf.readBoolean());
    }

    public static void handle(BloqueoEmergencia m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer jugador = ctx.get().getSender();
        ctx.get().setPacketHandled(true);
        if (jugador == null || !jugador.level().isLoaded(m.pos))
            return;
        if (jugador.level().getBlockEntity(m.pos) instanceof SemaforoBlockEntity be)
            be.setBloqueado(m.bloquear);
    }
}
