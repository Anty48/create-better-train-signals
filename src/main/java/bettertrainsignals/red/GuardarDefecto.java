package bettertrainsignals.red;

import java.util.function.Supplier;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.senal.ConfigSemaforo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;

/**
 * Cliente -> servidor: "save to default". Guarda las luces (colores, indicaciones, parpadeo, retardo) y la marca
 * de la via en el jugador; los semaforos del mismo tipo que coloque despues empiezan asi. Cada tipo de senal
 * (alta, baja) tiene su clave. Va en la parte persistente (sobrevive a morir).
 */
public record GuardarDefecto(String clave, CompoundTag config) {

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

    public static void handle(GuardarDefecto m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer jugador = ctx.get().getSender();
        ctx.get().setPacketHandled(true);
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
