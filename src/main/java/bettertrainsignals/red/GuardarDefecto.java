package bettertrainsignals.red;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.senal.ConfigSemaforo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Cliente -> servidor: "save to default". Guarda las luces (colores e indicaciones) en el jugador; los
 * semaforos que coloque despues empiezan con ellas. Va en la parte persistente (sobrevive a morir).
 */
public record GuardarDefecto(CompoundTag config) implements CustomPacketPayload {
    public static final Type<GuardarDefecto> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(BetterTrainSignals.MOD_ID, "guardar_defecto"));
    public static final StreamCodec<FriendlyByteBuf, GuardarDefecto> STREAM_CODEC =
            StreamCodec.of((buf, m) -> buf.writeNbt(m.config), buf -> {
                CompoundTag config = buf.readNbt();
                return new GuardarDefecto(config == null ? new CompoundTag() : config);
            });

    private static final String CLAVE = BetterTrainSignals.MOD_ID + ":semaforo_defecto";

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static CompoundTag leer(Player jugador) {
        CompoundTag persistente = jugador.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return persistente.contains(CLAVE) ? persistente.getCompound(CLAVE) : null;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer jugador))
                return;
            ConfigSemaforo leida = new ConfigSemaforo();
            leida.cargar(config);
            leida.quitarEnlaces();
            CompoundTag datos = jugador.getPersistentData();
            CompoundTag persistente = datos.getCompound(Player.PERSISTED_NBT_TAG);
            persistente.put(CLAVE, leida.guardar());
            datos.put(Player.PERSISTED_NBT_TAG, persistente);
        });
    }
}
