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
 * Cliente -> servidor: "save to default". Guarda las luces (colores e indicaciones) en el jugador; los
 * semaforos que coloque despues empiezan con ellas. Va en la parte persistente (sobrevive a morir).
 */
public record GuardarDefecto(CompoundTag config) {
    private static final String CLAVE = BetterTrainSignals.MOD_ID + ":semaforo_defecto";

    public static CompoundTag leer(Player jugador) {
        CompoundTag persistente = jugador.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return persistente.contains(CLAVE) ? persistente.getCompound(CLAVE) : null;
    }

    public static void encode(GuardarDefecto m, FriendlyByteBuf buf) {
        buf.writeNbt(m.config);
    }

    public static GuardarDefecto decode(FriendlyByteBuf buf) {
        CompoundTag config = buf.readNbt();
        return new GuardarDefecto(config == null ? new CompoundTag() : config);
    }

    public static void handle(GuardarDefecto m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer jugador = ctx.get().getSender();
        ctx.get().setPacketHandled(true);
        if (jugador == null)
            return;
        ConfigSemaforo leida = new ConfigSemaforo();
        leida.cargar(m.config);
        leida.quitarEnlaces();
        CompoundTag config = leida.guardar();
        CompoundTag datos = jugador.getPersistentData();
        CompoundTag persistente = datos.getCompound(Player.PERSISTED_NBT_TAG);
        persistente.put(CLAVE, config);
        datos.put(Player.PERSISTED_NBT_TAG, persistente);
    }
}
