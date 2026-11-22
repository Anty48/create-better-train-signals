package bettertrainsignals.block;

import java.util.Map;
import java.util.UUID;

import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.signal.SignalBlockEntity;
import com.simibubi.create.content.trains.signal.SignalBoundary;

import bettertrainsignals.ModBlocks;
import bettertrainsignals.senal.ConfigSemaforo;
import bettertrainsignals.senal.Indicacion;
import bettertrainsignals.senal.LecturaVia;
import bettertrainsignals.senal.RegistroSemaforos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * La senal de Create (estado rojo/verde, frontera en la via) mas el nombre, las luces y el anuncio de parada.
 * Que luces van encendidas se calcula en el servidor y se sincroniza al cliente, que es quien las pinta.
 */
public class SemaforoBlockEntity extends SignalBlockEntity {
    /** Cada cuantos ticks se recalculan las luces. */
    private static final int PERIODO = 4;
    /** Cada cuantos ticks se rehace la lista de senales siguientes (cambios de via, agujas nuevas...). */
    private static final int PERIODO_SIGUIENTES = 100;

    public final ConfigSemaforo config = new ConfigSemaforo();
    private String nombre = "";
    /** Bit i = luz i encendida. */
    private int encendidas;

    private int contador;
    private TrackGraph grafo;
    private Map<UUID, Boolean> siguientes;
    private LecturaVia.Objetivo automatico;
    private int edadSiguientes;

    public SemaforoBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlocks.SEMAFORO_BE.get(), pos, state);
    }

    public SemaforoBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public boolean encendida(int luz) {
        return (encendidas >> luz & 1) != 0;
    }

    public String getNombre() {
        return nombre;
    }

    @Override
    public void tick() {
        super.tick();
        // solo en el mundo de verdad: en Ponder las luces las pone la escena
        if (!(level instanceof ServerLevel) || ++contador % PERIODO != 0)
            return;
        registrar();
        SemaforoBlock.ponerCima(level, worldPosition, getBlockState());
        int nuevas = calcularEncendidas();
        if (nuevas != encendidas) {
            encendidas = nuevas;
            SemaforoBlock.ponerEncendida(level, worldPosition, nuevas != 0);
            notifyUpdate();
        }
    }

    /** Pone nombre por defecto si no tiene y apunta en el registro el nombre y la frontera actuales. */
    private void registrar() {
        RegistroSemaforos registro = RegistroSemaforos.de(level.getServer());
        if (nombre.isEmpty()) {
            nombre = registro.nombreNuevo();
            notifyUpdate();
        }
        SignalBoundary frontera = getSignal();
        Boolean lado = frontera == null ? null : LecturaVia.ladoDe(frontera, worldPosition);
        registro.poner(new RegistroSemaforos.Entrada(level.dimension(), worldPosition, nombre,
                lado == null ? null : frontera.id, lado != null && lado));
    }

    private int calcularEncendidas() {
        return switch (getState()) {
            case RED -> config.mascara(Indicacion.VIA_OCUPADA);
            case GREEN, YELLOW -> {
                // Create pone amarillo en senales de cruce con solo algunas salidas libres: se anuncia parada
                boolean amarillo = getState() == SignalState.YELLOW;
                int anuncio = 0;
                for (int i = 0; i < config.luces.size(); i++) {
                    ConfigSemaforo.Luz l = config.luces.get(i);
                    if (l.indicacion() == Indicacion.ANUNCIO_PARADA && (amarillo || anunciadoEnRojo(l.enlace())))
                        anuncio |= 1 << i;
                }
                yield anuncio != 0 ? anuncio : config.mascara(Indicacion.VIA_LIBRE);
            }
            default -> 0;
        };
    }

    /** True si el semaforo anunciado (el enlazado, o el automatico si es null) esta en via ocupada. */
    private boolean anunciadoEnRojo(BlockPos enlace) {
        if (enlace != null) {
            RegistroSemaforos.Entrada otro = RegistroSemaforos.de(level.getServer()).get(level.dimension(), enlace);
            if (otro == null || otro.frontera() == null)
                return false;
            return LecturaVia.enRojo(LecturaVia.buscarGrafo(otro.frontera()), otro.frontera(), otro.lado());
        }
        actualizarAutomatico(false);
        return automatico != null && LecturaVia.enRojo(grafo, automatico.frontera(), automatico.lado());
    }

    /** Recalcula (cada {@link #PERIODO_SIGUIENTES} ticks, o ya si {@code ahora}) el semaforo siguiente mas cercano. */
    private void actualizarAutomatico(boolean ahora) {
        if (!ahora && grafo != null && siguientes != null && contador - edadSiguientes < PERIODO_SIGUIENTES)
            return;
        edadSiguientes = contador;
        grafo = null;
        siguientes = null;
        automatico = null;
        SignalBoundary frontera = getSignal();
        if (frontera == null)
            return;
        Boolean lado = LecturaVia.ladoDe(frontera, worldPosition);
        if (lado == null)
            return;
        grafo = LecturaVia.buscarGrafo(frontera.id);
        if (grafo == null)
            return;
        siguientes = LecturaVia.senalesSiguientes(grafo, frontera, lado);
        automatico = LecturaVia.masCercana(grafo, siguientes, worldPosition);
    }

    /** Semaforo que se anunciaria sin enlace (para mostrarlo en la ventana). Null si no hay ninguno. */
    public BlockPos objetivoAutomatico() {
        actualizarAutomatico(true);
        return automatico == null ? null : automatico.pos();
    }

    /** Lo que llega de la ventana (ya en el servidor). */
    public void aplicar(String nuevoNombre, CompoundTag nuevaConfig) {
        String limpio = nuevoNombre.strip();
        if (!limpio.isEmpty())
            nombre = limpio.length() > 32 ? limpio.substring(0, 32) : limpio;
        config.cargar(nuevaConfig);
        config.luces.replaceAll(l -> worldPosition.equals(l.enlace()) ? new ConfigSemaforo.Luz(l.color(), l.indicacion(), null) : l);
        encendidas = -1; // fuerza a recalcular y sincronizar en el siguiente ciclo
        contador = PERIODO - 1;
        ajustarEstadoLuces();
        notifyUpdate();
    }

    /** El modelo del bloque depende del numero de luces (propiedad LUCES del blockstate). */
    public void ajustarEstadoLuces() {
        if (level == null)
            return;
        BlockState estado = getBlockState();
        int n = config.luces.size();
        if (estado.hasProperty(SemaforoBlock.LUCES) && estado.getValue(SemaforoBlock.LUCES) != n)
            level.setBlock(worldPosition, estado.setValue(SemaforoBlock.LUCES, n), 3);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registros, boolean clientPacket) {
        super.write(tag, registros, clientPacket);
        tag.put("Config", config.guardar());
        tag.putString("Nombre", nombre);
        tag.putInt("Encendidas", Math.max(0, encendidas));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registros, boolean clientPacket) {
        super.read(tag, registros, clientPacket);
        config.cargar(tag.getCompound("Config"));
        if (tag.contains("Nombre"))
            nombre = tag.getString("Nombre");
        if (tag.contains("Encendidas"))
            encendidas = tag.getInt("Encendidas");
    }
}
