package bettertrainsignals.senal;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Personalizacion de una cabeza: estilo (que modelo de pais usa), focos de arriba abajo y si muestra ambar.
 * Se guarda en el block entity y es lo que editara la futura ventana de personalizacion.
 */
public class ConfigCabeza {

    /**
     * Un foco: en que hueco de la cabeza esta (0 = arriba), de que color se pinta y con que aspecto se enciende.
     * Varios focos pueden compartir hueco: asi se hace una lente que cambia de color (Italia, Ks LED).
     */
    public record Foco(int posicion, ColorFoco color, Aspecto enciendeCon) {}

    /** Id del estilo (familia de senal del catalogo). Mientras no haya modelos solo existe "generico". */
    public String estilo = "generico";

    /** Focos de arriba abajo. Por defecto: verde, ambar, rojo. */
    public final List<Foco> focos = new ArrayList<>(List.of(
            new Foco(0, ColorFoco.VERDE, Aspecto.VERDE),
            new Foco(1, ColorFoco.AMBAR, Aspecto.AMBAR),
            new Foco(2, ColorFoco.ROJO, Aspecto.ROJO)));

    /** Sin ambar la cabeza se comporta como la senal de Create: solo rojo o verde. */
    public boolean usarAmbar = true;

    /** El aspecto que se ve de verdad: sin ambar (o sin foco que lo muestre) el ambar se queda en verde. */
    public Aspecto aspectoVisible(Aspecto calculado) {
        if (calculado == Aspecto.AMBAR && (!usarAmbar || focos.stream().noneMatch(f -> f.enciendeCon() == Aspecto.AMBAR)))
            return Aspecto.VERDE;
        return calculado;
    }

    public CompoundTag guardar() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Estilo", estilo);
        tag.putBoolean("Ambar", usarAmbar);
        ListTag lista = new ListTag();
        for (Foco f : focos) {
            CompoundTag t = new CompoundTag();
            t.putInt("Pos", f.posicion());
            t.putString("Color", f.color().name());
            t.putString("Aspecto", f.enciendeCon().name());
            lista.add(t);
        }
        tag.put("Focos", lista);
        return tag;
    }

    public void cargar(CompoundTag tag) {
        if (tag.contains("Estilo"))
            estilo = tag.getString("Estilo");
        if (tag.contains("Ambar"))
            usarAmbar = tag.getBoolean("Ambar");
        if (tag.contains("Focos", Tag.TAG_LIST)) {
            focos.clear();
            for (Tag t : tag.getList("Focos", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                Aspecto a;
                try {
                    a = Aspecto.valueOf(c.getString("Aspecto"));
                } catch (IllegalArgumentException e) {
                    a = Aspecto.ROJO;
                }
                focos.add(new Foco(c.getInt("Pos"), ColorFoco.porNombre(c.getString("Color"), ColorFoco.ROJO), a));
            }
        }
    }
}
