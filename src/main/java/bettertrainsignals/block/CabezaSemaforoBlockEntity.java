package bettertrainsignals.block;

import java.util.Map;
import java.util.UUID;

import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.signal.SignalBlockEntity;
import com.simibubi.create.content.trains.signal.SignalBoundary;

import bettertrainsignals.ModBlocks;
import bettertrainsignals.senal.Aspecto;
import bettertrainsignals.senal.ConfigCabeza;
import bettertrainsignals.senal.LecturaVia;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * La senal de Create (estado rojo/verde, frontera en la via) mas nuestro aspecto con ambar y la personalizacion.
 * El aspecto se calcula en el servidor y se sincroniza al cliente, que es quien pinta los focos.
 */
public class CabezaSemaforoBlockEntity extends SignalBlockEntity {
    /** Cada cuantos ticks se recalcula el aspecto. */
    private static final int PERIODO_ASPECTO = 4;
    /** Cada cuantos ticks se rehace la lista de senales siguientes (cambios de via, agujas nuevas...). */
    private static final int PERIODO_SIGUIENTES = 100;

    public final ConfigCabeza config = new ConfigCabeza();
    private Aspecto aspecto = Aspecto.APAGADO;

    private int contador;
    private TrackGraph grafo;
    private Map<UUID, Boolean> siguientes;
    private int edadSiguientes;

    public CabezaSemaforoBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlocks.CABEZA_SEMAFORO_BE.get(), pos, state);
    }

    public CabezaSemaforoBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Aspecto getAspecto() {
        return aspecto;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || ++contador % PERIODO_ASPECTO != 0)
            return;
        Aspecto nuevo = config.aspectoVisible(calcularAspecto());
        if (nuevo != aspecto) {
            aspecto = nuevo;
            notifyUpdate();
        }
    }

    private Aspecto calcularAspecto() {
        return switch (getState()) {
            case RED -> Aspecto.ROJO;
            // Create pone amarillo en senales de cruce con solo algunas salidas libres
            case YELLOW -> Aspecto.AMBAR;
            case GREEN -> config.usarAmbar && siguienteEnRojo() ? Aspecto.AMBAR : Aspecto.VERDE;
            default -> Aspecto.APAGADO;
        };
    }

    private boolean siguienteEnRojo() {
        SignalBoundary frontera = getSignal();
        if (frontera == null)
            return false;
        Boolean lado = LecturaVia.ladoDe(frontera, worldPosition);
        if (lado == null)
            return false;

        edadSiguientes += PERIODO_ASPECTO;
        if (grafo == null || siguientes == null || edadSiguientes >= PERIODO_SIGUIENTES) {
            grafo = LecturaVia.buscarGrafo(frontera);
            siguientes = grafo == null ? null : LecturaVia.senalesSiguientes(grafo, frontera, lado);
            edadSiguientes = 0;
        }
        if (grafo == null || siguientes == null)
            return false;

        Boolean rojo = LecturaVia.algunaEnRojo(grafo, siguientes);
        if (rojo == null) { // alguna senal desaparecio: recalcular en el proximo ciclo
            siguientes = null;
            return false;
        }
        return rojo;
    }

    @Override
    protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.put("Config", config.guardar());
        tag.putInt("Aspecto", aspecto.ordinal());
    }

    @Override
    protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        config.cargar(tag.getCompound("Config"));
        aspecto = Aspecto.porIndice(tag.getInt("Aspecto"));
    }
}
