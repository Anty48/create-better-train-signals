package bettertrainsignals.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Poste con placa: un poste con una placa negra en la cara que mira al jugador, con hasta 6 simbolos en blanco
 * (el numero de la senal, p.ej. S1-3). Clic derecho con la mano vacia (o con algo que no sea un bloque) abre el
 * editor; con un bloque en la mano se coloca como siempre (asi se puede poner un semaforo encima).
 */
public class PostePlacaBlock extends PosteBlock implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** [altura - MIN_ALTURA][direccion 2D]: la placa a cada altura (puede salirse un poco del bloque). */
    private static final VoxelShape[][] PLACA =
            new VoxelShape[PlacaBlockEntity.MAX_ALTURA - PlacaBlockEntity.MIN_ALTURA + 1][4];

    static {
        for (int a = PlacaBlockEntity.MIN_ALTURA; a <= PlacaBlockEntity.MAX_ALTURA; a++) {
            // la forma no puede salir del bloque (de 0 a 16): lo que sobresale no se puede tocar
            VoxelShape norte = SemaforoBlock.caja(4, Math.max(0, 8 + a), 4.5, 12, Math.min(16, 15 + a), 6);
            for (Direction d : Direction.Plane.HORIZONTAL)
                PLACA[a - PlacaBlockEntity.MIN_ALTURA][d.get2DDataValue()] = SemaforoBlock.girar(norte, d);
        }
    }

    /** Altura de la placa (px respecto a la de siempre) del bloque en esa posicion. */
    static int altura(BlockGetter level, BlockPos pos) {
        return level != null && level.getBlockEntity(pos) instanceof PlacaBlockEntity be ? be.getAltura() : 0;
    }


    public PostePlacaBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(Diagonal.DIAGONAL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING); // DIAGONAL ya lo pone PosteBlock
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return Diagonal.colocar(super.getStateForPlacement(context), context, FACING);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return Diagonal.espejo(state, mirror, FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction cara = state.getValue(FACING);
        VoxelShape[] placas = PLACA[altura(level, pos) - PlacaBlockEntity.MIN_ALTURA];
        VoxelShape placa = placas[cara.get2DDataValue()];
        if (Diagonal.es(state)) // no hay cajas giradas: la de las dos direcciones de al lado
            placa = Shapes.or(placa, placas[cara.getClockWise().get2DDataValue()]);
        return Shapes.or(super.getShape(state, level, pos, context), placa);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlacaBlockEntity(pos, state);
    }

    /** Si el clic cae en la placa (delante del poste, a su altura), mire hacia donde mire el bloque. */
    static boolean enLaPlaca(BlockState state, BlockGetter level, BlockPos pos, BlockHitResult hit) {
        double a = altura(level, pos) / 16.0;
        double yaw = Math.toRadians(Diagonal.yaw(state, FACING));
        var p = hit.getLocation().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        double delante = p.x * -Math.sin(yaw) + p.z * Math.cos(yaw); // hacia donde mira la placa
        return delante > 0.12 && p.y > 7.5 / 16 + a && p.y < 15.5 / 16 + a;
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack enManoUso, BlockState state,
                                                                  Level level, BlockPos pos, Player player,
                                                                  InteractionHand hand, BlockHitResult hit) {
        return Copia.aItem(usar(state, level, pos, player, hand, hit));
    }

    protected InteractionResult usar(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                     BlockHitResult hit) {
        // como el semaforo: el clic derecho edita la placa aunque se lleve un bloque en la mano; solo en la cara de
        // arriba se coloca el bloque (para poner un semaforo encima)
        if (hit.getDirection() == Direction.UP && player.getItemInHand(hand).getItem() instanceof BlockItem)
            return InteractionResult.PASS;
        return abrirEditor(level, pos);
    }

    InteractionResult abrirEditor(Level level, BlockPos pos) {
        if (level.isClientSide && level.getBlockEntity(pos) instanceof PlacaBlockEntity be)
            bettertrainsignals.client.PantallaPlaca.abrir(pos, be.getTexto(), be.getAltura());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
