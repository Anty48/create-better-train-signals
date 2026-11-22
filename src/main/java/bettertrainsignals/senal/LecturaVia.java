package bettertrainsignals.senal;

import java.util.Map;
import java.util.UUID;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalPropagator;

import net.minecraft.core.BlockPos;

/**
 * Lectura del grafo de vias de Create (solo servidor) para el anuncio de parada.
 *
 * Create ya resuelve "que senales cierran la seccion que hay detras de esta" para sus senales de cruce
 * (SignalBoundary#resolveSignalChain usa SignalPropagator#collectChainedSignals). Reutilizamos lo mismo
 * para encontrar el semaforo siguiente cuando el jugador no ha enlazado ninguno.
 */
public final class LecturaVia {

    /** Senal siguiente: frontera de Create, sentido de esa frontera y posicion de su cabeza. */
    public record Objetivo(UUID frontera, boolean lado, BlockPos pos) {}

    /** Grafo que contiene esta frontera, o null si no esta en ninguno (via rota, recien cargado...). */
    public static TrackGraph buscarGrafo(UUID frontera) {
        for (TrackGraph grafo : Create.RAILWAYS.trackNetworks.values())
            if (grafo.getPoint(EdgePointType.SIGNAL, frontera) != null)
                return grafo;
        return null;
    }

    /** Lado de la frontera al que pertenece la cabeza en esa posicion, o null si no esta registrada. */
    public static Boolean ladoDe(SignalBoundary frontera, BlockPos cabeza) {
        for (boolean lado : new boolean[] {true, false})
            if (frontera.blockEntities.get(lado).containsKey(cabeza))
                return lado;
        return null;
    }

    /** Senales que cierran la seccion protegida por este lado de la frontera: id -> lado de esa senal. */
    public static Map<UUID, Boolean> senalesSiguientes(TrackGraph grafo, SignalBoundary frontera, boolean lado) {
        return SignalPropagator.collectChainedSignals(grafo, frontera, lado);
    }

    /**
     * De las senales siguientes, la que tiene la cabeza mas cerca de {@code desde} (sin mirar bifurcaciones:
     * casi siempre es la buena). Null si ninguna tiene cabeza en ese sentido.
     */
    public static Objetivo masCercana(TrackGraph grafo, Map<UUID, Boolean> siguientes, BlockPos desde) {
        Objetivo mejor = null;
        double mejorDist = Double.MAX_VALUE;
        for (Map.Entry<UUID, Boolean> e : siguientes.entrySet()) {
            SignalBoundary otra = grafo.getPoint(EdgePointType.SIGNAL, e.getKey());
            if (otra == null)
                continue;
            for (BlockPos cabeza : otra.blockEntities.get(e.getValue()).keySet()) {
                double d = cabeza.distSqr(desde);
                if (d < mejorDist) {
                    mejorDist = d;
                    mejor = new Objetivo(e.getKey(), e.getValue(), cabeza);
                }
            }
        }
        return mejor;
    }

    /** True si ese sentido de esa frontera esta en rojo (via ocupada). False si no existe. */
    public static boolean enRojo(TrackGraph grafo, UUID frontera, boolean lado) {
        if (grafo == null)
            return false;
        SignalBoundary senal = grafo.getPoint(EdgePointType.SIGNAL, frontera);
        return senal != null && senal.cachedStates.get(lado) == SignalState.RED;
    }

    private LecturaVia() {}
}
