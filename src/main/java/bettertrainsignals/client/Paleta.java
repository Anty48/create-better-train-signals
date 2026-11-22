package bettertrainsignals.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import bettertrainsignals.senal.ConfigSemaforo;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Colores de la paleta de la ventana: los 5 basicos (fijos) y los que anade el jugador con el boton +.
 * Es del jugador, no del semaforo: se guarda en config/bettertrainsignals-paleta.json.
 */
public final class Paleta {
    public static final int MAXIMO = 25;
    public static final int[] BASICOS = {
            ConfigSemaforo.ROJO, ConfigSemaforo.AMARILLO, ConfigSemaforo.VERDE, ConfigSemaforo.BLANCO, ConfigSemaforo.AZUL};

    private static List<Integer> propios;

    private static Path fichero() {
        return FMLPaths.CONFIGDIR.get().resolve("bettertrainsignals-paleta.json");
    }

    private static List<Integer> propios() {
        if (propios == null) {
            propios = new ArrayList<>();
            try {
                Path f = fichero();
                if (Files.exists(f)) {
                    JsonArray lista = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonArray();
                    for (JsonElement e : lista)
                        if (propios.size() < MAXIMO - BASICOS.length)
                            propios.add(Integer.parseInt(e.getAsString().replace("#", ""), 16) & 0xFFFFFF);
                }
            } catch (Exception e) {
                propios.clear(); // fichero roto: se empieza de cero
            }
        }
        return propios;
    }

    private static void guardar() {
        JsonArray lista = new JsonArray();
        for (int c : propios())
            lista.add(String.format("#%06X", c));
        try {
            Files.writeString(fichero(), lista.toString(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // sin permisos de escritura: la paleta solo dura esta sesion
        }
    }

    /** Basicos primero y despues los propios, en el orden en que se anadieron. */
    public static List<Integer> colores() {
        List<Integer> todos = new ArrayList<>();
        for (int c : BASICOS)
            todos.add(c);
        todos.addAll(propios());
        return todos;
    }

    public static boolean llena() {
        return BASICOS.length + propios().size() >= MAXIMO;
    }

    /** Los basicos no se pueden quitar. */
    public static boolean sePuedeQuitar(int indice) {
        return indice >= BASICOS.length;
    }

    public static void anadir(int color) {
        color &= 0xFFFFFF;
        if (llena() || colores().contains(color))
            return;
        propios().add(color);
        guardar();
    }

    public static void quitar(int indice) {
        int i = indice - BASICOS.length;
        if (i >= 0 && i < propios().size()) {
            propios().remove(i);
            guardar();
        }
    }

    private Paleta() {}
}
