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
        return (encendidas & config.mascara(Indicacion.ANUNCIO_PARADA)) != 0;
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
        for (ConfigSemaforo.Luz l : config.luces) {
            CompoundTag c = new CompoundTag();
            c.putInt("Color", l.color());
            c.putString("Ind", l.indicacion().name());
            if (l.parpadea())
                c.putBoolean("Parp", true);
            if (l.retardo() > 0)
                c.putInt("Ret", l.retardo());
            if (l.indicacion().usaEnlace()) {
                BlockPos objetivo = l.enlace();
                if (objetivo == null) {
                    actualizarAutomatico(false);
                    objetivo = automatico == null ? null : automatico.pos();
                    c.putBoolean("Auto", true);
                }
                if (objetivo != null)
                    c.putLong("Obj", objetivo.asLong());
            }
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

    /** Luces que tocan segun el estado de la senal, mas las que se mantienen por su retardo. */
    private int calcularEncendidas() {
        if (bloqueado) { // bloqueo de emergencia: rojo de Create y solo las luces de via ocupada
            SemaforoBlock.revisarRedstone(level, worldPosition);
            return config.mascara(Indicacion.VIA_OCUPADA);
        }
        int toca = segunEstado();
        if (config.tiene(Indicacion.REDSTONE)) {
            SemaforoBlock.revisarRedstone(level, worldPosition); // rojo de Create si una luz fuerza via ocupada
            // la luz de redstone se enciende encima de lo que haya (con "fuerza via libre", aunque este en rojo:
            // como el rebase autorizado, la luz blanca dice que se le deja pasar)
            if (recibeRedstone())
                toca |= config.mascara(Indicacion.REDSTONE);
        }

        // retardo: la luz sigue encendida unos segundos despues de que deje de tocarle
        int mantenidas = 0;
        boolean restrictivaMantenida = false;
        for (int i = 0; i < config.luces.size(); i++) {
            ConfigSemaforo.Luz l = config.luces.get(i);
            if ((toca >> i & 1) != 0) {
                ultimaVez[i] = contador;
            } else if (l.retardo() > 0 && contador - ultimaVez[i] < l.retardo() * 20) {
                mantenidas |= 1 << i;
                restrictivaMantenida |= l.indicacion().restrictiva();
            }
        }
        int libre = config.mascara(Indicacion.VIA_LIBRE);
        // lo restrictivo manda: una via libre mantenida no se pinta junto a una luz restrictiva, y una restrictiva
        // mantenida apaga la via libre (solo se ve: los trenes siguen haciendo caso a la senal de Create)
        boolean hayRestrictiva = false;
        for (int i = 0; i < config.luces.size(); i++)
            hayRestrictiva |= (toca >> i & 1) != 0 && config.luces.get(i).indicacion().restrictiva();
        if (hayRestrictiva)
            mantenidas &= ~libre;
        int resultado = toca | mantenidas;
        if (restrictivaMantenida)
            resultado &= ~libre;
        return resultado;
    }

    /** Luces segun el estado de la senal de Create y de los semaforos enlazados. */
    private int segunEstado() {
        return switch (getState()) {
            case RED -> {
                // la seccion esta ocupada, pero quiza solo por una rama de un desvio que hay dentro de ella
                int desvio = config.mascara(Indicacion.OCUPADA_DESVIO_LIBRE);
                yield desvio != 0 && desvioPorRamas() ? desvio : config.mascara(Indicacion.VIA_OCUPADA);
            }
            case YELLOW -> {
                // amarillo de Create (senal de cruce con unas salidas ocupadas y otras libres)
                int desvio = config.mascara(Indicacion.OCUPADA_DESVIO_LIBRE);
                if (desvio != 0)
                    yield desvio;
                // sin esa luz, como antes: se anuncia parada (o via libre si tampoco hay anuncio)
                int anuncio = config.mascara(Indicacion.ANUNCIO_PARADA);
                yield anuncio != 0 ? anuncio : config.mascara(Indicacion.VIA_LIBRE);
            }
            case GREEN -> {
                int desvio = config.mascara(Indicacion.OCUPADA_DESVIO_LIBRE);
                if (desvio != 0 && desvioLibre())
                    yield desvio;
                int parada = 0, precaucion = 0;
                for (int i = 0; i < config.luces.size(); i++) {
                    ConfigSemaforo.Luz l = config.luces.get(i);
                    if (l.indicacion() == Indicacion.ANUNCIO_PARADA && anunciadoEnRojo(l.enlace()))
                        parada |= 1 << i;
                    else if (l.indicacion() == Indicacion.ANUNCIO_PRECAUCION && anunciadoEnAnuncio(l.enlace()))
                        precaucion |= 1 << i;
                }
                yield parada != 0 ? parada : precaucion != 0 ? precaucion : config.mascara(Indicacion.VIA_LIBRE);
            }
            default -> 0;
        };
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

    /** True si el semaforo anunciado (el enlazado, o el automatico si es null) esta en anuncio de parada. */
    private boolean anunciadoEnAnuncio(BlockPos enlace) {
        BlockPos objetivo = enlace;
        if (objetivo == null) {
            actualizarAutomatico(false);
            objetivo = automatico == null ? null : automatico.pos();
        }
        return objetivo != null && level.isLoaded(objetivo)
                && level.getBlockEntity(objetivo) instanceof SemaforoBlockEntity otro && otro.mostrandoAnuncioParada();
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
        config.luces.replaceAll(l -> worldPosition.equals(l.enlace()) ? l.conEnlace(null) : l);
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
            nuevo = nuevo.setValue(SemaforoBlock.LUCES, config.luces.size());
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
