package bettertrainsignals.senal;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/**
 * Lo que representa una luz del semaforo: cuando se enciende.
 * Dos luces con la misma indicacion se encienden a la vez.
 */
public enum Indicacion {
    /** Seccion libre y ninguna luz de anuncio de parada encendida. */
    VIA_LIBRE,
    /** Seccion ocupada, reservada o forzada a rojo por redstone. */
    VIA_OCUPADA,
    /** Seccion libre, pero el semaforo enlazado a esta luz esta en via ocupada. */
    ANUNCIO_PARADA,
    /** La luz no se enciende nunca. */
    SIEMPRE_APAGADA;

    public Component nombre() {
        return Component.translatable("bettertrainsignals.indicacion." + name().toLowerCase(Locale.ROOT));
    }

    public static Indicacion porNombre(String nombre, Indicacion porDefecto) {
        for (Indicacion i : values())
            if (i.name().equals(nombre))
                return i;
        return porDefecto;
    }
}
