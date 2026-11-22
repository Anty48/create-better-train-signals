package bettertrainsignals.red;

import java.util.function.Supplier;

import bettertrainsignals.block.SemaforoBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Cliente -> servidor: lo que se ha cambiado en la ventana del semaforo (se manda al cerrarla). */
public record GuardarSemaforo(BlockPos pos, String nombre, CompoundTag config) {

    public static void encode(GuardarSemaforo m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeUtf(m.nombre, 64);
        buf.writeNbt(m.config);
    }

    public static GuardarSemaforo decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        String nombre = buf.readUtf(64);
        CompoundTag config = buf.readNbt();
        return new GuardarSemaforo(pos, nombre, config == null ? new CompoundTag() : config);
    }

    public static void handle(GuardarSemaforo m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer jugador = ctx.get().getSender();
        ctx.get().setPacketHandled(true);
        if (jugador == null || !jugador.level().isLoaded(m.pos))
            return;
        if (jugador.distanceToSqr(m.pos.getCenter()) > 16 * 16)
            return;
        if (jugador.level().getBlockEntity(m.pos) instanceof SemaforoBlockEntity be)
            be.aplicar(m.nombre, m.config);
    }
}
