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
 * Lectura del grafo de vias de Create (solo servidor) para calcular el ambar.
 *
 * Create ya resuelve "que senales cierran la seccion que hay detras de esta" para sus senales de cruce
 * (SignalBoundary#resolveSignalChain usa SignalPropagator#collectChainedSignals). Reutilizamos lo mismo:
 * si alguna de esas senales siguientes esta en rojo, la nuestra pasa a ambar.
 */
public final class LecturaVia {

    /** Grafo que contiene esta frontera, o null si no esta en ninguno (via rota, recien cargado...). */
    public static TrackGraph buscarGrafo(SignalBoundary frontera) {
        for (TrackGraph grafo : Create.RAILWAYS.trackNetworks.values())
            if (grafo.getPoint(EdgePointType.SIGNAL, frontera.id) != null)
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
     * Devuelve true si alguna senal siguiente (con cabeza en ese lado) esta en rojo,
     * false si ninguna lo esta, o null si el mapa ya no es valido y hay que recalcularlo.
     */
    public static Boolean algunaEnRojo(TrackGraph grafo, Map<UUID, Boolean> siguientes) {
        boolean rojo = false;
        for (Map.Entry<UUID, Boolean> e : siguientes.entrySet()) {
            SignalBoundary otra = grafo.getPoint(EdgePointType.SIGNAL, e.getKey());
            if (otra == null)
                return null;
            boolean ladoOtra = e.getValue();
            if (otra.blockEntities.get(ladoOtra).isEmpty())
                continue; // frontera sin cabeza en ese sentido: no muestra nada, no cuenta
            if (otra.cachedStates.get(ladoOtra) == SignalState.RED)
                rojo = true;
        }
        return rojo;
    }

    private LecturaVia() {}
}
