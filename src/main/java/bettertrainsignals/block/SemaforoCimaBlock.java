package bettertrainsignals.block;

import bettertrainsignals.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Parte de arriba del semaforo, invisible: la cabeza mide casi dos bloques y Minecraft solo detecta el raton dentro
 * del bloque donde esta. Este bloque recoge los clics de arriba y se los pasa al semaforo de abajo; si se rompe,
 * se rompe el semaforo, y si el semaforo desaparece, desaparece con el.
 */
public class SemaforoCimaBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ENCENDIDA = SemaforoBlock.ENCENDIDA;

    private static final VoxelShape[] FORMAS = new VoxelShape[4];

    static {
        // placa y viseras de la cabeza (Blockbench: x 3-13, z 2.5-6; el mastil llega a z 10) en este bloque
        VoxelShape norte = SemaforoBlock.caja(3, 0, 2.5, 13, 16, 10);
        for (Direction d : Direction.Plane.HORIZONTAL)
            FORMAS[d.get2DDataValue()] = SemaforoBlock.girar(norte, d);
    }

    public SemaforoCimaBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ENCENDIDA, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ENCENDIDA);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FORMAS[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack enMano, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        BlockPos abajo = pos.below();
        BlockState semaforo = level.getBlockState(abajo);
        if (!(semaforo.getBlock() instanceof SemaforoBlock))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return semaforo.useItemOn(enMano, level, player, hand, hit.withPosition(abajo));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        BlockPos abajo = pos.below();
        BlockState semaforo = level.getBlockState(abajo);
        if (!(semaforo.getBlock() instanceof SemaforoBlock))
            return InteractionResult.PASS;
        return semaforo.useWithoutItem(level, player, hit.withPosition(abajo));
    }

    /** Romper la cima rompe el semaforo (con su drop si no es creativo). */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos abajo = pos.below();
        if (!level.isClientSide && level.getBlockState(abajo).getBlock() instanceof SemaforoBlock)
            level.destroyBlock(abajo, !player.isCreative(), player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Sin semaforo debajo (roto, recogido con la llave...) no pinta nada aqui. */
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !(neighborState.getBlock() instanceof SemaforoBlock))
            return Blocks.AIR.defaultBlockState();
        return state;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModBlocks.SEMAFORO_ITEM.get());
    }
}
