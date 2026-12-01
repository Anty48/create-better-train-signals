package bettertrainsignals.red;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;


import bettertrainsignals.block.SemaforoBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Cliente -> servidor: lo que se ha cambiado en la ventana del semaforo (se manda al cerrarla). */
public record GuardarSemaforo(BlockPos pos, String nombre, CompoundTag config) implements CustomPacketPayload {
    public static final Type<GuardarSemaforo> TYPE = new Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(bettertrainsignals.BetterTrainSignals.MOD_ID, "guardar_semaforo"));
    public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, GuardarSemaforo> STREAM_CODEC =
            StreamCodec.of((buf, m) -> encode(m, buf), GuardarSemaforo::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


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

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> manejar(this, ctx.player()));
    }

    private static void manejar(GuardarSemaforo m, net.minecraft.world.entity.player.Player jugadorCtx) {
        ServerPlayer jugador = jugadorCtx instanceof ServerPlayer p ? p : null;
        if (jugador == null || !jugador.level().isLoaded(m.pos))
            return;
        if (jugador.distanceToSqr(m.pos.getCenter()) > 16 * 16)
            return;
        if (jugador.level().getBlockEntity(m.pos) instanceof SemaforoBlockEntity be)
            be.aplicar(m.nombre, m.config);
    }
}
