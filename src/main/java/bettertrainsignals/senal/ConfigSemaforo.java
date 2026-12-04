package bettertrainsignals.senal;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/**
 * Lo que se escoge en la ventana del semaforo: las luces (en el semaforo alto de arriba abajo; en la senal baja
 * arriba izquierda, arriba derecha, abajo izquierda, abajo derecha), cada una con su color, si parpadea, cuanto se
 * mantiene encendida y sus funciones por orden de prioridad (las de anuncio, con el semaforo que anuncian: null = el
 * siguiente mas cercano en el sentido de la marcha; las de redstone, con su efecto y su fuente). Ademas, la marca que se pinta sobre la via (tipo, material y ajuste lateral),
 * el estilo del modelo ({@link Estilos}) y el color del cuerpo (todo menos las viseras y el mastil).
 */
public class ConfigSemaforo {
    public static final int MIN_LUCES = 2;
    public static final int MAX_LUCES = 4;
    /** Segundos maximos que una luz se puede mantener encendida despues de apagarse. */
    public static final int MAX_RETARDO = 30;

    public static final int VERDE = 0x19E36A;
    public static final int ROJO = 0xFF2A1F;
    public static final int AMARILLO = 0xFFC400;
    public static final int BLANCO = 0xF2F4FF;
    public static final int AZUL = 0x3A7BFF;
    /** Color del cuerpo por defecto: casi negro (sobre la textura con grano queda un negro con algo de textura). */
    public static final int COLOR_CUERPO = 0x2B2D33;
    public static final int COLOR_BORDE = 0xFFFFFF;

    /** Funciones que puede tener como mucho una luz. */
    public static final int MAX_FUNCIONES = 4;

    /**
     * Una funcion de una luz: cuando se enciende (o, la de "apagar", cuando se apaga).
     *
     * @param enlace     semaforo anunciado (misma dimension); solo cuenta en las de anuncio. Null: el automatico.
     * @param efecto     solo en las de Redstone: EFECTO_*
     * @param frecuencia solo en las de Redstone: false = redstone de cable (al semaforo o a su poste); true = la
     *                   frecuencia de Redstone Link de Create formada por {@code frec1} y {@code frec2} (null = hueco
     *                   vacio, como en Create)
     * @param autoFijo   solo en las de anuncio en automatico: la senal que se encontro al escoger "Auto". Se queda
     *                   fija (aunque luego aparezca otra mas cerca) hasta que esa senal se rompe; null = buscarla
     */
    public record Funcion(Indicacion indicacion, BlockPos enlace, int efecto, boolean frecuencia,
                          ResourceLocation frec1, ResourceLocation frec2, BlockPos autoFijo) {
        public Funcion(Indicacion indicacion, BlockPos enlace) {
            this(indicacion, enlace, EFECTO_NADA, false, null, null, null);
        }

        /** Otro enlace (null = automatico, que se buscara de nuevo). */
        public Funcion conEnlace(BlockPos nuevo) {
            return new Funcion(indicacion, nuevo, efecto, frecuencia, frec1, frec2, null);
        }

        public Funcion conAutoFijo(BlockPos fijo) {
            return new Funcion(indicacion, enlace, efecto, frecuencia, frec1, frec2, fijo);
        }

        /** Redstone que apaga la luz (en vez de encenderla). */
        public boolean apaga() {
            return indicacion == Indicacion.SIEMPRE_APAGADA || indicacion == Indicacion.REDSTONE && efecto == EFECTO_APAGA;
        }

        public boolean redstoneDeCable() {
            return indicacion == Indicacion.REDSTONE && !frecuencia;
        }

        CompoundTag guardar() {
            CompoundTag t = new CompoundTag();
            t.putString("Indicacion", indicacion.name());
            if (enlace != null && indicacion.usaEnlace())
                t.put("Enlace", escribirPos(enlace));
            if (enlace == null && autoFijo != null && indicacion.usaEnlace())
                t.put("AutoFijo", escribirPos(autoFijo));
            if (indicacion == Indicacion.REDSTONE) {
                if (efecto != EFECTO_NADA)
                    t.putInt("Efecto", efecto);
                if (frecuencia) {
                    t.putBoolean("Frecuencia", true);
                    if (frec1 != null)
                        t.putString("Frec1", frec1.toString());
                    if (frec2 != null)
                        t.putString("Frec2", frec2.toString());
                }
            }
            return t;
        }

        static Funcion cargar(CompoundTag c) {
            return new Funcion(Indicacion.porNombre(c.getString("Indicacion"), Indicacion.SIEMPRE_APAGADA),
                    c.contains("Enlace", Tag.TAG_COMPOUND) ? leerPos(c.getCompound("Enlace")) : null,
                    Math.max(0, Math.min(EFECTO_APAGA, c.getInt("Efecto"))),
                    c.getBoolean("Frecuencia"),
                    c.contains("Frec1", Tag.TAG_STRING) ? ResourceLocation.tryParse(c.getString("Frec1")) : null,
                    c.contains("Frec2", Tag.TAG_STRING) ? ResourceLocation.tryParse(c.getString("Frec2")) : null,
                    c.contains("AutoFijo", Tag.TAG_COMPOUND) ? leerPos(c.getCompound("AutoFijo")) : null);
        }
    }

    /**
     * Una luz: su color, si parpadea, cuanto se mantiene encendida y sus funciones, de mas a menos prioridad (la
     * primera que tiene algo que decir es la que manda: ver {@link #decide}).
     *
     * @param parpadea se enciende y se apaga (lo pinta asi el cliente; la luz que da el bloque no cambia)
     * @param retardo  segundos que sigue encendida despues de que deje de tocarle (0 = se apaga al momento)
     */
    public record Luz(int color, List<Funcion> funciones, boolean parpadea, int retardo) {
        public Luz {
            funciones = funciones.isEmpty() ? List.of(new Funcion(Indicacion.SIEMPRE_APAGADA, null)) : List.copyOf(funciones);
        }

        public Luz(int color, Indicacion indicacion, BlockPos enlace) {
            this(color, List.of(new Funcion(indicacion, enlace)), false, 0);
        }

        /** La funcion de mas prioridad (la que se ve en el mapa como principal). */
        public Indicacion indicacion() {
            return funciones.get(0).indicacion();
        }

        public boolean tiene(Indicacion i) {
            for (Funcion f : funciones)
                if (f.indicacion() == i)
                    return true;
            return false;
        }

        public Luz sinEnlaces() {
            List<Funcion> nuevas = new ArrayList<>();
            for (Funcion f : funciones)
                nuevas.add(f.conEnlace(null));
            return new Luz(color, nuevas, parpadea, retardo);
        }

        public Luz quitarEnlaceA(BlockPos pos) {
            List<Funcion> nuevas = new ArrayList<>();
            for (Funcion f : funciones)
                nuevas.add(pos.equals(f.enlace()) ? f.conEnlace(null) : f);
            return new Luz(color, nuevas, parpadea, retardo);
        }

        /**
         * Lo que dice la luz segun que funciones se cumplen ahora ({@code cumple[k]} = la funcion k tiene algo que
         * decir): la primera que se cumple manda. Devuelve su indice, o -1 si ninguna (entonces, apagada).
         */
        public int decide(boolean[] cumple) {
            for (int k = 0; k < funciones.size() && k < cumple.length; k++)
                if (cumple[k])
                    return k;
            return -1;
        }
    }

    /**
     * Que hace la redstone de una funcion Redstone: encender la luz y nada mas (decorativa), encenderla y forzar via
     * libre, encenderla y forzar via ocupada, o apagar la luz (para que no se encienda por sus otras funciones).
     */
    public static final int EFECTO_NADA = 0, EFECTO_LIBRE = 1, EFECTO_OCUPADA = 2, EFECTO_APAGA = 3, EFECTOS = 4;

    /** Alguna funcion Redstone con ese efecto. */
    public boolean redstoneCon(int efecto) {
        for (Luz l : luces)
            for (Funcion f : l.funciones())
                if (f.indicacion() == Indicacion.REDSTONE && f.efecto() == efecto)
                    return true;
        return false;
    }

    /** Alguna funcion Redstone de cable (las de frecuencia no miran la redstone de alrededor). */
    public boolean redstoneDeCable() {
        for (Luz l : luces)
            for (Funcion f : l.funciones())
                if (f.redstoneDeCable())
                    return true;
        return false;
    }

    /**
     * Avisos de una luz cuya combinacion de funciones no tiene sentido (se deja guardar igual): dos estados de la
     * via distintos en la misma luz, "siempre apagada" junto a otras, funciones repetidas o una redstone que apaga
     * sin nada debajo que apagar. Vacio si esta bien.
     */
    public static List<net.minecraft.network.chat.Component> avisos(Luz l) {
        List<net.minecraft.network.chat.Component> avisos = new ArrayList<>();
        List<Funcion> fs = l.funciones();
        if (fs.size() < 2)
            return avisos;
        String base = "bettertrainsignals.aviso.funciones.";
        // dos estados de la via distintos: la luz ya no los distingue
        List<Indicacion> deVia = new ArrayList<>();
        for (Funcion f : fs)
            if (f.indicacion().deVia() && !deVia.contains(f.indicacion()))
                deVia.add(f.indicacion());
        if (deVia.contains(Indicacion.VIA_LIBRE) && deVia.contains(Indicacion.VIA_OCUPADA))
            avisos.add(net.minecraft.network.chat.Component.translatable(base + "libre_ocupada"));
        else if (deVia.size() >= 2)
            avisos.add(net.minecraft.network.chat.Component.translatable(base + "dos_de_via",
                    deVia.get(0).nombre(), deVia.get(1).nombre()));
        for (int k = 0; k < fs.size(); k++) {
            Funcion f = fs.get(k);
            if (f.indicacion() == Indicacion.SIEMPRE_APAGADA) {
                avisos.add(net.minecraft.network.chat.Component.translatable(base + (k == 0 ? "apagada_primera" : "apagada_debajo")));
                break;
            }
        }
        for (int k = 0; k < fs.size(); k++)
            if (fs.subList(0, k).contains(fs.get(k))) {
                avisos.add(net.minecraft.network.chat.Component.translatable(base + "repetida", fs.get(k).indicacion().nombre()));
                break;
            }
        for (int k = 0; k < fs.size(); k++) {
            Funcion f = fs.get(k);
            if (f.indicacion() != Indicacion.REDSTONE || f.efecto() != EFECTO_APAGA)
                continue;
            boolean algoDebajo = false;
            for (Funcion d : fs.subList(k + 1, fs.size()))
                algoDebajo |= !d.apaga();
            if (!algoDebajo) {
                avisos.add(net.minecraft.network.chat.Component.translatable(base + "apaga_sin_nada"));
                break;
            }
        }
        return avisos;
    }

    public final List<Luz> luces = new ArrayList<>(lucesPorDefecto());
    /** Marca que se pinta sobre la via (por defecto la de Create). */
    public Baliza.Tipo baliza = Baliza.Tipo.CREATE;
    /** Material de las rampas de la baliza normal (uno de {@link Baliza#MATERIALES}). */
    public ResourceLocation material = Baliza.MATERIAL_DEFECTO;
    /** Metal de la baliza pequena (uno de {@link Baliza#METALES}). */
    public ResourceLocation metal = Baliza.METAL_DEFECTO;
    /** Ajuste lateral de la marca en px (positivo = a la derecha mirando hacia donde apunta la flecha). */
    public int lateral;
    /** Estilo del modelo (0 = el normal); ver {@link Estilos}. */
    public int estilo;
    /** Color con el que se tine el cuerpo (la textura es gris clara con grano; por defecto casi negro). */
    public int colorCuerpo = COLOR_CUERPO;
    /** Color 2: el del borde blanco (placa, discos, hojas de alta velocidad...). Blanco = la textura tal cual. */
    public int colorBorde = COLOR_BORDE;
    /** Viseras del semaforo alto: 0 cortas, 1 normales, 2 largas. */
    public int visera = 1;
    /** Si el semaforo da luz alrededor (como una antorcha) mientras tiene alguna luz encendida. */
    public boolean daLuz;
    /**
     * Semaforo alto de 4 luces: la cuarta va aparte, debajo de una cabeza de 3, en su propia placa octogonal
     * adelantada respecto al poste (con los colores del cuerpo). Funciona como cualquier otra luz.
     */
    public boolean cuartaAparte;
    /** Cuanto se sube (+) o se baja (-) la cuarta luz aparte, en px del modelo. */
    public int cuartaAltura;
    public static final int CUARTA_ALTURA_MIN = -8, CUARTA_ALTURA_MAX = 2;

    /** Verde arriba via libre, rojo en medio via ocupada, amarillo abajo anuncio de parada. */
    public static List<Luz> lucesPorDefecto() {
        return List.of(
                new Luz(VERDE, Indicacion.VIA_LIBRE, null),
                new Luz(ROJO, Indicacion.VIA_OCUPADA, null),
                new Luz(AMARILLO, Indicacion.ANUNCIO_PARADA, null));
    }

    /**
     * Senal baja espanola (2 cuerpos de 2 focos): rojo arriba a la izquierda, verde arriba a la derecha,
     * blanco abajo a la izquierda (sin uso por defecto) y amarillo abajo a la derecha.
     */
    public static List<Luz> lucesBajaPorDefecto() {
        return Estilos.BAJO.get(0).porDefecto();
    }

    /** Bits de las luces que tienen esa funcion (bit i = luz i). */
    public int mascara(Indicacion indicacion) {
        int m = 0;
        for (int i = 0; i < luces.size(); i++)
            if (luces.get(i).tiene(indicacion))
                m |= 1 << i;
        return m;
    }

    public boolean tiene(Indicacion indicacion) {
        return mascara(indicacion) != 0;
    }

    public CompoundTag guardar() {
        CompoundTag tag = new CompoundTag();
        ListTag lista = new ListTag();
        for (Luz l : luces) {
            // la primera funcion va tambien suelta, como antes de que hubiera varias (Indicacion, Enlace, Efecto)
            CompoundTag t = l.funciones().get(0).guardar();
            t.putInt("Color", l.color());
            if (l.parpadea())
                t.putBoolean("Parpadea", true);
            if (l.retardo() > 0)
                t.putInt("Retardo", l.retardo());
            ListTag funciones = new ListTag();
            for (Funcion f : l.funciones())
                funciones.add(f.guardar());
            t.put("Funciones", funciones);
            lista.add(t);
        }
        tag.put("Luces", lista);
        tag.putString("Baliza", baliza.name());
        tag.putString("Material", material.toString());
        tag.putString("Metal", metal.toString());
        tag.putInt("Lateral", lateral);
        tag.putInt("Estilo", estilo);
        tag.putInt("ColorCuerpo", colorCuerpo);
        tag.putInt("ColorBorde", colorBorde);
        tag.putInt("Visera", visera);
        tag.putBoolean("DaLuz", daLuz);
        tag.putBoolean("CuartaAparte", cuartaAparte);
        tag.putInt("CuartaAltura", cuartaAltura);
        return tag;
    }

    /** Solo cambia lo que viene en la etiqueta (una etiqueta vacia deja la configuracion como esta). */
    public void cargar(CompoundTag tag) {
        if (tag.contains("Baliza", Tag.TAG_STRING))
            baliza = Baliza.Tipo.porNombre(tag.getString("Baliza"), baliza);
        if (tag.contains("Material", Tag.TAG_STRING)) {
            ResourceLocation m = ResourceLocation.tryParse(tag.getString("Material"));
            if (Baliza.MATERIALES.contains(m))
                material = m;
        }
        if (tag.contains("Metal", Tag.TAG_STRING)) {
            ResourceLocation m = ResourceLocation.tryParse(tag.getString("Metal"));
            if (Baliza.METALES.contains(m))
                metal = m;
        }
        if (tag.contains("Lateral", Tag.TAG_INT))
            lateral = Math.max(-Baliza.MAX_LATERAL, Math.min(Baliza.MAX_LATERAL, tag.getInt("Lateral")));
        if (tag.contains("Estilo", Tag.TAG_INT))
            estilo = Estilos.valido(tag.getInt("Estilo"));
        if (tag.contains("DaLuz"))
            daLuz = tag.getBoolean("DaLuz");
        if (tag.contains("CuartaAparte"))
            cuartaAparte = tag.getBoolean("CuartaAparte");
        if (tag.contains("CuartaAltura", Tag.TAG_INT))
            cuartaAltura = Math.max(CUARTA_ALTURA_MIN, Math.min(CUARTA_ALTURA_MAX, tag.getInt("CuartaAltura")));
        if (tag.contains("Visera", Tag.TAG_INT))
            visera = Math.max(0, Math.min(2, tag.getInt("Visera")));
        if (tag.contains("ColorBorde", Tag.TAG_INT))
            colorBorde = tag.getInt("ColorBorde") & 0xFFFFFF;
        if (tag.contains("ColorCuerpo", Tag.TAG_INT))
            colorCuerpo = tag.getInt("ColorCuerpo") & 0xFFFFFF;
        if (!tag.contains("Luces", Tag.TAG_LIST))
            return;
        List<Luz> nuevas = new ArrayList<>();
        for (Tag t : tag.getList("Luces", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            List<Funcion> funciones = new ArrayList<>();
            if (c.contains("Funciones", Tag.TAG_LIST)) {
                for (Tag f : c.getList("Funciones", Tag.TAG_COMPOUND))
                    if (funciones.size() < MAX_FUNCIONES)
                        funciones.add(Funcion.cargar((CompoundTag) f));
            } else { // de antes de que hubiera varias: una sola, suelta en la luz
                funciones.add(Funcion.cargar(c));
            }
            nuevas.add(new Luz(c.getInt("Color") & 0xFFFFFF, funciones, c.getBoolean("Parpadea"),
                    Math.max(0, Math.min(MAX_RETARDO, c.getInt("Retardo")))));
        }
        if (nuevas.size() >= MIN_LUCES && nuevas.size() <= MAX_LUCES) {
            luces.clear();
            luces.addAll(nuevas);
        }
    }

    /** Las mismas luces sin enlaces (para la configuracion predeterminada del jugador). */
    public void quitarEnlaces() {
        luces.replaceAll(Luz::sinEnlaces);
    }

    /** Deja exactamente {@code n} luces (para los semaforos de numero fijo): sobran por abajo, faltan apagadas. */
    public void ajustarNumero(int n) {
        while (luces.size() > n)
            luces.remove(luces.size() - 1);
        while (luces.size() < n)
            luces.add(new Luz(BLANCO, Indicacion.SIEMPRE_APAGADA, null));
    }

    /** Posicion como {X, Y, Z} (igual que en la version de Forge; NbtUtils cambio de formato en 1.21). */
    static CompoundTag escribirPos(BlockPos p) {
        CompoundTag t = new CompoundTag();
        t.putInt("X", p.getX());
        t.putInt("Y", p.getY());
        t.putInt("Z", p.getZ());
        return t;
    }

    static BlockPos leerPos(CompoundTag t) {
        return new BlockPos(t.getInt("X"), t.getInt("Y"), t.getInt("Z"));
    }
}
