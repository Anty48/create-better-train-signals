package bettertrainsignals.client;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Configuraciones de semaforo guardadas por el jugador (pestana Guardadas de la ventana), en
 * config/bettertrainsignals-configuraciones.json, como la paleta. Cada una sabe si es de la senal baja o del
 * semaforo alto (las luces de una no valen para la otra) y guarda la configuracion en SNBT.
 */
public final class Configuraciones {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public record Guardada(String nombre, boolean baja, CompoundTag config) {}

    private static List<Guardada> todas;

    private static Path fichero() {
        return FMLPaths.CONFIGDIR.get().resolve("bettertrainsignals-configuraciones.json");
    }

    private static List<Guardada> todas() {
        if (todas == null) {
            todas = new ArrayList<>();
            Path f = fichero();
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    for (var e : GSON.fromJson(r, JsonArray.class)) {
                        JsonObject o = e.getAsJsonObject();
                        todas.add(new Guardada(o.get("nombre").getAsString(), o.get("baja").getAsBoolean(),
                                TagParser.parseTag(o.get("config").getAsString())));
                    }
                } catch (Exception ex) {
                    LOG.warn("No se han podido leer las configuraciones guardadas", ex);
                }
            }
        }
        return todas;
    }

    private static void guardar() {
        JsonArray lista = new JsonArray();
        for (Guardada g : todas()) {
            JsonObject o = new JsonObject();
            o.addProperty("nombre", g.nombre());
            o.addProperty("baja", g.baja());
            o.addProperty("config", g.config().toString());
            lista.add(o);
        }
        try (Writer w = Files.newBufferedWriter(fichero(), StandardCharsets.UTF_8)) {
            GSON.toJson(lista, w);
        } catch (Exception ex) {
            LOG.warn("No se han podido guardar las configuraciones", ex);
        }
    }

    /** Las de ese tipo de senal, la ultima guardada primero. */
    public static List<Guardada> de(boolean baja) {
        List<Guardada> out = new ArrayList<>();
        for (int i = todas().size() - 1; i >= 0; i--)
            if (todas().get(i).baja() == baja)
                out.add(todas().get(i));
        return out;
    }

    public static void anadir(String nombre, boolean baja, CompoundTag config) {
        todas().add(new Guardada(nombre, baja, config));
        guardar();
    }

    public static void renombrar(Guardada g, String nombre) {
        int i = todas().indexOf(g);
        if (i >= 0) {
            todas().set(i, new Guardada(nombre, g.baja(), g.config()));
            guardar();
        }
    }

    public static void quitar(Guardada g) {
        todas().remove(g);
        guardar();
    }

    private Configuraciones() {}
}
