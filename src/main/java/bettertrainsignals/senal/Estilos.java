package bettertrainsignals.senal;

import java.util.List;
import java.util.Locale;

import net.minecraft.network.chat.Component;

/**
 * Estilos de cada tipo de senal: otros modelos parecidos (sin bloques nuevos), escogidos en la pestana Estilo de la
 * ventana. Cada estilo dice donde va cada foco, en px de Blockbench (x, y del centro del foco, mirando al norte).
 * Las medidas tienen que coincidir con tools/generar_recursos.py (ESTILOS_ALTO / ESTILOS_BAJO), que hace los modelos.
 */
public final class Estilos {
    /** Numero de estilos de cada tipo (propiedad ESTILO del bloque, de 0 a MAX). */
    public static final int CUANTOS = 6;
    /** Estilos de la baja que salen en la lista (el ultimo es la de posicion al reves: se escoge con el lado). */
    public static final int BAJO_EN_LISTA = 5;
    /** La de posicion con la luz suelta a la izquierda y a la derecha. */
    public static final int POSICION = 2, POSICION_DER = 5;

    /**
     * Semaforo alto: los focos van en columna en x = 8, el primero en y = 22.5 y cada uno {@code paso} px mas abajo
     * (2 a 4 focos).
     */
    public record Alto(String id, float paso) {}

    /** Senal baja: posicion fija de cada foco (su numero de focos es fijo) y las luces que trae. */
    public record Bajo(String id, float[][] focos, List<ConfigSemaforo.Luz> porDefecto) {}

    public static final List<Alto> ALTO = List.of(
            new Alto("estandar", 6),
            new Alto("panel", 6),       // panel negro con borde blanco
            new Alto("caja", 6),        // caja honda con viseras largas
            new Alto("discos", 8),      // un disco con borde blanco por foco
            new Alto("estrecho", 6),    // caja estrecha con viseras cortas
            new Alto("alta_velocidad", 6)); // cilindro central con dos hojas altas a los lados

    private static ConfigSemaforo.Luz luz(int color, Indicacion indicacion) {
        return new ConfigSemaforo.Luz(color, indicacion, null);
    }

    private static final ConfigSemaforo.Luz ROJO = luz(ConfigSemaforo.ROJO, Indicacion.VIA_OCUPADA);
    private static final ConfigSemaforo.Luz VERDE = luz(ConfigSemaforo.VERDE, Indicacion.VIA_LIBRE);
    private static final ConfigSemaforo.Luz AMARILLO = luz(ConfigSemaforo.AMARILLO, Indicacion.ANUNCIO_PARADA);
    private static final ConfigSemaforo.Luz BLANCO = luz(ConfigSemaforo.BLANCO, Indicacion.VIA_LIBRE);
    private static final ConfigSemaforo.Luz BLANCO_APAGADO = luz(ConfigSemaforo.BLANCO, Indicacion.SIEMPRE_APAGADA);

    public static final List<Bajo> BAJO = List.of(
            // 2 cuerpos de 2: rojo y blanco a la izquierda, verde sobre amarillo a la derecha (como ADIF)
            new Bajo("estandar", new float[][] {{4.5f, 13}, {11.5f, 13}, {4.5f, 7}, {11.5f, 7}},
                    List.of(ROJO, VERDE, BLANCO_APAGADO, AMARILLO)),
            // panel pequeno de 2 focos en columna: parada arriba, maniobra abajo
            new Bajo("dos", new float[][] {{8, 12.5f}, {8, 6.5f}}, List.of(ROJO, BLANCO)),
            // cabeza en abanico: 2 focos abajo en horizontal y uno arriba a la izquierda (en diagonal con el de la
            // derecha): rojo + blanco en horizontal es parada, los 2 blancos en diagonal es paso
            new Bajo("posicion", new float[][] {{4.5f, 6.5f}, {11.5f, 6.5f}, {4.5f, 12.5f}},
                    List.of(ROJO, luz(ConfigSemaforo.BLANCO, Indicacion.VIA_OCUPADA), BLANCO)),
            // triangulo sobre un pie corto: rojo arriba y 2 abajo
            new Bajo("triangulo", new float[][] {{8, 12.5f}, {4.5f, 6.5f}, {11.5f, 6.5f}},
                    List.of(ROJO, VERDE, AMARILLO)),
            // caja baja a ras de suelo con 2 focos lado a lado
            new Bajo("caja", new float[][] {{4.5f, 6}, {11.5f, 6}}, List.of(ROJO, VERDE)),
            // la de posicion reflejada: los 2 de abajo cambiados de lado y el suelto arriba a la derecha
            new Bajo("posicion_der", new float[][] {{11.5f, 6.5f}, {4.5f, 6.5f}, {11.5f, 12.5f}},
                    List.of(ROJO, luz(ConfigSemaforo.BLANCO, Indicacion.VIA_OCUPADA), BLANCO)));

    public static Component nombre(boolean baja, int estilo) {
        String id = baja ? BAJO.get(estilo).id() : ALTO.get(estilo).id();
        return Component.translatable("bettertrainsignals.estilo." + (baja ? "bajo." : "alto.") + id.toLowerCase(Locale.ROOT));
    }

    public static int valido(int estilo) {
        return estilo < 0 || estilo >= CUANTOS ? 0 : estilo;
    }

    private Estilos() {}
}
