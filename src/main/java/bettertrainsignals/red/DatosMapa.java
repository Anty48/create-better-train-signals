package bettertrainsignals.red;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

import bettertrainsignals.block.SemaforoBlockEntity;
import bettertrainsignals.senal.RegistroSemaforos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * Servidor -> cliente: todos los semaforos de la dimension del jugador para el mapa de senales. Cada uno es una
 * etiqueta con Pos (long), Nombre y lo del resumen (SemaforoBlockEntity#resumen): de los cargados, al momento;
 * de los demas, el ultimo que se guardo.
 *
 * @param abrir true = abre el mapa; false = solo refresca uno ya abierto
 */
public record DatosMapa(List<CompoundTag> semaforos, CompoundTag extra, boolean abrir) implements CustomPacketPayload {
    public static final Type<DatosMapa> TYPE = new Type<>(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(bettertrainsignals.BetterTrainSignals.MOD_ID, "datos_mapa"));
    public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, DatosMapa> STREAM_CODEC =
            StreamCodec.of((buf, m) -> encode(m, buf), DatosMapa::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public static void enviar(ServerPlayer jugador, boolean abrir) {
        RegistroSemaforos registro = RegistroSemaforos.de(jugador.server);
        var level = jugador.serverLevel();
        List<CompoundTag> lista = new ArrayList<>();
        for (RegistroSemaforos.Entrada e : registro.deDimension(level.dimension())) {
            CompoundTag t;
            if (level.isLoaded(e.pos()) && level.getBlockEntity(e.pos()) instanceof SemaforoBlockEntity be)
                t = be.resumen();
            else {
                CompoundTag guardado = registro.resumen(level.dimension(), e.pos());
                t = guardado == null ? new CompoundTag() : guardado.copy();
            }
            t.putLong("Pos", e.pos().asLong());
            t.putString("Nombre", e.nombre());
            lista.add(t);
        }
        PacketDistributor.sendToPlayer(jugador, new DatosMapa(lista, extra(level), abrir));
    }

    /** Estaciones (nombre y posicion) y trenes (nombre y, de cada vagon, su punto delantero y trasero). */
    private static CompoundTag extra(net.minecraft.server.level.ServerLevel level) {
        CompoundTag t = new CompoundTag();
        net.minecraft.nbt.ListTag estaciones = new net.minecraft.nbt.ListTag();
        for (var grafo : com.simibubi.create.Create.RAILWAYS.trackNetworks.values())
            for (var est : grafo.getPoints(com.simibubi.create.content.trains.graph.EdgePointType.STATION))
                if (level.dimension().equals(est.getBlockEntityDimension()) && est.getBlockEntityPos() != null) {
                    CompoundTag e = new CompoundTag();
                    e.putString("Nombre", est.name);
                    e.putLong("Pos", est.getBlockEntityPos().asLong());
                    var n1 = grafo.locateNode(est.edgeLocation.getFirst());
                    var n2 = grafo.locateNode(est.edgeLocation.getSecond());
                    var arista = n1 == null || n2 == null ? null : grafo.getConnectionsFrom(n1).get(n2);
                    if (arista != null && arista.getLength() > 0) { // donde esta en la via
                        var p = arista.getPosition(grafo, Math.min(1, est.position / arista.getLength()));
                        e.putDouble("VX", p.x);
                        e.putDouble("VZ", p.z);
                        double t0 = Math.min(1, est.position / arista.getLength());
                        var q = arista.getPosition(grafo, Math.min(1, t0 + 0.01));
                        var o = arista.getPosition(grafo, Math.max(0, t0 - 0.01));
                        e.putDouble("DX", q.x - o.x);
                        e.putDouble("DZ", q.z - o.z);
                    }
                    estaciones.add(e);
                }
        t.put("Estaciones", estaciones);
        net.minecraft.nbt.ListTag trenes = new net.minecraft.nbt.ListTag();
        for (var tren : com.simibubi.create.Create.RAILWAYS.trains.values()) {
            if (tren.graph == null)
                continue;
            net.minecraft.nbt.ListTag vagones = new net.minecraft.nbt.ListTag();
            for (var vagon : tren.carriages) {
                var delante = vagon.getLeadingPoint();
                var detras = vagon.getTrailingPoint();
                if (delante.node1 == null || !level.dimension().equals(delante.node1.getLocation().getDimension()))
                    continue;
                var a = delante.getPosition(tren.graph);
                var b = detras.getPosition(tren.graph);
                CompoundTag v = new CompoundTag();
                v.putDouble("AX", a.x);
                v.putDouble("AZ", a.z);
                v.putDouble("BX", b.x);
                v.putDouble("BZ", b.z);
                vagones.add(v);
            }
            if (vagones.isEmpty())
                continue;
            CompoundTag tr = new CompoundTag();
            tr.putString("Nombre", tren.name.getString());
            tr.put("Vagones", vagones);
            trenes.add(tr);
        }
        t.put("Trenes", trenes);
        net.minecraft.nbt.ListTag ocupados = new net.minecraft.nbt.ListTag(); // secciones con tren o reservadas
        for (var e : com.simibubi.create.Create.RAILWAYS.signalEdgeGroups.entrySet())
            if (!e.getValue().trains.isEmpty() || e.getValue().reserved != null)
                ocupados.add(net.minecraft.nbt.NbtUtils.createUUID(e.getKey()));
        t.put("Ocupados", ocupados);
        return t;
    }

    public static void encode(DatosMapa m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.abrir);
        buf.writeNbt(m.extra);
        buf.writeVarInt(m.semaforos.size());
        for (CompoundTag t : m.semaforos)
            buf.writeNbt(t);
    }

    public static DatosMapa decode(FriendlyByteBuf buf) {
        boolean abrir = buf.readBoolean();
        CompoundTag extra = buf.readNbt();
        int n = buf.readVarInt();
        List<CompoundTag> lista = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            CompoundTag t = buf.readNbt();
            if (t != null)
                lista.add(t);
        }
        return new DatosMapa(lista, extra == null ? new CompoundTag() : extra, abrir);
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> manejar(this, ctx.player()));
    }

    private static void manejar(DatosMapa m, net.minecraft.world.entity.player.Player jugadorCtx) {
        bettertrainsignals.client.PantallaMapa.recibir(m);
    }
}
