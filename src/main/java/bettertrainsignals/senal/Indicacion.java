package bettertrainsignals.senal;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/**
 * Lo que representa una luz del semaforo: cuando se enciende.
 * Dos luces con la misma indicacion se encienden a la vez. El orden es el del desplegable de la ventana.
 */
public enum Indicacion {
    /** Seccion libre y ninguna luz de anuncio (de parada o de precaucion) encendida. */
    VIA_LIBRE,
    /** Seccion ocupada, reservada o forzada a rojo por redstone. */
    VIA_OCUPADA,
    /** Seccion libre, pero el semaforo enlazado a esta luz esta en via ocupada. */
    ANUNCIO_PARADA,
    /** Seccion libre, pero el semaforo enlazado a esta luz esta en anuncio de parada. */
    ANUNCIO_PRECAUCION,
    /**
     * Amarillo de Create en las senales de cruce (el mismo que usa Steam 'n' Rails): delante hay alguna salida
     * ocupada, pero otra (otro lado de un desvio) esta libre.
     */
    OCUPADA_DESVIO_LIBRE,
    /** Le llega redstone al semaforo o a su poste (entonces la redstone ya no lo pone en rojo). */
    REDSTONE,
    /** La luz no se enciende nunca. */
    SIEMPRE_APAGADA;

    public Component nombre() {
        return Component.translatable("bettertrainsignals.indicacion." + name().toLowerCase(Locale.ROOT));
    }

    /** Las de anuncio se enlazan a otro semaforo (o al siguiente, automatico). */
    public boolean usaEnlace() {
        return this == ANUNCIO_PARADA || this == ANUNCIO_PRECAUCION;
    }

    /** Indicaciones que restringen el paso: mientras una se mantiene encendida por su retardo, no hay via libre. */
    public boolean restrictiva() {
        return this == VIA_OCUPADA || this == ANUNCIO_PARADA || this == ANUNCIO_PRECAUCION || this == OCUPADA_DESVIO_LIBRE;
    }

    public static Indicacion porNombre(String nombre, Indicacion porDefecto) {
        for (Indicacion i : values())
            if (i.name().equals(nombre))
                return i;
        return porDefecto;
    }
}
