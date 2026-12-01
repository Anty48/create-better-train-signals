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
 * arriba izquierda, arriba derecha, abajo izquierda, abajo derecha), cada una con su color, su indicacion, si
 * parpadea, cuanto se mantiene encendida y, si es de anuncio, el semaforo que anuncia (null = el siguiente mas
 * cercano en el sentido de la marcha). Ademas, la marca que se pinta sobre la via (tipo, material y ajuste lateral),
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

    /**
     * @param enlace   semaforo anunciado (misma dimension); solo cuenta en las de anuncio. Null: el automatico.
     * @param parpadea se enciende y se apaga (lo pinta asi el cliente; la luz que da el bloque no cambia)
     * @param retardo  segundos que sigue encendida despues de que deje de tocarle (0 = se apaga al momento)
     */
    public record Luz(int color, Indicacion indicacion, BlockPos enlace, boolean parpadea, int retardo, int efecto) {
        public Luz(int color, Indicacion indicacion, BlockPos enlace) {
            this(color, indicacion, enlace, false, 0, EFECTO_NADA);
        }

        public Luz(int color, Indicacion indicacion, BlockPos enlace, boolean parpadea, int retardo) {
            this(color, indicacion, enlace, parpadea, retardo, EFECTO_NADA);
        }

        public Luz conEnlace(BlockPos nuevo) {
            return new Luz(color, indicacion, nuevo, parpadea, retardo, efecto);
        }

        boolean redstoneCon(int queEfecto) {
            return indicacion == Indicacion.REDSTONE && efecto == queEfecto;
        }
    }

    /** Que hace la redstone que enciende una luz en Redstone: nada (decorativa), forzar via libre u ocupada. */
    public static final int EFECTO_NADA = 0, EFECTO_LIBRE = 1, EFECTO_OCUPADA = 2;

    /** Alguna luz en Redstone con ese efecto. */
    public boolean redstoneCon(int efecto) {
        for (Luz l : luces)
            if (l.redstoneCon(efecto))
                return true;
        return false;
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

    /** Bits de las luces con esa indicacion (bit i = luz i). */
    public int mascara(Indicacion indicacion) {
        int m = 0;
        for (int i = 0; i < luces.size(); i++)
            if (luces.get(i).indicacion() == indicacion)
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
            CompoundTag t = new CompoundTag();
            t.putInt("Color", l.color());
            t.putString("Indicacion", l.indicacion().name());
            if (l.enlace() != null)
                t.put("Enlace", escribirPos(l.enlace()));
            if (l.parpadea())
                t.putBoolean("Parpadea", true);
            if (l.retardo() > 0)
                t.putInt("Retardo", l.retardo());
            if (l.efecto() != EFECTO_NADA)
                t.putInt("Efecto", l.efecto());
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
            nuevas.add(new Luz(c.getInt("Color") & 0xFFFFFF,
                    Indicacion.porNombre(c.getString("Indicacion"), Indicacion.SIEMPRE_APAGADA),
                    c.contains("Enlace", Tag.TAG_COMPOUND) ? leerPos(c.getCompound("Enlace")) : null,
                    c.getBoolean("Parpadea"),
                    Math.max(0, Math.min(MAX_RETARDO, c.getInt("Retardo"))),
                    Math.max(0, Math.min(2, c.getInt("Efecto")))));
        }
        if (nuevas.size() >= MIN_LUCES && nuevas.size() <= MAX_LUCES) {
            luces.clear();
            luces.addAll(nuevas);
        }
    }

    /** Las mismas luces sin enlaces (para la configuracion predeterminada del jugador). */
    public void quitarEnlaces() {
        luces.replaceAll(l -> l.conEnlace(null));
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
