package bettertrainsignals.senal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Todos los semaforos del mundo (solo servidor): nombre, posicion y frontera de Create de cada uno.
 * Sirve para numerar los nombres por defecto (Signal #n), para el buscador de la ventana y para saber
 * si un semaforo enlazado esta en via ocupada aunque su chunk no este cargado. Tambien guarda un resumen de cada
 * uno (orientacion, luces, estado, a quien anuncia) para el mapa de senales, que tambien ve los descargados.
 */
public class RegistroSemaforos extends SavedData {
    private static final String ID = "bettertrainsignals_semaforos";

    /** Frontera = SignalBoundary de Create; lado = cual de sus dos sentidos es el de este semaforo. */
    public record Entrada(ResourceKey<Level> dimension, BlockPos pos, String nombre, UUID frontera, boolean lado) {}

    private int siguienteNumero = 1;
    private final Map<String, Entrada> entradas = new HashMap<>();
    private final Map<String, CompoundTag> resumenes = new HashMap<>();

    public static RegistroSemaforos de(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(RegistroSemaforos::new, RegistroSemaforos::cargar, null), ID);
    }

    private static String clave(ResourceKey<Level> dimension, BlockPos pos) {
        return dimension.location() + "|" + pos.asLong();
    }

    public String nombreNuevo() {
        setDirty();
        return "Signal #" + siguienteNumero++;
    }

    public void poner(Entrada e) {
        Entrada antes = entradas.put(clave(e.dimension(), e.pos()), e);
        if (!Objects.equals(antes, e))
            setDirty();
    }

    public void quitar(ResourceKey<Level> dimension, BlockPos pos) {
        resumenes.remove(clave(dimension, pos));
        if (entradas.remove(clave(dimension, pos)) != null)
            setDirty();
    }

    /** Resumen para el mapa (ver SemaforoBlockEntity#resumen). */
    public void ponerResumen(ResourceKey<Level> dimension, BlockPos pos, CompoundTag resumen) {
        CompoundTag antes = resumenes.put(clave(dimension, pos), resumen);
        if (!resumen.equals(antes))
            setDirty();
    }

    public CompoundTag resumen(ResourceKey<Level> dimension, BlockPos pos) {
        return resumenes.get(clave(dimension, pos));
    }

    public Entrada get(ResourceKey<Level> dimension, BlockPos pos) {
        return entradas.get(clave(dimension, pos));
    }

    public List<Entrada> deDimension(ResourceKey<Level> dimension) {
        List<Entrada> lista = new ArrayList<>();
        for (Entrada e : entradas.values())
            if (e.dimension().equals(dimension))
                lista.add(e);
        return lista;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registros) {
        tag.putInt("Siguiente", siguienteNumero);
        ListTag lista = new ListTag();
        for (Entrada e : entradas.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", e.dimension().location().toString());
            t.put("Pos", ConfigSemaforo.escribirPos(e.pos()));
            t.putString("Nombre", e.nombre());
            if (e.frontera() != null)
                t.putUUID("Frontera", e.frontera());
            t.putBoolean("Lado", e.lado());
            CompoundTag resumen = resumenes.get(clave(e.dimension(), e.pos()));
            if (resumen != null)
                t.put("Resumen", resumen);
            lista.add(t);
        }
        tag.put("Semaforos", lista);
        return tag;
    }

    private static RegistroSemaforos cargar(CompoundTag tag, HolderLookup.Provider registros) {
        RegistroSemaforos r = new RegistroSemaforos();
        r.siguienteNumero = Math.max(1, tag.getInt("Siguiente"));
        for (Tag t : tag.getList("Semaforos", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("Dim"));
            if (dim == null)
                continue;
            Entrada e = new Entrada(ResourceKey.create(Registries.DIMENSION, dim), ConfigSemaforo.leerPos(c.getCompound("Pos")),
                    c.getString("Nombre"), c.hasUUID("Frontera") ? c.getUUID("Frontera") : null, c.getBoolean("Lado"));
            r.entradas.put(clave(e.dimension(), e.pos()), e);
            if (c.contains("Resumen", Tag.TAG_COMPOUND))
                r.resumenes.put(clave(e.dimension(), e.pos()), c.getCompound("Resumen"));
        }
        return r;
    }
}
