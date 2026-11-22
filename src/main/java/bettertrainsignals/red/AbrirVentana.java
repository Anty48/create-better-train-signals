package bettertrainsignals.red;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.block.SemaforoBlockEntity;
import bettertrainsignals.senal.RegistroSemaforos;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Servidor -> cliente: abre la ventana de un semaforo con su configuracion, los semaforos que se pueden
 * enlazar (misma dimension) y cual seria el automatico.
 *
 * @param autoPos    semaforo siguiente mas cercano (null si no hay)
 * @param autoNombre su nombre si es uno de los nuestros ("" si es una senal normal de Create)
 */
public record AbrirVentana(BlockPos pos, String nombre, CompoundTag config, BlockPos autoPos, String autoNombre,
                           List<Candidato> candidatos) implements CustomPacketPayload {
    public static final Type<AbrirVentana> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(BetterTrainSignals.MOD_ID, "abrir_ventana"));
    public static final StreamCodec<FriendlyByteBuf, AbrirVentana> STREAM_CODEC =
            StreamCodec.of((buf, m) -> encode(m, buf), AbrirVentana::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record Candidato(BlockPos pos, String nombre) {}

    public static void enviar(ServerPlayer jugador, SemaforoBlockEntity be) {
        RegistroSemaforos registro = RegistroSemaforos.de(jugador.server);
        List<Candidato> candidatos = new ArrayList<>();
        for (RegistroSemaforos.Entrada e : registro.deDimension(be.getLevel().dimension()))
            if (!e.pos().equals(be.getBlockPos()))
                candidatos.add(new Candidato(e.pos(), e.nombre()));
        candidatos.sort(Comparator.comparing(Candidato::nombre, AbrirVentana::compararNatural));

        BlockPos auto = be.objetivoAutomatico();
        RegistroSemaforos.Entrada deAuto = auto == null ? null : registro.get(be.getLevel().dimension(), auto);
        PacketDistributor.sendToPlayer(jugador, new AbrirVentana(be.getBlockPos(),
                be.getNombre(), be.config.guardar(), auto, deAuto == null ? "" : deAuto.nombre(), candidatos));
    }

    /** "Signal #2" antes que "Signal #10". */
    public static int compararNatural(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            char ca = a.charAt(i), cb = b.charAt(j);
            if (Character.isDigit(ca) && Character.isDigit(cb)) {
                int fi = i, fj = j;
                while (fi < a.length() && Character.isDigit(a.charAt(fi)))
                    fi++;
                while (fj < b.length() && Character.isDigit(b.charAt(fj)))
                    fj++;
                String na = a.substring(i, fi).replaceFirst("^0+(?=.)", ""), nb = b.substring(j, fj).replaceFirst("^0+(?=.)", "");
                int c = na.length() != nb.length() ? Integer.compare(na.length(), nb.length()) : na.compareTo(nb);
                if (c != 0)
                    return c;
                i = fi;
                j = fj;
            } else {
                int c = Character.compare(Character.toLowerCase(ca), Character.toLowerCase(cb));
                if (c != 0)
                    return c;
                i++;
                j++;
            }
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }

    public static void encode(AbrirVentana m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeUtf(m.nombre);
        buf.writeNbt(m.config);
        buf.writeBoolean(m.autoPos != null);
        if (m.autoPos != null)
            buf.writeBlockPos(m.autoPos);
        buf.writeUtf(m.autoNombre);
        buf.writeVarInt(m.candidatos.size());
        for (Candidato c : m.candidatos) {
            buf.writeBlockPos(c.pos());
            buf.writeUtf(c.nombre());
        }
    }

    public static AbrirVentana decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        String nombre = buf.readUtf();
        CompoundTag config = buf.readNbt();
        BlockPos auto = buf.readBoolean() ? buf.readBlockPos() : null;
        String autoNombre = buf.readUtf();
        int n = buf.readVarInt();
        List<Candidato> candidatos = new ArrayList<>(n);
        for (int i = 0; i < n; i++)
            candidatos.add(new Candidato(buf.readBlockPos(), buf.readUtf()));
        return new AbrirVentana(pos, nombre, config == null ? new CompoundTag() : config, auto, autoNombre, candidatos);
    }

    public void handle(IPayloadContext ctx) {
        // Solo se registra hacia el cliente: el handler corre siempre en el cliente.
        ctx.enqueueWork(() -> bettertrainsignals.client.VentanaSemaforo.abrir(this));
    }
}
