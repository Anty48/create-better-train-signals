package bettertrainsignals.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Medio poste: la mitad de abajo de un poste. Se apila como las losas (otro medio poste encima en el mismo bloque
 * = DOBLE, que es un poste entero); en el copycat cada mitad lleva su material, para alternar colores.
 * Un semaforo puesto encima de un medio poste sencillo baja medio bloque (propiedad MEDIO del semaforo).
 */
public class MedioPosteBlock extends PosteBlock {
    public static final BooleanProperty DOBLE = BooleanProperty.create("doble");

    private static final VoxelShape MASTIL = SemaforoBlock.caja(6, 0, 6, 10, 8, 10);
    private static final VoxelShape CON_BASE = Shapes.or(MASTIL, SemaforoBlock.caja(4, 0, 4, 12, 2, 12));

    public MedioPosteBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(DOBLE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DOBLE);
    }

    public static boolean doble(BlockState state) {
        return state.hasProperty(DOBLE) && state.getValue(DOBLE);
    }

    /** Como las losas: un medio poste en la mano sobre la cara de arriba de otro lo completa. */
    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        if (doble(state) || !context.getItemInHand().is(asItem()))
            return false;
        if (!context.replacingClickedOnBlock())
            return true;
        boolean mitadDeArriba = context.getClickLocation().y - context.getClickedPos().getY() > 0.5;
        return context.getClickedFace() == Direction.UP || mitadDeArriba && context.getClickedFace().getAxis().isHorizontal();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState hay = context.getLevel().getBlockState(context.getClickedPos());
        if (hay.is(this))
            return hay.setValue(DOBLE, true);
        return super.getStateForPlacement(context);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (doble(state))
            return super.getShape(state, level, pos, context);
        return state.getValue(BASE) ? CON_BASE : MASTIL;
    }
}
