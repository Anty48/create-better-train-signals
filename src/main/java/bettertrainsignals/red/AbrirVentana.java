package bettertrainsignals.red;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import bettertrainsignals.block.SemaforoBajoBlock;
import bettertrainsignals.block.SemaforoBlockEntity;
import bettertrainsignals.senal.Indicacion;
import bettertrainsignals.senal.RegistroSemaforos;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Servidor -> cliente: abre la ventana de un semaforo con su configuracion, los semaforos que se pueden
 * enlazar (misma dimension) y cual seria el automatico.
 *
 * @param autoPos    semaforo siguiente mas cercano (null si no hay)
 * @param autoNombre su nombre si es uno de los nuestros ("" si es una senal normal de Create)
 * @param autoInfo   que luces tiene el automatico (bits de {@link #CONOCIDO} etc.)
 * @param baja       si es la senal baja (4 focos fijos en 2x2) en lugar del semaforo alto
 */
public record AbrirVentana(BlockPos pos, String nombre, CompoundTag config, BlockPos autoPos, String autoNombre,
                           int autoInfo, boolean baja, boolean bloqueado, List<Candidato> candidatos) implements CustomPacketPayload {
    public static final Type<AbrirVentana> TYPE = new Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(bettertrainsignals.BetterTrainSignals.MOD_ID, "abrir_ventana"));
    public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, AbrirVentana> STREAM_CODEC =
            StreamCodec.of((buf, m) -> encode(m, buf), AbrirVentana::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    /** Bits de informacion de un semaforo enlazable, para avisar de enlaces que no tienen sentido. */
    public static final int CONOCIDO = 1, CON_ANUNCIO = 2, CON_OCUPADA = 4, SENAL_CREATE = 8;

    public record Candidato(BlockPos pos, String nombre, int info) {}

    /** Que luces tiene el semaforo de esa posicion (0 si no esta cargado: entonces no se avisa de nada). */
    private static int info(Level level, BlockPos pos) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof SemaforoBlockEntity otro))
            return 0;
        return CONOCIDO | (otro.config.tiene(Indicacion.ANUNCIO_PARADA) ? CON_ANUNCIO : 0)
                | (otro.config.tiene(Indicacion.VIA_OCUPADA) ? CON_OCUPADA : 0);
    }

    public static void enviar(ServerPlayer jugador, SemaforoBlockEntity be) {
        RegistroSemaforos registro = RegistroSemaforos.de(jugador.server);
        List<Candidato> candidatos = new ArrayList<>();
        for (RegistroSemaforos.Entrada e : registro.deDimension(be.getLevel().dimension()))
            if (!e.pos().equals(be.getBlockPos()))
                candidatos.add(new Candidato(e.pos(), e.nombre(), info(be.getLevel(), e.pos())));
        candidatos.sort(Comparator.comparing(Candidato::nombre, AbrirVentana::compararNatural));

        be.resolverAutos(); // el automatico de cada funcion queda fijo en su configuracion
        BlockPos auto = be.objetivoAutomatico();
        RegistroSemaforos.Entrada deAuto = auto == null ? null : registro.get(be.getLevel().dimension(), auto);
        // una senal normal de Create se pone en rojo pero nunca en anuncio de parada
        int autoInfo = auto == null ? 0 : deAuto == null ? CONOCIDO | CON_OCUPADA | SENAL_CREATE : info(be.getLevel(), auto);
        boolean baja = be.getBlockState().getBlock() instanceof SemaforoBajoBlock;
        PacketDistributor.sendToPlayer(jugador, new AbrirVentana(be.getBlockPos(),
                be.getNombre(), be.config.guardar(), auto, deAuto == null ? "" : deAuto.nombre(), autoInfo, baja,
                be.isBloqueado(), candidatos));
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
        buf.writeByte(m.autoInfo);
        buf.writeBoolean(m.baja);
        buf.writeBoolean(m.bloqueado);
        buf.writeVarInt(m.candidatos.size());
        for (Candidato c : m.candidatos) {
            buf.writeBlockPos(c.pos());
            buf.writeUtf(c.nombre());
            buf.writeByte(c.info());
        }
    }

    public static AbrirVentana decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        String nombre = buf.readUtf();
        CompoundTag config = buf.readNbt();
        BlockPos auto = buf.readBoolean() ? buf.readBlockPos() : null;
        String autoNombre = buf.readUtf();
        int autoInfo = buf.readByte();
        boolean baja = buf.readBoolean();
        boolean bloqueado = buf.readBoolean();
        int n = buf.readVarInt();
        List<Candidato> candidatos = new ArrayList<>(n);
        for (int i = 0; i < n; i++)
            candidatos.add(new Candidato(buf.readBlockPos(), buf.readUtf(), buf.readByte()));
        return new AbrirVentana(pos, nombre, config == null ? new CompoundTag() : config, auto, autoNombre, autoInfo,
                baja, bloqueado, candidatos);
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> manejar(this, ctx.player()));
    }

    private static void manejar(AbrirVentana m, net.minecraft.world.entity.player.Player jugadorCtx) {
        bettertrainsignals.client.VentanaSemaforo.abrir(m);
    }
}
