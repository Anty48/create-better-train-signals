package bettertrainsignals.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Giro de 45 grados: los bloques con FACING y DIAGONAL miran a FACING girado 45 grados en sentido horario (visto
 * desde arriba) si DIAGONAL es true. Asi hay 8 orientaciones, como los carteles: se escoge al colocar el bloque,
 * segun hacia donde mira el jugador. El modelo diagonal es el mismo con una rotacion de 45 grados (ver
 * tools/generar_recursos.py) y los renderers giran 45 grados mas.
 */
public final class Diagonal {
    public static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");

    private Diagonal() {}

    /** Si el jugador mira en diagonal (mas cerca de 45 grados que de una direccion recta). */
    public static boolean mirada(BlockPlaceContext context) {
        return Math.floorMod(Math.round((context.getRotation() + 180) / 45f), 8) % 2 == 1;
    }

    /** FACING y DIAGONAL para que el bloque mire hacia el jugador (la mas cercana de las 8 orientaciones). */
    public static BlockState colocar(BlockState estado, BlockPlaceContext context, DirectionProperty facing) {
        int i = Math.floorMod(Math.round((context.getRotation() + 180) / 45f), 8);
        boolean diagonal = i % 2 == 1;
        Direction cara = Direction.fromYRot((diagonal ? i - 1 : i) * 45);
        return estado.setValue(facing, cara).setValue(DIAGONAL, diagonal);
    }

    /** Espejo: una diagonal reflejada sigue siendo diagonal, pero desde la direccion de su izquierda. */
    public static BlockState espejo(BlockState estado, Mirror mirror, DirectionProperty facing) {
        Direction cara = mirror.mirror(estado.getValue(facing));
        if (estado.getValue(DIAGONAL))
            cara = cara.getCounterClockWise();
        return estado.setValue(facing, cara);
    }

    /** Angulo (yaw de Minecraft) hacia el que mira: el de FACING y 45 grados mas si es diagonal. */
    public static float yaw(BlockState estado, DirectionProperty facing) {
        float y = estado.getValue(facing).toYRot();
        return estado.hasProperty(DIAGONAL) && estado.getValue(DIAGONAL) ? y + 45 : y;
    }

    public static boolean es(BlockState estado) {
        return estado.hasProperty(DIAGONAL) && estado.getValue(DIAGONAL);
    }
}
