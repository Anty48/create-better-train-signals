package bettertrainsignals.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Poste del semaforo. Solo el de abajo del todo lleva base: si debajo hay otro poste, la base desaparece.
 */
public class PosteBlock extends Block {
    public static final BooleanProperty BASE = BooleanProperty.create("base");

    /** Mastil y base del modelo de Blockbench, 1.2 veces mas anchos (como el modelo). */
    private static final VoxelShape MASTIL = SemaforoBlock.caja(6, 0, 6, 10, 16, 10);
    private static final VoxelShape CON_BASE = Shapes.or(MASTIL, SemaforoBlock.caja(4, 0, 4, 12, 2, 12));

    public PosteBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BASE, true).setValue(Diagonal.DIAGONAL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BASE, Diagonal.DIAGONAL); // en diagonal: girado 45 grados (segun la mirada al colocarlo)
    }

    private static boolean llevaBase(BlockState debajo) {
        return !(debajo.getBlock() instanceof PosteBlock);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BASE, llevaBase(context.getLevel().getBlockState(context.getClickedPos().below())))
                .setValue(Diagonal.DIAGONAL, Diagonal.mirada(context));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN)
            return state.setValue(BASE, llevaBase(neighborState));
        return state;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(BASE) ? CON_BASE : MASTIL;
    }
}
