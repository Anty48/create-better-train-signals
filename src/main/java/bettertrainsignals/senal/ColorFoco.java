package bettertrainsignals.senal;

/**
 * Color con el que se pinta un foco encendido. Es solo estetico: lo que decide cuando se enciende
 * es el {@link Aspecto} asignado al foco (p. ej. un foco BLANCO puede hacer de verde en una senal baja).
 */
public enum ColorFoco {
    ROJO(0xFF2A1F),
    AMBAR(0xFFB000),
    VERDE(0x19E36A),
    BLANCO(0xF2F4FF),
    VIOLETA(0xB040FF),
    AZUL(0x3A7BFF);

    public final int rgb;

    ColorFoco(int rgb) {
        this.rgb = rgb;
    }

    public static ColorFoco porNombre(String nombre, ColorFoco porDefecto) {
        for (ColorFoco c : values())
            if (c.name().equalsIgnoreCase(nombre))
                return c;
        return porDefecto;
    }
}
