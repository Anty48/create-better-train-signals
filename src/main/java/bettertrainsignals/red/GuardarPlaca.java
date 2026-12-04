package bettertrainsignals.red;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;


import bettertrainsignals.block.PlacaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Cliente -> servidor: el texto nuevo de un poste con placa (como mucho 6 simbolos) y la altura de la placa. */
public record GuardarPlaca(BlockPos pos, String texto, int altura) implements CustomPacketPayload {
    public static final Type<GuardarPlaca> TYPE = new Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(bettertrainsignals.BetterTrainSignals.MOD_ID, "guardar_placa"));
    public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, GuardarPlaca> STREAM_CODEC =
            StreamCodec.of((buf, m) -> encode(m, buf), GuardarPlaca::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public static void encode(GuardarPlaca m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeUtf(m.texto, 64);
        buf.writeVarInt(m.altura);
    }

    public static GuardarPlaca decode(FriendlyByteBuf buf) {
        return new GuardarPlaca(buf.readBlockPos(), buf.readUtf(64), buf.readVarInt());
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> manejar(this, ctx.player()));
    }

    private static void manejar(GuardarPlaca m, net.minecraft.world.entity.player.Player jugadorCtx) {
        ServerPlayer jugador = jugadorCtx instanceof ServerPlayer p ? p : null;
        if (jugador == null || !jugador.level().isLoaded(m.pos) || jugador.distanceToSqr(m.pos.getCenter()) > 16 * 16)
            return;
        if (jugador.level().getBlockEntity(m.pos) instanceof PlacaBlockEntity be)
            be.setTexto(m.texto, m.altura);
    }
}
