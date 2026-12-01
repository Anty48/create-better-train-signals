package bettertrainsignals.red;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;


import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.senal.ConfigSemaforo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Cliente -> servidor: "save to default". Guarda las luces (colores, indicaciones, parpadeo, retardo) y la marca
 * de la via en el jugador; los semaforos del mismo tipo que coloque despues empiezan asi. Cada tipo de senal
 * (alta, baja) tiene su clave. Va en la parte persistente (sobrevive a morir).
 */
public record GuardarDefecto(String clave, CompoundTag config) implements CustomPacketPayload {
    public static final Type<GuardarDefecto> TYPE = new Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(bettertrainsignals.BetterTrainSignals.MOD_ID, "guardar_defecto"));
    public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, GuardarDefecto> STREAM_CODEC =
            StreamCodec.of((buf, m) -> encode(m, buf), GuardarDefecto::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    private static String clave(String tipo) {
        return BetterTrainSignals.MOD_ID + ":" + tipo;
    }

    public static CompoundTag leer(Player jugador, String tipo) {
        CompoundTag persistente = jugador.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return persistente.contains(clave(tipo)) ? persistente.getCompound(clave(tipo)) : null;
    }

    public static void encode(GuardarDefecto m, FriendlyByteBuf buf) {
        buf.writeUtf(m.clave, 64);
        buf.writeNbt(m.config);
    }

    public static GuardarDefecto decode(FriendlyByteBuf buf) {
        String clave = buf.readUtf(64);
        CompoundTag config = buf.readNbt();
        return new GuardarDefecto(clave, config == null ? new CompoundTag() : config);
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> manejar(this, ctx.player()));
    }

    private static void manejar(GuardarDefecto m, net.minecraft.world.entity.player.Player jugadorCtx) {
        ServerPlayer jugador = jugadorCtx instanceof ServerPlayer p ? p : null;
        if (jugador == null || !m.clave.matches("semaforo(_bajo)?_defecto"))
            return;
        ConfigSemaforo leida = new ConfigSemaforo();
        leida.cargar(m.config);
        leida.quitarEnlaces();
        CompoundTag config = leida.guardar();
        CompoundTag datos = jugador.getPersistentData();
        CompoundTag persistente = datos.getCompound(Player.PERSISTED_NBT_TAG);
        persistente.put(clave(m.clave), config);
        datos.put(Player.PERSISTED_NBT_TAG, persistente);
    }
}
