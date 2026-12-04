package bettertrainsignals.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.red.DatosMapa;
import bettertrainsignals.red.ModRed;
import bettertrainsignals.red.PedirMapa;
import bettertrainsignals.senal.Indicacion;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Tableta del centro de control: como el panel de un CTC (Sants, Clot), sin fondo: las vias de Create a escala en
 * finas y de color por tramo (las secciones entre senales, como al llevar una senal en la mano), las estaciones,
 * los trenes, los semaforos y el jugador (la cara de su skin). Los nombres de trenes y estaciones, al pasar el raton. Cada semaforo es un punto del
 * color de su luz encendida y tiene su flecha sobre la via, hacia donde van los trenes que ve. Al pulsarlo se ve a
 * la derecha que hace cada luz y con quien esta enlazado (lineas con flechitas que avanzan, explicadas en la
 * leyenda), y en creativo con permisos un boton deja en el chat el /tp para ponerse delante de sus luces.
 * Solo sirve para mirar: no cambia nada.
 */
public class PantallaMapa extends Screen {
    /** Si la skin del jugador aun no esta, la cara de Steve (con la capa del sombrero). */
    private static final ResourceLocation STEVE = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");
    private static final int PANEL = 150, MARGEN = 6, CABECERA = 18;
    /** Aviso en rojo al pulsar el teletransporte sin poder usarlo (y hasta cuando se ve). */
    private Component avisoTp;
    private long avisoTpHasta;
    private static final int RADIO = 3, DETECCION = 7;
    /** Con menos zoom que esto (mapa muy alejado) las bolas de los semaforos no se pintan: solo sus flechas. */
    private static final float ZOOM_BOLAS = 3;
    /** Leyenda plegada (solo queda una pestanita con una flecha para abrirla) y donde esta su boton. */
    private boolean leyendaOculta;
    private int[] botonLeyenda = new int[4];
    private static final int FONDO = 0xFF0E1116, MARCO = 0xFFE4B763, VIA = 0xFFD8DCE2, VIA_SOMBRA = 0xFF3A4048;
    private static final int TREN = 0xFFFF4040, ESTACION = 0xFF2E6FD8, ENTRANTE = 0xFF8FA3B8, PUNTO_VIA = 0xFFFFFFFF;

    /** Una funcion de una luz: que es y, si es de anuncio, a quien anuncia (ya resuelto el automatico). */
    record FuncMapa(Indicacion indicacion, BlockPos objetivo, boolean auto) {}

    record LuzMapa(int color, List<FuncMapa> funciones, boolean parpadea, int retardo) {
        LuzMapa(int color, Indicacion indicacion) {
            this(color, List.of(new FuncMapa(indicacion, null, false)), false, 0);
        }

        boolean anuncia(BlockPos pos) {
            for (FuncMapa f : funciones)
                if (pos.equals(f.objetivo()))
                    return true;
            return false;
        }
    }

    record Senal(BlockPos pos, String nombre, Direction facing, boolean baja, String estado, int encendidas,
                 List<LuzMapa> luces, BlockPos via, double vx, double vz, java.util.UUID grupo, boolean bloqueado, boolean tieneRojo,
                 boolean diagonal, boolean create, int dirX, int dirZ) {
        /** Una senal normal de Create: solo verde / rojo (y el amarillo de las de cruce), sin bloqueo. */
        int colorActual() {
            if (create && "YELLOW".equals(estado))
                return 0xFFFFC400;
            for (int i = 0; i < luces.size(); i++)
                if ((encendidas >> i & 1) != 0)
                    return 0xFF000000 | luces.get(i).color();
            return 0xFF505050;
        }
    }

    /** Estacion: nombre y donde dibujarla (su punto de via si se sabe; si no, su bloque). */
    record Estacion(String nombre, double x, double z, double dx, double dz) {}

    /** Secciones (grupos de Create) con tren o reservadas: su via sale en rojo. */
    private final java.util.Set<java.util.UUID> ocupados = new java.util.HashSet<>();

    record Tren(String nombre, List<double[]> vagones) {}

    /** Zona del panel que se puede pulsar: salta a otro semaforo o teletransporta. */
    private record Boton(int x, int y, int w, int h, BlockPos destino, boolean tp, boolean bloqueo, boolean cerrar) {
        Boton(int x, int y, int w, int h, BlockPos destino, boolean tp) {
            this(x, y, w, h, destino, tp, false, false);
        }

        Boton(int x, int y, int w, int h, BlockPos destino, boolean tp, boolean bloqueo) {
            this(x, y, w, h, destino, tp, bloqueo, false);
        }
    }

    private final Map<BlockPos, Senal> senales = new HashMap<>();
    private final List<Estacion> estaciones = new ArrayList<>();
    private final List<Tren> trenes = new ArrayList<>();
    private Senal elegida;
    private double cx, cz;
    private float zoom = 2;
    private int refresco;
    private boolean arrastrado;
    private final List<Boton> botones = new ArrayList<>();

    public static void recibir(DatosMapa m) {
        Minecraft mc = Minecraft.getInstance();
        if (m.abrir())
            mc.setScreen(new PantallaMapa(m));
        else if (mc.screen instanceof PantallaMapa p)
            p.cargar(m);
    }

    private PantallaMapa(DatosMapa m) {
        super(Component.translatable("bettertrainsignals.mapa.titulo"));
        cargar(m);
        var jugador = Minecraft.getInstance().player;
        if (jugador != null) {
            cx = jugador.getX();
            cz = jugador.getZ();
        }
    }

    private void cargar(DatosMapa m) {
        BlockPos elegidaPos = elegida == null ? null : elegida.pos();
        senales.clear();
        for (CompoundTag t : m.semaforos()) {
            BlockPos pos = BlockPos.of(t.getLong("Pos"));
            List<LuzMapa> luces = new ArrayList<>();
            for (Tag x : t.getList("Luces", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) x;
                List<FuncMapa> funciones = new ArrayList<>();
                // "Funcs": una por funcion; los resumenes de antes llevan una sola suelta en la luz
                List<CompoundTag> fuentes = new ArrayList<>();
                if (c.contains("Funcs", Tag.TAG_LIST))
                    for (Tag f : c.getList("Funcs", Tag.TAG_COMPOUND))
                        fuentes.add((CompoundTag) f);
                else
                    fuentes.add(c);
                for (CompoundTag f : fuentes)
                    funciones.add(new FuncMapa(Indicacion.porNombre(f.getString("Ind"), Indicacion.SIEMPRE_APAGADA),
                            f.contains("Obj") ? BlockPos.of(f.getLong("Obj")) : null, f.getBoolean("Auto")));
                luces.add(new LuzMapa(c.getInt("Color"), funciones, c.getBoolean("Parp"), c.getInt("Ret")));
            }
            boolean create = t.getBoolean("Create");
            Direction facing = Direction.byName(t.getString("Facing"));
            int encendidas = t.getInt("Encendidas");
            int dirX = 0, dirZ = 0; // hacia donde van los trenes que la ven (la flecha de la via)
            if (create) { // de Create: las dos funciones basicas, y la direccion viene de la via
                luces.add(new LuzMapa(0x2BD45A, Indicacion.VIA_LIBRE));
                luces.add(new LuzMapa(0xE53A30, Indicacion.VIA_OCUPADA));
                String est = t.getString("Estado");
                encendidas = "GREEN".equals(est) ? 1 : "RED".equals(est) ? 2 : 0;
                double dx = t.getDouble("DX"), dz = t.getDouble("DZ"), l = Math.hypot(dx, dz);
                if (l > 1e-6) {
                    dx /= l;
                    dz /= l;
                    dirX = Math.abs(dx) > 0.38 ? (int) Math.signum(dx) : 0; // a menos de 22.5 grados de un eje: recta
                    dirZ = Math.abs(dz) > 0.38 ? (int) Math.signum(dz) : 0;
                }
            } else if (facing != null) { // las luces miran a los trenes: la flecha va al reves que el facing
                dirX = -facing.getStepX();
                dirZ = -facing.getStepZ();
                if (t.getBoolean("Diagonal")) { // 45 grados mas en sentido horario
                    Direction d2 = facing.getClockWise();
                    dirX -= d2.getStepX();
                    dirZ -= d2.getStepZ();
                }
            }
            String nombre = create ? Component.translatable("bettertrainsignals.mapa.senal_create_nombre").getString()
                    : t.getString("Nombre");
            senales.put(pos, new Senal(pos, nombre, facing,
                    t.getBoolean("Baja"), t.getString("Estado"), encendidas, luces,
                    t.contains("Via") ? BlockPos.of(t.getLong("Via")) : null,
                    t.contains("VX") ? t.getDouble("VX") : BlockPos.of(t.getLong("Via")).getX() + 0.5,
                    t.contains("VZ") ? t.getDouble("VZ") : BlockPos.of(t.getLong("Via")).getZ() + 0.5, t.hasUUID("Grupo") ? t.getUUID("Grupo") : null,
                    t.getBoolean("Bloqueado"), t.getBoolean("TieneRojo"), t.getBoolean("Diagonal"), create, dirX, dirZ));
        }
        elegida = elegidaPos == null ? null : senales.get(elegidaPos);
        estaciones.clear();
        for (Tag x : m.extra().getList("Estaciones", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            BlockPos p = BlockPos.of(c.getLong("Pos"));
            estaciones.add(new Estacion(c.getString("Nombre"), c.contains("VX") ? c.getDouble("VX") : p.getX() + 0.5,
                    c.contains("VZ") ? c.getDouble("VZ") : p.getZ() + 0.5, c.getDouble("DX"), c.getDouble("DZ")));
        }
        ocupados.clear();
        for (Tag x : m.extra().getList("Ocupados", Tag.TAG_INT_ARRAY))
            ocupados.add(net.minecraft.nbt.NbtUtils.loadUUID(x));
        trenes.clear();
        for (Tag x : m.extra().getList("Trenes", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            List<double[]> vagones = new ArrayList<>();
            for (Tag v : c.getList("Vagones", Tag.TAG_COMPOUND)) {
                CompoundTag w = (CompoundTag) v;
                vagones.add(new double[] {w.getDouble("AX"), w.getDouble("AZ"), w.getDouble("BX"), w.getDouble("BZ")});
            }
            trenes.add(new Tren(c.getString("Nombre"), vagones));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        edadTramos++;
        if (++refresco % 20 == 0) // trenes y luces al dia (cada segundo)
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new PedirMapa());
    }

    // ------------------------------------------------------------------------------------------ coordenadas

    private int mapaAncho() {
        return width - (elegida != null ? PANEL + MARGEN : 0) - 2 * MARGEN;
    }

    private int mapaX0() {
        return MARGEN;
    }

    private int mapaY0() {
        return CABECERA + MARGEN;
    }

    private int mapaAlto() {
        return height - mapaY0() - MARGEN;
    }

    private float sx(double x) {
        return (float) (mapaX0() + mapaAncho() / 2.0 + (x - cx) * zoom);
    }

    private float sy(double z) {
        return (float) (mapaY0() + mapaAlto() / 2.0 + (z - cz) * zoom);
    }

    private boolean enMapa(double mx, double my) {
        return mx >= mapaX0() && mx < mapaX0() + mapaAncho() && my >= mapaY0() && my < mapaY0() + mapaAlto();
    }

    /** Punto de pantalla dentro del mapa (con margen, para lo que sobresale): lo de fuera no se pinta. */
    private boolean dentro(float x, float y) {
        return x > mapaX0() - 12 && x < mapaX0() + mapaAncho() + 12 && y > mapaY0() - 12 && y < mapaY0() + mapaAlto() + 12;
    }

    private Senal bajoRaton(double mx, double my) {
        List<Senal> l = todasBajoRaton(mx, my);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Las senales bajo el raton (su bola, si se ve, o su flecha de la via), de la mas cercana a la mas lejana. */
    private List<Senal> todasBajoRaton(double mx, double my) {
        List<Senal> l = new ArrayList<>();
        java.util.Map<Senal, Double> dist = new java.util.HashMap<>();
        for (Senal s : senales.values()) {
            double d = Double.MAX_VALUE;
            if (zoom >= ZOOM_BOLAS) {
                double dx = sx(s.pos().getX() + 0.5) - mx, dy = sy(s.pos().getZ() + 0.5) - my;
                d = dx * dx + dy * dy;
            }
            if (s.via() != null) {
                double fx = sx(s.vx()) - mx, fy = sy(s.vz()) - my;
                d = Math.min(d, fx * fx + fy * fy);
            }
            if (d <= DETECCION * DETECCION) {
                l.add(s);
                dist.put(s, d);
            }
        }
        l.sort(java.util.Comparator.comparingDouble(dist::get));
        return l;
    }

    // ------------------------------------------------------------------------------------------ dibujo

    /**
     * En 1.21 Screen.render() vuelve a llamar a renderBackground (desenfoque) y lo aplicaria ENCIMA de lo ya
     * dibujado: todo saldria borroso. El fondo se pinta una vez al principio de render().
     */
    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt); // desenfoque una sola vez, antes de dibujar nada
        int x0 = mapaX0(), y0 = mapaY0(), w = mapaAncho(), h = mapaAlto();
        g.fill(x0 - 1, y0 - 1, x0 + w + 1, y0 + h + 1, MARCO);
        g.enableScissor(x0, y0, x0 + w, y0 + h);
        Component nombreEncima = null;
        for (Estacion e : estaciones)
            if (enMapa(mx, my) && Math.abs(sx(e.x()) - mx) < 6 && Math.abs(sy(e.z()) - my) < 6)
                nombreEncima = Component.literal(e.nombre());
        for (Tren t : trenes)
            for (double[] v : t.vagones())
                if (enMapa(mx, my) && distanciaASegmento(mx, my, sx(v[0]), sy(v[1]), sx(v[2]), sy(v[3])) < 5)
                    nombreEncima = Component.literal(t.nombre());
        Senal encima = enMapa(mx, my) ? bajoRaton(mx, my) : null;
        // todo el mapa en un solo lote: sin esto, cada rectangulo (y cada trozo de linea) es un dibujo aparte
        g.drawManaged(() -> {
            dibujarFondo(g, x0, y0, w, h);
            dibujarVias(g);
            for (Estacion e : estaciones)
                if (dentro(sx(e.x()), sy(e.z())))
                    dibujarEstacion(g, e);
            for (Tren t : trenes)
                dibujarTren(g, t);
            if (elegida != null)
                dibujarEnlaces(g, elegida);
            for (Senal s : senales.values())
                if (s == elegida || dentro(sx(s.pos().getX() + 0.5), sy(s.pos().getZ() + 0.5))
                        || s.via() != null && dentro(sx(s.vx()), sy(s.vz())))
                    dibujarSenal(g, s, s == elegida || s == encima);
        });
        dibujarJugador(g);
        g.disableScissor();

        g.drawString(font, title, MARGEN, 5, 0xFFE4B763, true);
        Component ayuda = Component.translatable("bettertrainsignals.mapa.ayuda");
        g.drawString(font, ayuda, width - MARGEN - font.width(ayuda), 5, 0xA0A0A0, true);
        if (senales.isEmpty())
            g.drawCenteredString(font, Component.translatable("bettertrainsignals.mapa.vacio"), x0 + w / 2, y0 + h / 2, 0xC0C0C0);
        dibujarLeyenda(g, mx, my);

        botones.clear();
        if (elegida != null)
            dibujarPanel(g, mx, my);
        if (encima != null)
            g.renderTooltip(font, Component.literal(encima.nombre()), mx, my);
        else if (nombreEncima != null)
            g.renderTooltip(font, nombreEncima, mx, my);
        super.render(g, mx, my, pt);
    }

    /**
     * Fondo de pantalla de control: degradado azul noche, una rejilla muy tenue que se mueve con el mapa y unos
     * brillos grandes y difuminados (sin nada del terreno).
     */
    private void dibujarFondo(GuiGraphics g, int x0, int y0, int w, int h) {
        g.fillGradient(x0, y0, x0 + w, y0 + h, 0xFF0A1220, 0xFF101C2C);
        // brillos difuminados: muchos rectangulos casi transparentes, cada vez mas pequenos
        int[][] brillos = {{x0 + w / 4, y0 + h / 3, 0x2A6FB0}, {x0 + w * 3 / 4, y0 + h * 2 / 3, 0x1F8A9A}};
        for (int[] b : brillos)
            for (int r = 160; r > 0; r -= 8)
                g.fill(b[0] - r, b[1] - r * 2 / 3, b[0] + r, b[1] + r * 2 / 3, 0x05000000 | b[2]);
        // rejilla tenue cada 16 bloques (minimo 12 px), pegada al mundo
        float paso = 16 * zoom;
        while (paso < 12)
            paso *= 2;
        float ox = sx(0) % paso, oy = sy(0) % paso;
        for (float x = x0 + (ox < 0 ? ox + paso : ox); x < x0 + w; x += paso)
            g.fill(Math.round(x), y0, Math.round(x) + 1, y0 + h, 0x0FFFFFFF);
        for (float y = y0 + (oy < 0 ? oy + paso : oy); y < y0 + h; y += paso)
            g.fill(x0, Math.round(y), x0 + w, Math.round(y) + 1, 0x0FFFFFFF);
        // vineta: bordes algo mas oscuros
        g.fillGradient(x0, y0, x0 + w, y0 + 24, 0x60000000, 0x00000000);
        g.fillGradient(x0, y0 + h - 24, x0 + w, y0 + h, 0x00000000, 0x60000000);
    }

    /**
     * Tramo de via ya calculado, en coordenadas del mundo (x, z), con la seccion (grupo de Create) a la que
     * pertenece. Se calculan una vez y se reutilizan en cada fotograma: con redes grandes, recorrer el grafo y
     * muestrear cada arista en cada fotograma hacia el mapa imposible de abrir.
     */
    private record Tramo(float x0, float z0, float x1, float z1, java.util.UUID grupo) {}

    private final List<Tramo> tramos = new ArrayList<>();
    /** Firma del grafo con que se calcularon los tramos (si cambia, se recalculan) y cuantos ticks hace. */
    private long firmaTramos = Long.MIN_VALUE;
    private int edadTramos;
    /** Aunque la firma no cambie (p.ej. se ha movido una senal), se recalculan de vez en cuando (en ticks). */
    private static final int RECALCULO_TRAMOS = 200;

    /** Cambia si se anade o quita via, o se pone o quita una senal (cambian las secciones). */
    private static long firmaGrafo(ClientLevel level) {
        long firma = 17;
        var railways = Create.RAILWAYS.sided(level);
        for (TrackGraph grafo : railways.trackNetworks.values()) {
            firma = firma * 31 + grafo.getChecksum();
            firma = firma * 31 + grafo.getNodes().size();
            firma = firma * 31 + grafo.getPoints(com.simibubi.create.content.trains.graph.EdgePointType.SIGNAL).size();
        }
        return firma * 31 + railways.signalEdgeGroups.size();
    }

    /**
     * Recorre el grafo y apunta los tramos: cada arista una sola vez (el grafo la tiene en los dos sentidos),
     * partida justo donde hay senales (para que cambie de color en su sitio). Las rectas son un solo tramo entre
     * senales; las curvas, uno cada 3 bloques (como mucho 24 por trozo).
     */
    private void calcularTramos(ClientLevel level) {
        tramos.clear();
        for (TrackGraph grafo : Create.RAILWAYS.sided(level).trackNetworks.values())
            for (TrackNodeLocation loc : grafo.getNodes()) {
                if (!level.dimension().equals(loc.getDimension()))
                    continue;
                TrackNode nodo = grafo.locateNode(loc);
                if (nodo == null)
                    continue;
                for (Map.Entry<TrackNode, TrackEdge> e : grafo.getConnectionsFrom(nodo).entrySet()) {
                    TrackEdge arista = e.getValue();
                    if (arista.isInterDimensional() || nodo.getNetId() > e.getKey().getNetId())
                        continue; // la otra mitad del par ya la pinta la arista en el otro sentido
                    double largo = arista.getLength();
                    if (largo <= 0)
                        continue;
                    var datos = arista.getEdgeData();
                    List<Double> cortes = new ArrayList<>();
                    cortes.add(0.0);
                    if (datos.hasSignalBoundaries())
                        for (var punto : datos.getPoints())
                            if (punto instanceof com.simibubi.create.content.trains.signal.SignalBoundary) {
                                double d = punto.getLocationOn(arista);
                                if (d > 0 && d < largo)
                                    cortes.add(d);
                            }
                    cortes.add(largo);
                    cortes.sort(null);
                    for (int c = 0; c + 1 < cortes.size(); c++) {
                        double a = cortes.get(c), b = cortes.get(c + 1);
                        if (b - a < 1e-3)
                            continue;
                        java.util.UUID grupo = datos.hasSignalBoundaries()
                                ? datos.getGroupAtPosition(grafo, (a + b) / 2) : datos.getEffectiveEdgeGroupId(grafo);
                        int pasos = arista.isTurn() ? Mth.clamp((int) Math.ceil((b - a) / 3), 1, 24) : 1;
                        Vec3 antes = arista.getPosition(grafo, a / largo);
                        for (int i = 1; i <= pasos; i++) {
                            Vec3 p = arista.getPosition(grafo, (a + (b - a) * i / pasos) / largo);
                            tramos.add(new Tramo((float) antes.x, (float) antes.z, (float) p.x, (float) p.z, grupo));
                            antes = p;
                        }
                    }
                }
            }
    }

    /**
     * Las vias: una linea clara a escala con borde oscuro, del color de su seccion (roja si esta ocupada). Todo
     * va en un mismo lote de cuadrilateros (ver render); lo que cae fuera del mapa no se pinta.
     */
    private void dibujarVias(GuiGraphics g) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null)
            return;
        long firma = firmaGrafo(level);
        if (firma != firmaTramos || edadTramos > RECALCULO_TRAMOS) {
            calcularTramos(level);
            firmaTramos = firma;
            edadTramos = 0;
        }
        var grupos = Create.RAILWAYS.sided(level).signalEdgeGroups;
        float minX = mapaX0() - 4, minY = mapaY0() - 4, maxX = mapaX0() + mapaAncho() + 4, maxY = mapaY0() + mapaAlto() + 4;
        List<float[]> visibles = new ArrayList<>();
        Map<java.util.UUID, Integer> colores = new HashMap<>();
        for (Tramo t : tramos) {
            float x0 = sx(t.x0()), y0 = sy(t.z0()), x1 = sx(t.x1()), y1 = sy(t.z1());
            if (Math.max(x0, x1) < minX || Math.min(x0, x1) > maxX || Math.max(y0, y1) < minY || Math.min(y0, y1) > maxY)
                continue;
            java.util.UUID grupo = t.grupo();
            int color = grupo == null ? VIA : colores.computeIfAbsent(grupo, gr -> {
                if (ocupados.contains(gr))
                    return 0xFFE53A30; // seccion ocupada: rojo
                var seccion = grupos.get(gr);
                return seccion == null || seccion.color == null ? VIA
                        : 0xFF000000 | aclarar(seccion.color.get().getRGB() & 0xFFFFFF);
            });
            boolean suya = elegida != null && grupo != null && grupo.equals(elegida.grupo());
            visibles.add(new float[] {x0, y0, x1, y1, Float.intBitsToFloat(color), suya ? 1 : 0});
        }
        // linea fina de grosor fijo (no crece con el zoom) con un borde oscuro para que resalte
        for (float[] t : visibles)
            linea(g, t[0], t[1], t[2], t[3], VIA_SOMBRA, 4);
        for (float[] t : visibles) // la seccion que controla el semaforo elegido: contorno blanco de 1 px
            if (t[5] > 0)
                linea(g, t[0], t[1], t[2], t[3], 0xFFFFFFFF, 4);
        for (float[] t : visibles)
            linea(g, t[0], t[1], t[2], t[3], Float.floatToRawIntBits(t[4]), 2);
    }

    /** Estacion: marca azul centrada en su punto de via, con punta hacia donde mira (como las flechas). */
    private void dibujarEstacion(GuiGraphics g, Estacion e) {
        int x = Math.round(sx(e.x())), y = Math.round(sy(e.z()));
        int dx = 0, dz = 0;
        if (Math.abs(e.dx()) >= Math.abs(e.dz()) && e.dx() != 0)
            dx = e.dx() > 0 ? 1 : -1;
        else if (e.dz() != 0)
            dz = e.dz() > 0 ? 1 : -1;
        marcaEstacion(g, x, y, dx, dz);
    }

    /**
     * Cuadrado de 6 x 6 centrado en la esquina (x, y) (como la via, de 2 px, que va de x-1 a x) y, si hay
     * direccion, una punta de 2 filas en ese lado. Con borde negro de 1 px.
     */
    private static void marcaEstacion(GuiGraphics g, int x, int y, int dx, int dz) {
        for (int capa = 0; capa < 2; capa++) {
            int b = capa == 0 ? 1 : 0, c = capa == 0 ? 0xFF000000 : ESTACION;
            g.fill(x - 3 - b, y - 3 - b, x + 3 + b, y + 3 + b, c);
            for (int k = 0; k < 2; k++) { // punta: filas de 4 y 2 px (con borde, de 6 y 4)
                int media = 2 - k + b, d = 3 + k;
                if (dx != 0) {
                    int px = dx > 0 ? x + d : x - d - 1;
                    g.fill(px, y - media, px + 1, y + media, c);
                } else if (dz != 0) {
                    int py = dz > 0 ? y + d : y - d - 1;
                    g.fill(x - media, py, x + media, py + 1, c);
                }
            }
            if (capa == 0 && (dx != 0 || dz != 0)) { // borde de la punta: una fila mas
                int d = 5;
                if (dx != 0) {
                    int px = dx > 0 ? x + d : x - d - 1;
                    g.fill(px, y - 1, px + 1, y + 1, c);
                } else {
                    int py = dz > 0 ? y + d : y - d - 1;
                    g.fill(x - 1, py, x + 1, py + 1, c);
                }
            }
        }
        g.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFFFFF);
    }

    /** Cada vagon, una linea roja gruesa entre sus dos puntos; el nombre del tren junto al primero. */
    private void dibujarTren(GuiGraphics g, Tren t) {
        int grosor = Math.max(3, Math.round(zoom * 1.6f));
        for (double[] v : t.vagones()) {
            linea(g, sx(v[0]), sy(v[1]), sx(v[2]), sy(v[3]), 0xFF000000, grosor + 2);
            linea(g, sx(v[0]), sy(v[1]), sx(v[2]), sy(v[3]), TREN, grosor);
        }

    }

    private void dibujarJugador(GuiGraphics g) {
        var jugador = Minecraft.getInstance().player;
        if (jugador == null)
            return;
        cara(g, Math.round(sx(jugador.getX())) - 5, Math.round(sy(jugador.getZ())) - 5, 10);
    }

    /** Cara del jugador (la de su skin; Steve si aun no se ha cargado) con el sombrero, de {@code tam} px. */
    private static void cara(GuiGraphics g, int x, int y, int tam) {
        var jugador = Minecraft.getInstance().player;
        ResourceLocation skin = jugador != null ? jugador.getSkin().texture() : STEVE;
        g.fill(x - 1, y - 1, x + tam + 1, y + tam + 1, 0xFF000000);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.blit(skin, x, y, tam, tam, 8, 8, 8, 8, 64, 64);
        g.blit(skin, x, y, tam, tam, 40, 8, 8, 8, 64, 64);
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
    }

    private static double distanciaASegmento(double px, double py, float ax, float ay, float bx, float by) {
        double dx = bx - ax, dy = by - ay, l2 = dx * dx + dy * dy;
        double t = l2 == 0 ? 0 : Mth.clamp(((px - ax) * dx + (py - ay) * dy) / l2, 0, 1);
        return Math.hypot(px - (ax + t * dx), py - (ay + t * dy));
    }

    /**
     * Enlaces de la elegida: a los semaforos que anuncia (color de la luz) y desde los que la anuncian (gris), con
     * flechitas que avanzan hacia el anunciado; y una linea blanca discontinua hasta su punto de via.
     */
    private void dibujarEnlaces(GuiGraphics g, Senal s) {
        float x = sx(s.pos().getX() + 0.5), y = sy(s.pos().getZ() + 0.5);
        if (s.via() != null)
            discontinua(g, x, y, sx(s.vx()), sy(s.vz()), PUNTO_VIA);
        for (Senal otra : senales.values())
            if (otra != s && otra.luces().stream().anyMatch(l -> l.anuncia(s.pos())))
                flechas(g, sx(otra.pos().getX() + 0.5), sy(otra.pos().getZ() + 0.5), x, y, ENTRANTE);
        for (LuzMapa l : s.luces())
            for (FuncMapa f : l.funciones())
                if (f.objetivo() != null)
                    flechas(g, x, y, sx(f.objetivo().getX() + 0.5), sy(f.objetivo().getZ() + 0.5), 0xFF000000 | l.color());
    }

    private void dibujarSenal(GuiGraphics g, Senal s, boolean resaltada) {
        int color = s.colorActual();
        int contorno = resaltada ? 0xFFFFFFFF : s.bloqueado() ? 0xFFE53A30 : 0xFF000000;
        // flecha sobre la via, hacia donde van los trenes que ve (las luces miran al reves), con el color que da
        if (s.via() != null && (s.dirX() != 0 || s.dirZ() != 0)) {
            int vx = Math.round(sx(s.vx())), vy = Math.round(sy(s.vz()));
            int brillo = 0xFF000000 | aclarar(aclarar(color & 0xFFFFFF));
            int dx = s.dirX(), dz = s.dirZ();
            if (dx != 0 && dz != 0) { // en diagonal
                flechaDiagonal(g, vx, vy, dx, dz, 7.5f, contorno);
                flechaDiagonal(g, vx, vy, dx, dz, 6, color);
                flechaDiagonal(g, vx, vy, dx, dz, 3, brillo);
            } else {
                flechita(g, vx, vy, dx, dz, 6, 1, contorno);
                flechita(g, vx, vy, dx, dz, 5, 0, color);
                flechita(g, vx, vy, dx, dz, 3, 0, brillo); // brillo hacia la punta: parece una pieza de cristal
            }
        }
        if (zoom < ZOOM_BOLAS) // muy alejado: solo las flechas, las bolas se amontonarian
            return;
        int x = Math.round(sx(s.pos().getX() + 0.5)), y = Math.round(sy(s.pos().getZ() + 0.5));
        int r = RADIO + (resaltada ? 1 : 0);
        int borde = resaltada ? 0xFFFFFFFF : 0xFF000000;
        if (s.bloqueado()) { // bloqueo de emergencia: aro rojo alrededor
            disco(g, x, y, r + 3, 0xFFE53A30);
            disco(g, x, y, r + 2, 0xFF000000);
        }
        if (s.baja()) { // las bajas, cuadradas
            g.fill(x - r - 1, y - r - 1, x + r + 2, y + r + 2, borde);
            g.fill(x - r, y - r, x + r + 1, y + r + 1, color);
        } else {
            disco(g, x, y, r + 1, borde);
            disco(g, x, y, r, color);
        }
    }

    /** Leyenda fija abajo a la izquierda: que es cada cosa del mapa. */
    private void dibujarLeyenda(GuiGraphics g, int mx, int my) {
        if (leyendaOculta) { // pestanita abajo a la izquierda con una flecha hacia fuera para abrirla
            int x = mapaX0() + 4, y = mapaY0() + mapaAlto() - 18;
            botonLeyenda = new int[] {x, y, 14, 14};
            boolean sobre = mx >= x && mx < x + 14 && my >= y && my < y + 14;
            g.fill(x, y, x + 14, y + 14, sobre ? 0xE0303438 : 0xB0000000);
            flechita(g, x + 7, y + 7, 1, 0, 4, 0, 0xFFD0D0D0);
            return;
        }
        String[] claves = {"anuncia", "anunciada", "via", "tren", "estacion", "jugador"};
        int ancho = 80; // texto partido en lineas de como mucho 80 px
        List<List<FormattedCharSequence>> textos = new ArrayList<>();
        int alto = 6;
        for (String k : claves) {
            List<FormattedCharSequence> l = font.split(Component.translatable("bettertrainsignals.mapa.leyenda." + k), ancho);
            textos.add(l);
            alto += Math.max(1, l.size()) * 9 + 3;
        }
        int x = mapaX0() + 4, y = mapaY0() + mapaAlto() - alto - 4;
        g.fill(x, y, x + ancho + 30, y + alto, 0xB0000000);
        // plegar: flecha hacia dentro, arriba a la derecha de la leyenda
        int bx = x + ancho + 30 - 12, by = y + 2;
        botonLeyenda = new int[] {bx, by, 10, 10};
        boolean sobre = mx >= bx && mx < bx + 10 && my >= by && my < by + 10;
        g.fill(bx, by, bx + 10, by + 10, sobre ? 0xFF4A4D52 : 0xFF2A2C30);
        flechita(g, bx + 5, by + 5, -1, 0, 3, 0, 0xFFD0D0D0);
        int ly = y + 4;
        for (int i = 0; i < claves.length; i++) {
            int lx = x + 4;
            switch (claves[i]) {
                case "anuncia" -> flechas(g, lx, ly + 4, lx + 18, ly + 4, 0xFFFFC400);
                case "anunciada" -> flechas(g, lx, ly + 4, lx + 18, ly + 4, ENTRANTE);
                case "via" -> discontinua(g, lx, ly + 4, lx + 18, ly + 4, PUNTO_VIA);
                case "tren" -> linea(g, lx, ly + 4, lx + 18, ly + 4, TREN, 3);
                case "estacion" -> marcaEstacion(g, lx + 9, ly + 4, 1, 0);
                default -> cara(g, lx + 5, ly, 8);
            }
            for (FormattedCharSequence t : textos.get(i)) {
                g.drawString(font, t, lx + 24, ly, 0xD0D0D0, false);
                ly += 9;
            }
            ly += 3;
        }
    }

    private void dibujarPanel(GuiGraphics g, int mx, int my) {
        Senal s = elegida;
        int x0 = width - MARGEN - PANEL, y0 = mapaY0(), x = x0 + 6;
        g.fill(x0 - 1, y0 - 1, x0 + PANEL + 1, y0 + mapaAlto() + 1, MARCO);
        g.fill(x0, y0, x0 + PANEL, y0 + mapaAlto(), 0xF0202124);
        // cerrar (arriba a la derecha)
        int cx0 = x0 + PANEL - 13, cy0 = y0 + 3;
        boolean sobreCerrar = mx >= cx0 && mx < cx0 + 10 && my >= cy0 && my < cy0 + 10;
        g.fill(cx0, cy0, cx0 + 10, cy0 + 10, sobreCerrar ? 0xFFB33A3A : 0xFF4A4D52);
        for (int k = 0; k < 6; k++) { // aspa de 6 px
            g.fill(cx0 + 2 + k, cy0 + 2 + k, cx0 + 3 + k, cy0 + 3 + k, 0xFFFFFFFF);
            g.fill(cx0 + 7 - k, cy0 + 2 + k, cx0 + 8 - k, cy0 + 3 + k, 0xFFFFFFFF);
        }
        botones.add(new Boton(cx0, cy0, 10, 10, s.pos(), false, false, true));
        // el contenido no puede tapar el boton de teletransporte, que va abajo del todo
        int abajo = y0 + mapaAlto() - 6, tpY = abajo - 14;
        g.enableScissor(x0, y0, x0 + PANEL, tpY - (avisoTp != null ? 24 : 4));
        int y = y0 + 6;
        g.drawString(font, font.plainSubstrByWidth(s.nombre(), PANEL - 26), x, y, 0xFFE4B763, false);
        y += 11;
        g.drawString(font, s.pos().getX() + " " + s.pos().getY() + " " + s.pos().getZ(), x, y, 0x8A8A8A, false);
        y += 10;
        Component tipo = Component.translatable(s.create() ? "bettertrainsignals.mapa.senal_create_nombre"
                : s.baja() ? "block.bettertrainsignals.semaforo_bajo" : "block.bettertrainsignals.semaforo_basico");
        g.drawString(font, tipo, x, y, 0xB0B0B0, false);
        y += 10;
        Component estado = Component.translatable("bettertrainsignals.mapa.estado." + s.estado().toLowerCase(Locale.ROOT));
        g.drawString(font, Component.translatable("bettertrainsignals.mapa.estado", estado), x, y, 0xFFFFFF, false);
        y += 12;

        // bloqueo de emergencia: rojo pase lo que pase (solo si tiene luz roja)
        if (s.create()) { // de Create: solo las dos funciones basicas y no se puede bloquear
            y = escribir(g, Component.translatable("bettertrainsignals.mapa.es_de_create").getString(), x, y, PANEL - 12, 0xFF8FC3FF) + 4;
        } else if (s.bloqueado()) {
            g.drawString(font, Component.translatable("bettertrainsignals.mapa.bloqueado"), x, y, 0xFFE53A30, false);
            y += 11;
        }
        if (s.create()) {
            // nada: ni boton de bloqueo ni aviso de luz roja
        } else if (s.tieneRojo() || s.bloqueado()) {
            Component t = Component.translatable(s.bloqueado() ? "bettertrainsignals.mapa.quitar_bloqueo"
                    : "bettertrainsignals.mapa.bloquear");
            int w = font.width(t) + 10;
            boolean sobre = mx >= x && mx < x + w && my >= y && my < y + 13;
            g.fill(x, y, x + w, y + 13, sobre ? 0xFFE0504A : 0xFFC0302A);
            g.drawString(font, t, x + 5, y + 3, 0xFFFFFF, false);
            botones.add(new Boton(x, y, w, 13, s.pos(), false, true));
            y += 17;
        } else {
            y = escribir(g, Component.translatable("bettertrainsignals.mapa.sin_rojo").getString(), x, y, PANEL - 12, 0xFFE0A030) + 4;
        }

        g.drawString(font, Component.translatable("bettertrainsignals.mapa.luces"), x, y, 0xE4B763, false);
        y += 11;
        for (int i = 0; i < s.luces().size(); i++) {
            LuzMapa l = s.luces().get(i);
            boolean encendida = (s.encendidas() >> i & 1) != 0;
            g.fill(x, y, x + 9, y + 9, encendida ? 0xFFFFFFFF : 0xFF000000);
            g.fill(x + 1, y + 1, x + 8, y + 8, 0xFF000000 | (encendida ? l.color() : oscurecer(l.color())));
            StringBuilder texto = new StringBuilder();
            for (FuncMapa f : l.funciones()) // por orden de prioridad
                texto.append(texto.isEmpty() ? "" : " > ").append(f.indicacion().nombre().getString());
            if (l.parpadea())
                texto.append(" · ").append(Component.translatable("bettertrainsignals.mapa.parpadea").getString());
            if (l.retardo() > 0)
                texto.append(" · +").append(l.retardo()).append(" s");
            y = escribir(g, texto.toString(), x + 13, y, PANEL - 20, encendida ? 0xFFFFFF : 0x9A9A9A);
            for (FuncMapa f : l.funciones()) {
                if (!f.indicacion().usaEnlace())
                    continue;
                Senal destino = f.objetivo() == null ? null : senales.get(f.objetivo());
                String nombre = f.objetivo() == null ? Component.translatable("bettertrainsignals.mapa.nada").getString()
                        : destino != null ? destino.nombre()
                        : Component.translatable("bettertrainsignals.mapa.senal_create").getString();
                String linea = "→ " + nombre + (f.auto() ? " (auto)" : "");
                boolean sobre = destino != null && mx >= x + 13 && mx < x0 + PANEL && my >= y && my < y + 10;
                g.drawString(font, linea, x + 13, y, sobre ? 0xFFFFFF : 0x8FC3FF, false);
                if (destino != null)
                    botones.add(new Boton(x + 13, y, PANEL - 20, 10, destino.pos(), false));
                y += 10;
            }
            y += 3;
        }

        y += 4;
        g.drawString(font, Component.translatable("bettertrainsignals.mapa.anunciada_por"), x, y, 0xE4B763, false);
        y += 11;
        boolean alguno = false;
        for (Senal otra : senales.values()) {
            if (otra == s || otra.luces().stream().noneMatch(l -> l.anuncia(s.pos())))
                continue;
            alguno = true;
            boolean sobre = mx >= x && mx < x0 + PANEL && my >= y && my < y + 10;
            g.drawString(font, "← " + otra.nombre(), x, y, sobre ? 0xFFFFFF : ENTRANTE, false);
            botones.add(new Boton(x, y, PANEL - 12, 10, otra.pos(), false));
            y += 10;
        }
        if (!alguno)
            g.drawString(font, Component.translatable("bettertrainsignals.mapa.nadie"), x, y, 0x7A7A7A, false);
        g.disableScissor();

        // teletransporte, abajo del todo: solo en creativo y con permisos de comandos (deja el comando en el chat);
        // si no se puede, sale apagado y al pulsarlo dice por que
        Component motivo = motivoSinTp();
        Component tp = Component.translatable("bettertrainsignals.mapa.teletransporte");
        int w = PANEL - 12;
        boolean sobre = mx >= x && mx < x + w && my >= tpY && my < tpY + 14;
        if (motivo == null) {
            g.fill(x, tpY, x + w, tpY + 14, 0xFF000000);
            g.fill(x + 1, tpY + 1, x + w - 1, tpY + 13, sobre ? 0xFFFFE08A : 0xFFF0C25A);
            g.fill(x + 1, tpY + 1, x + w - 1, tpY + 2, 0xFFFFF0C0);
            g.drawString(font, tp, x + (w - font.width(tp)) / 2, tpY + 3, 0x2A1E05, false);
        } else {
            g.fill(x, tpY, x + w, tpY + 14, 0xFF000000);
            g.fill(x + 1, tpY + 1, x + w - 1, tpY + 13, 0xFF3C3A36);
            g.drawString(font, tp, x + (w - font.width(tp)) / 2, tpY + 3, 0x7A766E, false);
        }
        botones.add(new Boton(x, tpY, w, 14, s.pos(), true));
        if (avisoTp != null && net.minecraft.Util.getMillis() < avisoTpHasta) {
            List<FormattedCharSequence> l = font.split(avisoTp, w);
            int ay = tpY - 3 - l.size() * 10;
            for (FormattedCharSequence t : l) {
                g.drawString(font, t, x, ay, 0xFFFF5A50, false);
                ay += 10;
            }
        } else {
            avisoTp = null;
        }
    }

    /** Por que no se puede usar el teletransporte (null = se puede). */
    private static Component motivoSinTp() {
        var jugador = Minecraft.getInstance().player;
        if (jugador == null || !jugador.isCreative())
            return Component.translatable("bettertrainsignals.mapa.tp_creativo");
        if (!jugador.hasPermissions(2))
            return Component.translatable("bettertrainsignals.mapa.tp_permisos");
        return null;
    }

    private int escribir(GuiGraphics g, String texto, int x, int y, int ancho, int color) {
        for (FormattedCharSequence l : font.split(Component.literal(texto), ancho)) {
            g.drawString(font, l, x, y, color, false);
            y += 10;
        }
        return y;
    }

    /** Deja en el chat el /tp que pone al jugador 3 bloques delante de las luces, mirandolas. */
    private void teletransportar(Senal s) {
        if (s.dirX() == 0 && s.dirZ() == 0)
            return;
        // las luces miran al reves que la flecha (hacia los trenes que llegan)
        double l = Math.hypot(s.dirX(), s.dirZ());
        double fx = -s.dirX() / l, fz = -s.dirZ() / l;
        double yawSenal = Math.atan2(-fx, fz);
        double x = s.pos().getX() + 0.5 + fx * 3, z = s.pos().getZ() + 0.5 + fz * 3;
        double pies = s.via() != null ? s.via().getY() : s.pos().getY() - 1;
        double luces = s.pos().getY() + (s.baja() ? 0.5 : 1.3);
        float yaw = (float) Math.toDegrees(yawSenal) + 180;
        float pitch = (float) -Math.toDegrees(Math.atan2(luces - (pies + 1.62), 3));
        String comando = String.format(Locale.ROOT, "/tp @s %.2f %.2f %.2f %.1f %.1f", x, pies, z, yaw, pitch);
        Minecraft.getInstance().setScreen(new ChatScreen(comando));
    }

    // ------------------------------------------------------------------------------------------ raton

    @Override
    public boolean mouseClicked(double mx, double my, int boton) {
        arrastrado = false;
        int[] bl = botonLeyenda;
        if (mx >= bl[0] && mx < bl[0] + bl[2] && my >= bl[1] && my < bl[1] + bl[3]) {
            leyendaOculta = !leyendaOculta;
            return true;
        }
        for (Boton b : botones)
            if (mx >= b.x() && mx < b.x() + b.w() && my >= b.y() && my < b.y() + b.h()) {
                Senal destino = senales.get(b.destino());
                if (b.cerrar()) {
                    elegida = null;
                    return true;
                }
                if (destino == null)
                    return true;
                if (b.bloqueo()) { // bloquear o quitar el bloqueo; los datos vuelven con el refresco
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(new bettertrainsignals.red.BloqueoEmergencia(destino.pos(), !destino.bloqueado()));
                    refresco = 15;
                } else if (b.tp()) {
                    Component motivo = motivoSinTp();
                    if (motivo == null) {
                        teletransportar(destino);
                    } else { // no hace nada: solo dice por que
                        avisoTp = motivo;
                        avisoTpHasta = net.minecraft.Util.getMillis() + 3000;
                    }
                } else {
                    elegida = destino;
                    cx = destino.pos().getX() + 0.5;
                    cz = destino.pos().getZ() + 0.5;
                }
                return true;
            }
        if (enMapa(mx, my)) {
            // si hay varias juntas (una detras de otra), cada clic pasa a la siguiente
            List<Senal> juntas = todasBajoRaton(mx, my);
            Senal s = juntas.isEmpty() ? null : juntas.get((juntas.indexOf(elegida) + 1) % juntas.size());
            if (s != null) {
                elegida = s;
                arrastrado = true; // que soltar no la deseleccione
                return true;
            }
        }
        return super.mouseClicked(mx, my, boton);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int boton, double dx, double dy) {
        if (enMapa(mx, my)) {
            cx -= dx / zoom;
            cz -= dy / zoom;
            arrastrado = true;
            return true;
        }
        return super.mouseDragged(mx, my, boton, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int boton) {
        if (!arrastrado && enMapa(mx, my) && bajoRaton(mx, my) == null)
            elegida = null;
        arrastrado = false;
        return super.mouseReleased(mx, my, boton);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double deltaX, double delta) {
        if (!enMapa(mx, my))
            return false;
        double wx = cx + (mx - mapaX0() - mapaAncho() / 2.0) / zoom;
        double wz = cz + (my - mapaY0() - mapaAlto() / 2.0) / zoom;
        zoom = Mth.clamp(zoom * (float) Math.pow(1.25, delta), 0.25f, 16);
        cx = wx - (mx - mapaX0() - mapaAncho() / 2.0) / zoom;
        cz = wz - (my - mapaY0() - mapaAlto() / 2.0) / zoom;
        return true;
    }

    // ------------------------------------------------------------------------------------------ utilidades

    /**
     * Linea de {@code grosor} px como un solo cuadrilatero (antes era un rectangulo por pixel), alargada medio
     * grosor por cada punta para que los tramos seguidos empalmen sin huecos.
     */
    private static void linea(GuiGraphics g, float x0, float y0, float x1, float y1, int color, int grosor) {
        float dx = x1 - x0, dy = y1 - y0, largo = (float) Math.sqrt(dx * dx + dy * dy), h = grosor / 2f;
        float ux = 1, uy = 0;
        if (largo >= 1e-3f) {
            ux = dx / largo;
            uy = dy / largo;
        }
        float ax = x0 - ux * h, ay = y0 - uy * h, bx = x1 + ux * h, by = y1 + uy * h; // puntas alargadas
        float nx = -uy * h, ny = ux * h; // medio grosor hacia un lado
        var m = g.pose().last().pose();
        var vc = g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
        int a = color >>> 24, r = color >> 16 & 0xFF, gr = color >> 8 & 0xFF, b = color & 0xFF;
        // mismo sentido de giro que GuiGraphics.fill (arriba-izq, abajo-izq, abajo-der, arriba-der)
        float[][] v = {{ax - nx, ay - ny}, {bx - nx, by - ny}, {bx + nx, by + ny}, {ax + nx, ay + ny}};
        float giro = (v[1][0] - v[0][0]) * (v[2][1] - v[1][1]) - (v[1][1] - v[0][1]) * (v[2][0] - v[1][0]);
        if (giro > 0) // al reves que fill: se recorre en el otro sentido
            v = new float[][] {v[0], v[3], v[2], v[1]};
        for (float[] p : v)
            vc.addVertex(m, p[0], p[1], 0).setColor(r, gr, b, a);
    }

    private static void discontinua(GuiGraphics g, float x0, float y0, float x1, float y1, int color) {
        float largo = (float) Math.hypot(x1 - x0, y1 - y0);
        if (largo < 1 || largo > 4000)
            return;
        for (float d = 0; d < largo; d += 6) {
            float a = d / largo, b = Math.min(1, (d + 3) / largo);
            linea(g, x0 + (x1 - x0) * a, y0 + (y1 - y0) * a, x0 + (x1 - x0) * b, y0 + (y1 - y0) * b, color, 1);
        }
    }

    /** Linea con flechitas que avanzan poco a poco hacia el final (como las de navegacion de Create). */
    private static void flechas(GuiGraphics g, float x0, float y0, float x1, float y1, int color) {
        float dx = x1 - x0, dy = y1 - y0, largo = (float) Math.hypot(dx, dy);
        if (largo < 2 || largo > 4000)
            return;
        linea(g, x0, y0, x1, y1, 0x80000000 | color & 0xFFFFFF, 1);
        float ux = dx / largo, uy = dy / largo, desfase = Util.getMillis() % 1000L / 1000f * 14;
        for (float d = desfase; d < largo; d += 14) {
            float px = x0 + ux * d, py = y0 + uy * d;
            for (int k = 0; k < 4; k++) { // chevron: dos patitas hacia atras
                float bx = px - ux * k, by = py - uy * k;
                g.fill(Math.round(bx - uy * k), Math.round(by + ux * k), Math.round(bx - uy * k) + 1, Math.round(by + ux * k) + 1, color);
                g.fill(Math.round(bx + uy * k), Math.round(by - ux * k), Math.round(bx + uy * k) + 1, Math.round(by - ux * k) + 1, color);
            }
        }
    }

    /**
     * Flecha en diagonal (dx, dz de -1 o 1): triangulo con la punta hacia (dx, dz), centrado en la esquina (x, y).
     * {@code tam} es la distancia del centro a la punta; la base es igual de ancha que el triangulo es largo.
     */
    private static void flechaDiagonal(GuiGraphics g, int x, int y, int dx, int dz, float tam, int color) {
        float ux = dx * 0.7071f, uz = dz * 0.7071f; // direccion de la punta
        int r = (int) Math.ceil(tam) + 1;
        for (int py = -r; py < r; py++)
            for (int px = -r; px < r; px++) {
                float cx = px + 0.5f, cz = py + 0.5f;
                float a = cx * ux + cz * uz;          // a lo largo de la flecha
                float b = Math.abs(-cx * uz + cz * ux); // de lado
                if (a <= tam && a >= -tam * 0.6f && b <= (tam - a) * 0.62f)
                    g.fill(x + px, y + py, x + px + 1, y + py + 1, color);
            }
    }

    /**
     * Flecha (triangulo) centrada entre los pixeles x-1 y x (y entre y-1 e y), que apunta en (dx, dz): la punta mide
     * 2 px y cada fila hacia atras 2 px mas. {@code borde} > 0 la hace mas grande (para el contorno negro de detras).
     */
    private static void flechita(GuiGraphics g, int x, int y, int dx, int dz, int tam, int borde, int color) {
        int largo = tam + borde;
        for (int i = 0; i < largo; i++) { // i = 0 en la punta
            // la fila de atras del contorno no se ensancha mas: si no, sus esquinas sobresalen
            int media = borde > 0 ? Math.min(1 + i, tam) : 1 + i;
            int a = largo / 2 - i; // distancia desde el centro hacia la punta
            if (dx != 0) {
                int px = dx > 0 ? x + a - 1 : x - a;
                g.fill(px, y - media, px + 1, y + media, color);
            } else {
                int py = dz > 0 ? y + a - 1 : y - a;
                g.fill(x - media, py, x + media, py + 1, color);
            }
        }
    }

    private static void disco(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int media = (int) Math.round(Math.sqrt(r * r - dy * dy + 0.5));
            g.fill(cx - media, cy + dy, cx + media + 1, cy + dy + 1, color);
        }
    }

    /** Color de seccion algo mas claro, que se lea sobre el fondo oscuro. */
    private static int aclarar(int c) {
        int r = c >> 16 & 0xFF, gr = c >> 8 & 0xFF, b = c & 0xFF;
        return (r + (255 - r) / 3) << 16 | (gr + (255 - gr) / 3) << 8 | (b + (255 - b) / 3);
    }

    private static int oscurecer(int c) {
        return (int) ((c >> 16 & 0xFF) * 0.3) << 16 | (int) ((c >> 8 & 0xFF) * 0.3) << 8 | (int) ((c & 0xFF) * 0.3);
    }
}
