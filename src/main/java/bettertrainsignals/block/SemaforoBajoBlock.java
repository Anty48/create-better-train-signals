package bettertrainsignals.block;

import java.util.List;

import bettertrainsignals.senal.ConfigSemaforo;
import bettertrainsignals.senal.Estilos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Senal baja espanola (ADIF), la de los desvios y salidas de vias secundarias: 2 cuerpos negros de 2 focos,
 * lado a lado, sobre un dado de hormigon con la placa del numero. Cabe en un bloque (sin cima) y siempre tiene
 * 4 luces; por lo demas es igual que el semaforo alto (misma senal de Create, misma ventana).
 * El modelo lo genera tools/generar_recursos.py (modelos_bajo) con las mismas medidas que hay aqui.
 */
public class SemaforoBajoBlock extends SemaforoBlock {
    /** Centro de la primera luz del semaforo alto (la de los modelos foco_*.json). */
    private static final float REF_X = 8, REF_Y = 22.5f;

    private static final VoxelShape[] FORMAS = new VoxelShape[4];

    static {
        // una forma generica para todos los estilos: la base y una caja que cubre la cabeza
        VoxelShape norte = Shapes.or(
                Block.box(1, 0, 3, 15, 3, 12.5),
                Block.box(1, 3, 2, 15, 16, 10.5));
        for (Direction d : Direction.Plane.HORIZONTAL)
            FORMAS[d.get2DDataValue()] = girar(norte, d);
    }

    public SemaforoBajoBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LUCES, 4));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return bajada(state, forma(FORMAS, state));
    }

    @Override
    public boolean llevaCima() {
        return false;
    }

    @Override
    public int lucesFijas(int estilo) {
        return Estilos.BAJO.get(Estilos.valido(estilo)).focos().length;
    }

    @Override
    public List<ConfigSemaforo.Luz> lucesPorDefecto(int estilo) {
        return Estilos.BAJO.get(Estilos.valido(estilo)).porDefecto();
    }

    @Override
    public float escalaModelo() {
        return 1;
    }

    @Override
    public float[] desplazamientoLuz(int estilo, int i) {
        float[][] focos = Estilos.BAJO.get(Estilos.valido(estilo)).focos();
        float[] f = focos[Math.min(i, focos.length - 1)];
        return new float[] {f[0] - REF_X, f[1] - REF_Y};
    }

    @Override
    public String claveDefecto() {
        return "semaforo_bajo_defecto";
    }
}
