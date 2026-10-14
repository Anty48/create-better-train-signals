package bettertrainsignals.senal;

/**
 * Lo que muestra la cabeza. Create solo sabe de rojo/verde (y amarillo en las senales de cruce);
 * el AMBAR propio lo calculamos nosotros mirando la siguiente senal (ver {@link LecturaVia}).
 */
public enum Aspecto {
    /** Sin via enlazada o frontera invalida. */
    APAGADO,
    /** Seccion ocupada, forzada por redstone o reservada por otro tren. */
    ROJO,
    /** Seccion libre, pero la senal que la cierra esta en rojo (anuncio de parada). */
    AMBAR,
    /** Seccion libre y la siguiente senal no esta en rojo. */
    VERDE;

    public static Aspecto porIndice(int i) {
        Aspecto[] v = values();
        return i >= 0 && i < v.length ? v[i] : APAGADO;
    }
}
