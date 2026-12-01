package bettertrainsignals.red;

import java.util.function.Supplier;

import bettertrainsignals.block.PlacaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Cliente -> servidor: el texto nuevo de un poste con placa (como mucho 6 simbolos). */
public record GuardarPlaca(BlockPos pos, String texto) {

    public static void encode(GuardarPlaca m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeUtf(m.texto, 64);
    }

    public static GuardarPlaca decode(FriendlyByteBuf buf) {
        return new GuardarPlaca(buf.readBlockPos(), buf.readUtf(64));
    }

    public static void handle(GuardarPlaca m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer jugador = ctx.get().getSender();
        ctx.get().setPacketHandled(true);
        if (jugador == null || !jugador.level().isLoaded(m.pos) || jugador.distanceToSqr(m.pos.getCenter()) > 16 * 16)
            return;
        if (jugador.level().getBlockEntity(m.pos) instanceof PlacaBlockEntity be)
            be.setTexto(m.texto);
    }
}
