package bettertrainsignals.senal;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Lo que se escoge en la ventana del semaforo: las luces de arriba abajo, cada una con su color, su indicacion
 * y, si es de anuncio de parada, el semaforo que anuncia (null = el siguiente mas cercano en el sentido de la marcha).
 */
public class ConfigSemaforo {
    public static final int MIN_LUCES = 2;
    public static final int MAX_LUCES = 4;

    public static final int VERDE = 0x19E36A;
    public static final int ROJO = 0xFF2A1F;
    public static final int AMARILLO = 0xFFC400;
    public static final int BLANCO = 0xF2F4FF;
    public static final int AZUL = 0x3A7BFF;

    /** @param enlace semaforo anunciado (misma dimension); solo cuenta en las de anuncio de parada. Null: el automatico. */
    public record Luz(int color, Indicacion indicacion, BlockPos enlace) {}

    public final List<Luz> luces = new ArrayList<>(lucesPorDefecto());

    /** Verde arriba via libre, rojo en medio via ocupada, amarillo abajo anuncio de parada. */
    public static List<Luz> lucesPorDefecto() {
        return List.of(
                new Luz(VERDE, Indicacion.VIA_LIBRE, null),
                new Luz(ROJO, Indicacion.VIA_OCUPADA, null),
                new Luz(AMARILLO, Indicacion.ANUNCIO_PARADA, null));
    }

    /** Bits de las luces con esa indicacion (bit i = luz i). */
    public int mascara(Indicacion indicacion) {
        int m = 0;
        for (int i = 0; i < luces.size(); i++)
            if (luces.get(i).indicacion() == indicacion)
                m |= 1 << i;
        return m;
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
            lista.add(t);
        }
        tag.put("Luces", lista);
        return tag;
    }

    /** Solo cambia lo que viene en la etiqueta (una etiqueta vacia deja la configuracion como esta). */
    public void cargar(CompoundTag tag) {
        if (!tag.contains("Luces", Tag.TAG_LIST))
            return;
        List<Luz> nuevas = new ArrayList<>();
        for (Tag t : tag.getList("Luces", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            nuevas.add(new Luz(c.getInt("Color") & 0xFFFFFF,
                    Indicacion.porNombre(c.getString("Indicacion"), Indicacion.SIEMPRE_APAGADA),
                    c.contains("Enlace", Tag.TAG_COMPOUND) ? leerPos(c.getCompound("Enlace")) : null));
        }
        if (nuevas.size() >= MIN_LUCES && nuevas.size() <= MAX_LUCES) {
            luces.clear();
            luces.addAll(nuevas);
        }
    }

    /** Las mismas luces sin enlaces (para la configuracion predeterminada del jugador). */
    public void quitarEnlaces() {
        luces.replaceAll(l -> new Luz(l.color(), l.indicacion(), null));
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
