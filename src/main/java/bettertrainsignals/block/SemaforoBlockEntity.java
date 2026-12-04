package bettertrainsignals.block;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.createmod.catnip.data.Couple;
import net.minecraft.world.item.ItemStack;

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
 * La senal de Create (estado rojo/verde, frontera en la via) mas el nombre, las luces y los anuncios.
 * Que luces van encendidas se calcula en el servidor y se sincroniza al cliente, que es quien las pinta
 * (y quien las hace parpadear: el parpadeo no pasa por aqui).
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
    /** Ultimo tick (del contador) en que a cada luz le tocaba estar encendida, para el retardo de apagado. */
    private final int[] ultimaVez = new int[ConfigSemaforo.MAX_LUCES];
    /** La funcion que encendio cada luz la ultima vez (para saber si lo que se mantiene es restrictivo). */
    private final Indicacion[] ultimoMotivo = new Indicacion[ConfigSemaforo.MAX_LUCES];

    public SemaforoBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlocks.SEMAFORO_BE.get(), pos, state);
    }

    public SemaforoBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        if (state.getBlock() instanceof SemaforoBlock semaforo && semaforo.lucesFijas(0) > 0) {
            config.luces.clear();
            config.luces.addAll(semaforo.lucesPorDefecto(0));
        }
        java.util.Arrays.fill(ultimaVez, Integer.MIN_VALUE / 2);
    }

    /** True si ahora mismo tiene encendida alguna luz de anuncio de parada (para el anuncio de precaucion). */
    public boolean mostrandoAnuncioParada() {
        return anuncioParada;
    }

    /** Alguna luz va encendida ahora por su funcion de anuncio de parada (servidor). */
    private boolean anuncioParada;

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
            notifyUpdate();
        }
        // da luz alrededor solo si se ha activado en la ventana (por defecto no)
        SemaforoBlock.ponerEncendida(level, worldPosition, nuevas != 0 && config.daLuz);
    }

    /**
     * Lo que se ve en el mapa de senales: hacia donde mira, que tipo es, el estado de Create, que luces van
     * encendidas y, de cada luz, su color, su indicacion, si parpadea y a que semaforo anuncia (ya resuelto el
     * automatico).
     */
    public CompoundTag resumen() {
        CompoundTag t = new CompoundTag();
        BlockState estado = getBlockState();
        if (estado.hasProperty(SemaforoBlock.FACING))
            t.putString("Facing", estado.getValue(SemaforoBlock.FACING).getName());
        t.putBoolean("Diagonal", Diagonal.es(estado));
        t.putBoolean("Baja", estado.getBlock() instanceof SemaforoBajoBlock);
        t.putString("Estado", getState().name());
        t.putInt("Encendidas", Math.max(0, encendidas));
        t.putBoolean("Bloqueado", bloqueado);
        t.putBoolean("TieneRojo", config.tiene(Indicacion.VIA_OCUPADA));
        SignalBoundary frontera = level != null ? getSignal() : null;
        if (frontera != null) { // punto de via de su placa y la seccion que protege (para el mapa)
            t.putLong("Via", edgePoint.getGlobalPosition().asLong());
            // el punto exacto de la via: en una curva, el bloque de via enlazado es el del principio de la curva
            var grafo = LecturaVia.buscarGrafo(frontera.id);
            if (grafo != null && frontera.edgeLocation != null) {
                var n1 = grafo.locateNode(frontera.edgeLocation.getFirst());
                var n2 = grafo.locateNode(frontera.edgeLocation.getSecond());
                var arista = n1 == null || n2 == null ? null : grafo.getConnectionsFrom(n1).get(n2);
                if (arista != null && arista.getLength() > 0) {
                    var p = arista.getPosition(grafo, Math.max(0, Math.min(1, frontera.getLocationOn(arista) / arista.getLength())));
                    t.putDouble("VX", p.x);
                    t.putDouble("VZ", p.z);
                }
            }
            Boolean lado = LecturaVia.ladoDe(frontera, worldPosition);
            java.util.UUID grupo = lado == null ? null : frontera.groups.get(lado);
            if (grupo != null)
                t.putUUID("Grupo", grupo);
        }
        net.minecraft.nbt.ListTag luces = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < config.luces.size(); i++) {
            ConfigSemaforo.Luz l = config.luces.get(i);
            CompoundTag c = new CompoundTag();
            c.putInt("Color", l.color());
            c.putString("Ind", l.indicacion().name());
            if (l.parpadea())
                c.putBoolean("Parp", true);
            if (l.retardo() > 0)
                c.putInt("Ret", l.retardo());
            net.minecraft.nbt.ListTag funciones = new net.minecraft.nbt.ListTag();
            for (int k = 0; k < l.funciones().size(); k++) {
                ConfigSemaforo.Funcion f = l.funciones().get(k);
                CompoundTag ft = new CompoundTag();
                ft.putString("Ind", f.indicacion().name());
                if (f.indicacion().usaEnlace()) {
                    BlockPos objetivo = f.enlace();
                    if (objetivo == null) {
                        objetivo = autoDe(i, k);
                        ft.putBoolean("Auto", true);
                    }
                    if (objetivo != null)
                        ft.putLong("Obj", objetivo.asLong());
                }
                funciones.add(ft);
            }
            c.put("Funcs", funciones);
            luces.add(c);
        }
        t.put("Luces", luces);
        return t;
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
        if (contador % 20 == 0)
            registro.ponerResumen(level.dimension(), worldPosition, resumen());
    }

    /**
     * Luces que tocan, mas las que se mantienen por su retardo. En cada luz manda la primera de sus funciones (por
     * orden de prioridad) que tiene algo que decir: las de la via cuando la via esta en ese estado, las de redstone
     * cuando les llega senal y "siempre apagada" siempre. Si la que manda apaga, la luz queda apagada.
     */
    private int calcularEncendidas() {
        if (bloqueado) { // bloqueo de emergencia: rojo de Create y solo las luces de via ocupada
            SemaforoBlock.revisarRedstone(level, worldPosition);
            anuncioParada = false;
            return config.mascara(Indicacion.VIA_OCUPADA);
        }
        boolean[][] cumple = segunEstado();
        if (config.tiene(Indicacion.REDSTONE)) {
            actualizarReceptores();
            SemaforoBlock.revisarRedstone(level, worldPosition); // rojo de Create si alguna fuerza via ocupada
            // la redstone se enciende encima de lo que haya (con "fuerza via libre", aunque este en rojo: como el
            // rebase autorizado, la luz blanca dice que se le deja pasar)
            boolean cable = recibeRedstone();
            for (int i = 0; i < config.luces.size(); i++) {
                List<ConfigSemaforo.Funcion> fs = config.luces.get(i).funciones();
                for (int k = 0; k < fs.size(); k++)
                    if (fs.get(k).indicacion() == Indicacion.REDSTONE)
                        cumple[i][k] = fs.get(k).frecuencia() ? frecuenciaActiva(fs.get(k)) : cable;
            }
        } else {
            quitarReceptores();
        }

        int toca = 0, apagadas = 0;
        Indicacion[] motivo = new Indicacion[config.luces.size()];
        for (int i = 0; i < config.luces.size(); i++) {
            ConfigSemaforo.Luz l = config.luces.get(i);
            for (int k = 0; k < l.funciones().size(); k++)
                if (l.funciones().get(k).indicacion() == Indicacion.SIEMPRE_APAGADA)
                    cumple[i][k] = true;
            int manda = l.decide(cumple[i]);
            if (manda < 0)
                continue;
            if (l.funciones().get(manda).apaga()) {
                apagadas |= 1 << i;
            } else {
                toca |= 1 << i;
                motivo[i] = l.funciones().get(manda).indicacion();
            }
        }

        // retardo: la luz sigue encendida unos segundos despues de que deje de tocarle (si no la apaga una funcion)
        int mantenidas = 0, libre = 0, libreMantenida = 0;
        boolean restrictivaMantenida = false, hayRestrictiva = false;
        for (int i = 0; i < config.luces.size(); i++) {
            ConfigSemaforo.Luz l = config.luces.get(i);
            if ((toca >> i & 1) != 0) {
                ultimaVez[i] = contador;
                ultimoMotivo[i] = motivo[i];
                if (motivo[i] == Indicacion.VIA_LIBRE)
                    libre |= 1 << i;
                hayRestrictiva |= motivo[i].restrictiva();
            } else if ((apagadas >> i & 1) == 0 && l.retardo() > 0 && contador - ultimaVez[i] < l.retardo() * 20) {
                mantenidas |= 1 << i;
                Indicacion antes = ultimoMotivo[i];
                restrictivaMantenida |= antes != null && antes.restrictiva();
                if (antes == Indicacion.VIA_LIBRE)
                    libreMantenida |= 1 << i;
            }
        }
        // lo restrictivo manda: una via libre mantenida no se pinta junto a una luz restrictiva, y una restrictiva
        // mantenida apaga la via libre (solo se ve: los trenes siguen haciendo caso a la senal de Create)
        if (hayRestrictiva)
            mantenidas &= ~libreMantenida;
        int resultado = toca | mantenidas;
        if (restrictivaMantenida)
            resultado &= ~libre;
        anuncioParada = false;
        for (int i = 0; i < config.luces.size(); i++)
            anuncioParada |= (resultado >> i & 1) != 0
                    && ((toca >> i & 1) != 0 ? motivo[i] : ultimoMotivo[i]) == Indicacion.ANUNCIO_PARADA;
        return resultado;
    }

    /** Por cada luz y funcion, si la via esta en el estado de esa funcion (las demas, false). */
    private boolean[][] segunEstado() {
        boolean[][] c = new boolean[config.luces.size()][];
        for (int i = 0; i < c.length; i++)
            c[i] = new boolean[config.luces.get(i).funciones().size()];
        switch (getState()) {
            case RED -> {
                // la seccion esta ocupada, pero quiza solo por una rama de un desvio que hay dentro de ella
                marcar(c, config.tiene(Indicacion.OCUPADA_DESVIO_LIBRE) && desvioPorRamas()
                        ? Indicacion.OCUPADA_DESVIO_LIBRE : Indicacion.VIA_OCUPADA);
            }
            case YELLOW -> {
                // amarillo de Create (senal de cruce con unas salidas ocupadas y otras libres); sin esa funcion,
                // como antes: se anuncia parada (o via libre si tampoco hay anuncio)
                marcar(c, config.tiene(Indicacion.OCUPADA_DESVIO_LIBRE) ? Indicacion.OCUPADA_DESVIO_LIBRE
                        : config.tiene(Indicacion.ANUNCIO_PARADA) ? Indicacion.ANUNCIO_PARADA : Indicacion.VIA_LIBRE);
            }
            case GREEN -> {
                if (config.tiene(Indicacion.OCUPADA_DESVIO_LIBRE) && desvioLibre()) {
                    marcar(c, Indicacion.OCUPADA_DESVIO_LIBRE);
                    break;
                }
                // anuncios: cada funcion mira a su semaforo; la parada pesa mas que la precaucion
                boolean alguna = false;
                for (Indicacion tipo : new Indicacion[] {Indicacion.ANUNCIO_PARADA, Indicacion.ANUNCIO_PRECAUCION}) {
                    for (int i = 0; i < c.length; i++) {
                        List<ConfigSemaforo.Funcion> fs = config.luces.get(i).funciones();
                        for (int k = 0; k < fs.size(); k++) {
                            ConfigSemaforo.Funcion f = fs.get(k);
                            if (f.indicacion() != tipo)
                                continue;
                            BlockPos objetivo = f.enlace() != null ? f.enlace() : autoDe(i, k);
                            if (tipo == Indicacion.ANUNCIO_PARADA ? anunciadoEnRojo(objetivo) : anunciadoEnAnuncio(objetivo)) {
                                c[i][k] = true;
                                alguna = true;
                            }
                        }
                    }
                    if (alguna)
                        break;
                }
                if (!alguna)
                    marcar(c, Indicacion.VIA_LIBRE);
            }
            default -> {
            }
        }
        return c;
    }

    private void marcar(boolean[][] c, Indicacion ind) {
        for (int i = 0; i < c.length; i++) {
            List<ConfigSemaforo.Funcion> fs = config.luces.get(i).funciones();
            for (int k = 0; k < fs.size(); k++)
                if (fs.get(k).indicacion() == ind)
                    c[i][k] = true;
        }
    }

    // ------------------------------------------------------------------ frecuencias de Redstone Link (Create)

    /**
     * Un oyente de la red de Redstone Link de Create por cada frecuencia que usan las funciones. Se escucha la
     * pareja en los dos ordenes (A-B y B-A) para que no importe en que hueco del enlace se puso cada objeto.
     */
    private final Map<Couple<Frequency>, Receptor> receptores = new HashMap<>();

    private final class Receptor implements IRedstoneLinkable {
        final Couple<Frequency> clave;
        int fuerza;
        boolean vivo = true;

        Receptor(Couple<Frequency> clave) {
            this.clave = clave;
        }

        @Override
        public int getTransmittedStrength() {
            return 0;
        }

        @Override
        public void setReceivedStrength(int f) {
            fuerza = f;
        }

        @Override
        public boolean isListening() {
            return true;
        }

        @Override
        public boolean isAlive() {
            return vivo && !isRemoved();
        }

        @Override
        public Couple<Frequency> getNetworkKey() {
            return clave;
        }

        @Override
        public BlockPos getLocation() {
            return worldPosition;
        }
    }

    private static Frequency frecuencia(net.minecraft.resources.ResourceLocation item) {
        return item == null ? Frequency.EMPTY
                : Frequency.of(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(item)));
    }

    private static List<Couple<Frequency>> claves(ConfigSemaforo.Funcion f) {
        Frequency a = frecuencia(f.frec1()), b = frecuencia(f.frec2());
        return a.equals(b) ? List.of(Couple.create(a, b)) : List.of(Couple.create(a, b), Couple.create(b, a));
    }

    /** Apunta en la red de Create las frecuencias que se usan ahora y quita las que ya no. */
    private void actualizarReceptores() {
        java.util.Set<Couple<Frequency>> usadas = new java.util.HashSet<>();
        for (ConfigSemaforo.Luz l : config.luces)
            for (ConfigSemaforo.Funcion f : l.funciones())
                if (f.indicacion() == Indicacion.REDSTONE && f.frecuencia())
                    usadas.addAll(claves(f));
        var red = com.simibubi.create.Create.REDSTONE_LINK_NETWORK_HANDLER;
        receptores.entrySet().removeIf(e -> {
            if (usadas.contains(e.getKey()))
                return false;
            e.getValue().vivo = false;
            red.removeFromNetwork(level, e.getValue());
            return true;
        });
        for (Couple<Frequency> c : usadas)
            if (!receptores.containsKey(c)) {
                Receptor r = new Receptor(c);
                receptores.put(c, r);
                red.addToNetwork(level, r); // al entrar, Create le pasa ya la fuerza actual
            }
    }

    private void quitarReceptores() {
        if (receptores.isEmpty() || level == null)
            return;
        for (Receptor r : receptores.values()) {
            r.vivo = false;
            com.simibubi.create.Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, r);
        }
        receptores.clear();
    }

    /** Llega senal por la frecuencia de esa funcion (en cualquiera de los dos ordenes). */
    private boolean frecuenciaActiva(ConfigSemaforo.Funcion f) {
        for (Couple<Frequency> c : claves(f)) {
            Receptor r = receptores.get(c);
            if (r != null && r.fuerza > 0)
                return true;
        }
        return false;
    }

    /** Alguna funcion de redstone con ese efecto recibe senal (de cable o por su frecuencia). */
    public boolean redstoneActiva(int efecto) {
        boolean cable = false, cableMirado = false;
        for (ConfigSemaforo.Luz l : config.luces)
            for (ConfigSemaforo.Funcion f : l.funciones()) {
                if (f.indicacion() != Indicacion.REDSTONE || f.efecto() != efecto)
                    continue;
                if (f.frecuencia()) {
                    if (frecuenciaActiva(f))
                        return true;
                } else {
                    if (!cableMirado) {
                        cable = recibeRedstone();
                        cableMirado = true;
                    }
                    if (cable)
                        return true;
                }
            }
        return false;
    }

    /** Al quitar el bloque o descargarse el chunk: fuera de la red de Redstone Link. */
    @Override
    public void invalidate() {
        quitarReceptores();
        super.invalidate();
    }

    /** Le llega redstone al semaforo o a su poste. */
    public boolean recibeRedstone() {
        return level != null && (level.hasNeighborSignal(worldPosition) || posteConRedstone());
    }

    /**
     * Ocupada con desvio libre: delante hay varias senales (un desvio) y unas estan en rojo y otras no. Es lo que
     * Create pone en amarillo en las senales de cruce; asi funciona tambien en las de entrada.
     */
    private boolean desvioLibre() {
        actualizarAutomatico(false);
        if (grafo == null || siguientes == null || siguientes.size() < 2)
            return false;
        boolean rojo = false, libre = false;
        for (Map.Entry<UUID, Boolean> e : siguientes.entrySet()) {
            if (LecturaVia.enRojo(grafo, e.getKey(), e.getValue()))
                rojo = true;
            else
                libre = true;
        }
        return rojo && libre;
    }

    /**
     * Ocupada con desvio libre dentro de la propia seccion: desde la senal se sigue la via hacia delante (hacia
     * donde van los trenes que ve) hasta el primer desvio, sin pasar ninguna senal; de cada rama se cogen sus vias
     * hasta la siguiente senal. True si un tren ocupa alguna rama y otra esta libre.
     */
    private boolean desvioPorRamas() {
        SignalBoundary frontera = getSignal();
        TrackGraph g = frontera == null ? null : LecturaVia.buscarGrafo(frontera.id);
        if (g == null || frontera.edgeLocation == null)
            return false;
        com.simibubi.create.content.trains.graph.TrackNode a = g.locateNode(frontera.edgeLocation.getFirst());
        com.simibubi.create.content.trains.graph.TrackNode b = g.locateNode(frontera.edgeLocation.getSecond());
        if (a == null || b == null || !getBlockState().hasProperty(SemaforoBlock.FACING))
            return false;
        double yaw = Math.toRadians(Diagonal.yaw(getBlockState(), SemaforoBlock.FACING));
        net.minecraft.world.phys.Vec3 aqui = net.minecraft.world.phys.Vec3.atCenterOf(worldPosition);
        // hacia donde mira el semaforo es (-sin yaw, cos yaw); "delante" (por donde se va el tren) es lo contrario
        net.minecraft.world.phys.Vec3 delante = new net.minecraft.world.phys.Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
        boolean aDelante = a.getLocation().getLocation().subtract(aqui).dot(delante)
                >= b.getLocation().getLocation().subtract(aqui).dot(delante);
        var anterior = aDelante ? b : a;
        var actual = aDelante ? a : b;
        for (int paso = 0; paso < 64; paso++) {
            java.util.List<java.util.Map.Entry<com.simibubi.create.content.trains.graph.TrackNode, com.simibubi.create.content.trains.graph.TrackEdge>> salidas = new java.util.ArrayList<>();
            for (var e : g.getConnectionsFrom(actual).entrySet())
                if (e.getKey() != anterior)
                    salidas.add(e);
            if (salidas.size() >= 2) { // desvio: mirar que ramas tienen tren
                int ocupadas = 0, libres = 0;
                for (var salida : salidas)
                    if (ramaOcupada(g, actual, salida.getKey(), salida.getValue()))
                        ocupadas++;
                    else
                        libres++;
                return ocupadas > 0 && libres > 0;
            }
            if (salidas.isEmpty() || salidas.get(0).getValue().getEdgeData().hasSignalBoundaries())
                return false; // fin de via o otra senal antes de ningun desvio
            anterior = actual;
            actual = salidas.get(0).getKey();
        }
        return false;
    }

    /** Si algun vagon de algun tren esta en las vias de esa rama (hasta la siguiente senal, como mucho 48 tramos). */
    private static boolean ramaOcupada(TrackGraph g, com.simibubi.create.content.trains.graph.TrackNode desde,
                                       com.simibubi.create.content.trains.graph.TrackNode hacia,
                                       com.simibubi.create.content.trains.graph.TrackEdge primera) {
        java.util.Set<com.simibubi.create.content.trains.graph.TrackEdge> vias = new java.util.HashSet<>();
        java.util.ArrayDeque<Object[]> cola = new java.util.ArrayDeque<>();
        cola.add(new Object[] {desde, hacia, primera});
        while (!cola.isEmpty() && vias.size() < 48) {
            Object[] t = cola.poll();
            var de = (com.simibubi.create.content.trains.graph.TrackNode) t[0];
            var a = (com.simibubi.create.content.trains.graph.TrackNode) t[1];
            var arista = (com.simibubi.create.content.trains.graph.TrackEdge) t[2];
            if (!vias.add(arista))
                continue;
            var vuelta = g.getConnection(net.createmod.catnip.data.Couple.create(a, de));
            if (vuelta != null)
                vias.add(vuelta);
            if (arista.getEdgeData().hasSignalBoundaries())
                continue; // la rama acaba en su siguiente senal
            for (var e : g.getConnectionsFrom(a).entrySet())
                if (e.getKey() != de)
                    cola.add(new Object[] {a, e.getKey(), e.getValue()});
        }
        for (var tren : com.simibubi.create.Create.RAILWAYS.trains.values()) {
            if (tren.graph != g)
                continue;
            for (var vagon : tren.carriages)
                if (vias.contains(vagon.getLeadingPoint().edge) || vias.contains(vagon.getTrailingPoint().edge))
                    return true;
        }
        return false;
    }

    /** Redstone en el poste: se mira toda la columna de postes de debajo. */
    private boolean posteConRedstone() {
        BlockPos p = worldPosition.below();
        for (int i = 0; i < 64 && level.getBlockState(p).getBlock() instanceof PosteBlock; i++, p = p.below())
            if (level.hasNeighborSignal(p))
                return true;
        return false;
    }

    /** True si el semaforo anunciado esta en anuncio de parada. */
    private boolean anunciadoEnAnuncio(BlockPos objetivo) {
        return objetivo != null && level.isLoaded(objetivo)
                && level.getBlockEntity(objetivo) instanceof SemaforoBlockEntity otro && otro.mostrandoAnuncioParada();
    }

    /** True si la senal anunciada (semaforo o senal de Create) esta en via ocupada. */
    private boolean anunciadoEnRojo(BlockPos objetivo) {
        LecturaVia.Objetivo o = fronteraDe(objetivo);
        return o != null && LecturaVia.enRojo(LecturaVia.buscarGrafo(o.frontera()), o.frontera(), o.lado());
    }

    /** Fronteras de Create de las senales que ya se han visto (por si luego estan descargadas). */
    private final Map<BlockPos, LecturaVia.Objetivo> conocidas = new HashMap<>();

    /** Frontera y lado de la senal (de este mod o de Create) que tiene la cabeza en esa posicion, o null. */
    private LecturaVia.Objetivo fronteraDe(BlockPos p) {
        if (p == null)
            return null;
        if (level.isLoaded(p) && level.getBlockEntity(p) instanceof com.simibubi.create.content.trains.signal.SignalBlockEntity sbe) {
            SignalBoundary fr = sbe.getSignal();
            Boolean lado = fr == null ? null : LecturaVia.ladoDe(fr, p);
            if (lado != null) {
                LecturaVia.Objetivo o = new LecturaVia.Objetivo(fr.id, lado, p);
                conocidas.put(p, o);
                return o;
            }
        }
        RegistroSemaforos.Entrada e = RegistroSemaforos.de(level.getServer()).get(level.dimension(), p);
        if (e != null && e.frontera() != null)
            return new LecturaVia.Objetivo(e.frontera(), e.lado(), p);
        return conocidas.get(p);
    }

    /**
     * Senal anunciada por la funcion k de la luz i en automatico. Se busca la mas cercana solo la primera vez
     * (al escoger "Auto"); despues se queda fija aunque aparezca otra mas cerca (una senal nueva en la recta no
     * cambia nada), hasta que esa senal se rompe: entonces se busca otra vez.
     */
    private BlockPos autoDe(int i, int k) {
        ConfigSemaforo.Funcion f = config.luces.get(i).funciones().get(k);
        BlockPos fijo = f.autoFijo();
        if (fijo != null && sigueAhi(fijo))
            return fijo;
        actualizarAutomatico(fijo != null); // si se ha roto, se busca ya (sin esperar al siguiente recalculo)
        BlockPos nuevo = automatico == null ? null : automatico.pos();
        if (automatico != null)
            conocidas.put(nuevo, automatico);
        // se apunta; si no hay ninguna, se olvida la rota (si no, se forzaria la busqueda en cada tick) y se sigue
        // buscando cada PERIODO_SIGUIENTES ticks
        if (nuevo != null || fijo != null) {
            List<ConfigSemaforo.Funcion> fs = new java.util.ArrayList<>(config.luces.get(i).funciones());
            fs.set(k, f.conAutoFijo(nuevo));
            ConfigSemaforo.Luz l = config.luces.get(i);
            config.luces.set(i, new ConfigSemaforo.Luz(l.color(), fs, l.parpadea(), l.retardo()));
            setChanged();
        }
        return nuevo;
    }

    /** La senal sigue en esa posicion (si esta descargada, se da por buena). */
    private boolean sigueAhi(BlockPos p) {
        return !level.isLoaded(p) || level.getBlockEntity(p) instanceof com.simibubi.create.content.trains.signal.SignalBlockEntity;
    }

    /** Fija ya el automatico de todas las funciones de anuncio (antes de abrir la ventana, para que lo muestre). */
    public void resolverAutos() {
        if (!(level instanceof ServerLevel))
            return;
        for (int i = 0; i < config.luces.size(); i++)
            for (int k = 0; k < config.luces.get(i).funciones().size(); k++) {
                ConfigSemaforo.Funcion f = config.luces.get(i).funciones().get(k);
                if (f.indicacion().usaEnlace() && f.enlace() == null)
                    autoDe(i, k);
            }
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
        config.luces.replaceAll(l -> l.quitarEnlaceA(worldPosition));
        if (getBlockState().getBlock() instanceof SemaforoBlock semaforo && semaforo.lucesFijas(config.estilo) > 0)
            config.ajustarNumero(semaforo.lucesFijas(config.estilo));
        if (level != null)
            SemaforoBlock.revisarRedstone(level, worldPosition);
        encendidas = -1; // fuerza a recalcular y sincronizar en el siguiente ciclo
        contador = PERIODO - 1;
        ajustarEstadoLuces();
        notifyUpdate();
    }

    /** El modelo del bloque depende del numero de luces y del estilo (propiedades LUCES y ESTILO). */
    public void ajustarEstadoLuces() {
        if (level == null)
            return;
        BlockState estado = getBlockState();
        BlockState nuevo = estado;
        if (estado.hasProperty(SemaforoBlock.LUCES) && estado.getBlock() instanceof SemaforoBlock semaforo
                && semaforo.lucesFijas(config.estilo) == 0)
            nuevo = nuevo.setValue(SemaforoBlock.LUCES, semaforo.cuartaAparte(config) ? 3 : config.luces.size());
        if (estado.hasProperty(SemaforoBlock.ESTILO))
            nuevo = nuevo.setValue(SemaforoBlock.ESTILO, config.estilo);
        if (estado.hasProperty(SemaforoBlock.VISERA))
            nuevo = nuevo.setValue(SemaforoBlock.VISERA, config.visera);
        if (nuevo != estado)
            level.setBlock(worldPosition, nuevo, 3);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registros, boolean clientPacket) {
        super.write(tag, registros, clientPacket);
        tag.put("Config", config.guardar());
        if (materialPoste != null)
            tag.put("MaterialPoste", net.minecraft.nbt.NbtUtils.writeBlockState(materialPoste));
        tag.putString("Nombre", nombre);
        tag.putInt("Encendidas", Math.max(0, encendidas));
        tag.putBoolean("Bloqueado", bloqueado);
    }

    /** Bloqueo de emergencia (desde el centro de control): en rojo pase lo que pase. */
    private boolean bloqueado;

    public boolean isBloqueado() {
        return bloqueado;
    }

    /** Solo se puede bloquear si tiene alguna luz en via ocupada (si no, no se veria el rojo). */
    public void setBloqueado(boolean b) {
        if (b && !config.tiene(Indicacion.VIA_OCUPADA))
            return;
        bloqueado = b;
        if (level != null)
            SemaforoBlock.revisarRedstone(level, worldPosition);
        encendidas = -1; // recalcular ya
        contador = PERIODO - 1;
        notifyUpdate();
    }

    /** Semaforo copycat: bloque cuya textura lleva el mastil (null = textura de copycat de Create). */
    private BlockState materialPoste;

    public BlockState getMaterialPoste() {
        return materialPoste;
    }

    public void setMaterialPoste(BlockState nuevo) {
        materialPoste = nuevo;
        notifyUpdate();
    }

    /** Material del mastil (solo cuenta en el semaforo copycat) para el modelo del bloque. */
    @Override
    public net.neoforged.neoforge.client.model.data.ModelData getModelData() {
        return net.neoforged.neoforge.client.model.data.ModelData.builder()
                .with(Materiales.PROPIEDAD, new Materiales(materialPoste, null)).build();
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registros, boolean clientPacket) {
        super.read(tag, registros, clientPacket);
        int colorAntes = config.colorCuerpo, bordeAntes = config.colorBorde;
        BlockState materialAntes = materialPoste;
        config.cargar(tag.getCompound("Config"));
        materialPoste = tag.contains("MaterialPoste")
                ? net.minecraft.nbt.NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(),
                tag.getCompound("MaterialPoste")) : null;
        if (materialPoste != null && materialPoste.isAir())
            materialPoste = null;
        // el color y el material van en el modelo del bloque: si cambian, hay que volver a pintar el chunk
        if (clientPacket && level != null && level.isClientSide
                && (colorAntes != config.colorCuerpo || bordeAntes != config.colorBorde || materialAntes != materialPoste)) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        }
        if (tag.contains("Nombre"))
            nombre = tag.getString("Nombre");
        if (tag.contains("Encendidas"))
            encendidas = tag.getInt("Encendidas");
        bloqueado = tag.getBoolean("Bloqueado");
    }
}
