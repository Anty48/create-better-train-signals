package bettertrainsignals.block;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Soporte del semaforo (mastil, mensula de pared, base de senal baja). Solo decorativo:
 * tipo y color van en el blockstate para que cada combinacion sea un modelo JSON normal.
 */
public class SoporteBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Tipo> TIPO = EnumProperty.create("tipo", Tipo.class);
    public static final EnumProperty<Color> COLOR = EnumProperty.create("color", Color.class);

    /** Tipos de soporte. Provisional: se ajusta cuando lleguen los modelos. */
    public enum Tipo implements StringRepresentable {
        MASTIL_REDONDO, MASTIL_CELOSIA, MASTIL_PERFIL, MENSULA_PARED, BASE_SUELO;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Acabados de pintura. Provisional: se ajusta cuando lleguen los modelos. */
    public enum Color implements StringRepresentable {
        GRIS, NEGRO, BLANCO, BLANCO_ROJO, VERDE_OSCURO;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public SoporteBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, net.minecraft.core.Direction.NORTH)
                .setValue(TIPO, Tipo.MASTIL_REDONDO)
                .setValue(COLOR, Color.GRIS));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TIPO, COLOR);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
