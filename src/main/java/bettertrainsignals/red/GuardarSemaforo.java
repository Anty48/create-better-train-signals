package bettertrainsignals.red;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.block.SemaforoBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente -> servidor: lo que se ha cambiado en la ventana del semaforo (se manda al cerrarla). */
public record GuardarSemaforo(BlockPos pos, String nombre, CompoundTag config) implements CustomPacketPayload {
    public static final Type<GuardarSemaforo> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(BetterTrainSignals.MOD_ID, "guardar_semaforo"));
    public static final StreamCodec<FriendlyByteBuf, GuardarSemaforo> STREAM_CODEC =
            StreamCodec.of((buf, m) -> m.encode(buf), GuardarSemaforo::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeUtf(nombre, 64);
        buf.writeNbt(config);
    }

    private static GuardarSemaforo decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        String nombre = buf.readUtf(64);
        CompoundTag config = buf.readNbt();
        return new GuardarSemaforo(pos, nombre, config == null ? new CompoundTag() : config);
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer jugador) || !jugador.level().isLoaded(pos))
                return;
            if (jugador.distanceToSqr(pos.getCenter()) > 16 * 16)
                return;
            if (jugador.level().getBlockEntity(pos) instanceof SemaforoBlockEntity be)
                be.aplicar(nombre, config);
        });
    }
}
