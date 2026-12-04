package bettertrainsignals.block;

import java.util.List;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.trains.signal.SignalBlock;
import com.simibubi.create.content.trains.signal.SignalBlockEntity;

import bettertrainsignals.ModBlocks;
import bettertrainsignals.red.AbrirVentana;
import bettertrainsignals.red.GuardarDefecto;
import bettertrainsignals.senal.ConfigSemaforo;
import bettertrainsignals.senal.Estilos;
import bettertrainsignals.senal.Indicacion;
import bettertrainsignals.senal.RegistroSemaforos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Semaforo basico espanol. Hereda la senal de Create entera (enlace a la via, tipo entrada/cruce con la llave,
 * rojo forzado por redstone, salida para comparador); le anadimos orientacion, numero de luces y la ventana.
 * Las senales de otra forma (la baja, {@link SemaforoBajoBlock}) heredan de esta y cambian los metodos de forma.
 */
public class SemaforoBlock extends SignalBlock {
    /** Hacia donde miran las luces (hacia el tren que llega). */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Numero de luces: cambia el modelo (la placa es mas o menos alta). */
    public static final IntegerProperty LUCES = IntegerProperty.create("luces", 2, 4);
    /** Alguna luz encendida: el bloque da luz. */
    public static final BooleanProperty ENCENDIDA = BooleanProperty.create("encendida");
    /** Estilo del modelo (ver {@link Estilos}). */
    public static final IntegerProperty ESTILO = IntegerProperty.create("estilo", 0, Estilos.CUANTOS - 1);
    /** Encima de un medio poste: todo el semaforo (modelo, luces y forma) baja medio bloque. */
    public static final BooleanProperty MEDIO = BooleanProperty.create("medio");
    /** Viseras del semaforo alto: 0 cortas, 1 normales, 2 largas. */
    public static final IntegerProperty VISERA = IntegerProperty.create("visera", 0, 2);

    /** El modelo esta escalado 1.2 desde el centro del bloque (ver tools/generar_recursos.py). */
    public static final double ESCALA = 1.2;
    /** Parte de abajo de la placa en el modelo de Blockbench, segun el numero de luces (2, 3, 4). */
    private static final double[] PLACA_ABAJO = {11.5, 5.5, -0.5};

    /** [luces - 2][direccion 2D]: mastil y placa (lo que cae dentro de este bloque). */
    private static final VoxelShape[][] FORMAS = new VoxelShape[3][4];

    static {
        for (int n = 2; n <= 4; n++) {
            VoxelShape norte = Shapes.or(
                    caja(6, 0, 6, 10, 16, 10),
                    caja(3, Math.max(0, PLACA_ABAJO[n - 2] * ESCALA), 2.5, 13, 16, 6));
            for (Direction d : Direction.Plane.HORIZONTAL)
                FORMAS[n - 2][d.get2DDataValue()] = girar(norte, d);
        }
    }

    /** Caja con X/Z del modelo de Blockbench escaladas (Y ya en pixeles del bloque). */
    static VoxelShape caja(double x0, double y0, double z0, double x1, double y1, double z1) {
        return Block.box(8 + (x0 - 8) * ESCALA, y0, 8 + (z0 - 8) * ESCALA, 8 + (x1 - 8) * ESCALA, y1, 8 + (z1 - 8) * ESCALA);
    }

    public SemaforoBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LUCES, 3).setValue(ENCENDIDA, false)
                .setValue(ESTILO, 0).setValue(MEDIO, false).setValue(VISERA, 1).setValue(Diagonal.DIAGONAL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, LUCES, ENCENDIDA, ESTILO, MEDIO, VISERA, Diagonal.DIAGONAL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState estado = super.getStateForPlacement(context);
        return estado == null ? null : Diagonal.colocar(estado, context, FACING) // 8 orientaciones, como los carteles
                .setValue(MEDIO, sobreMedioPoste(context.getLevel().getBlockState(context.getClickedPos().below())));
    }

    public static boolean sobreMedioPoste(BlockState debajo) {
        return debajo.getBlock() instanceof MedioPosteBlock && !MedioPosteBlock.doble(debajo);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState vecino,
                                  net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos posVecino) {
        BlockState nuevo = super.updateShape(state, direction, vecino, level, pos, posVecino);
        if (direction == Direction.DOWN && nuevo.hasProperty(MEDIO))
            nuevo = nuevo.setValue(MEDIO, sobreMedioPoste(vecino));
        return nuevo;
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
        return bajada(state, forma(FORMAS[state.getValue(LUCES) - 2], state));
    }

    /** La forma segun FACING; en diagonal (no hay cajas giradas 45 grados) la de las dos direcciones de al lado. */
    static VoxelShape forma(VoxelShape[] formas, BlockState state) {
        Direction cara = state.getValue(FACING);
        VoxelShape f = formas[cara.get2DDataValue()];
        return Diagonal.es(state) ? Shapes.or(f, formas[cara.getClockWise().get2DDataValue()]) : f;
    }

    /** La forma, medio bloque mas abajo si esta sobre un medio poste. */
    static VoxelShape bajada(BlockState state, VoxelShape forma) {
        return state.getValue(MEDIO) ? forma.move(0, -0.5, 0) : forma;
    }

    // ------------------------------------------------------------------ lo que cambia segun la forma de la senal

    /** Si lleva el bloque invisible encima (la cabeza sobresale por arriba). */
    public boolean llevaCima() {
        return true;
    }

    /** Numero fijo de luces con ese estilo; 0 = se pueden quitar y anadir (de 2 a 4). */
    public int lucesFijas(int estilo) {
        return 0;
    }

    public List<ConfigSemaforo.Luz> lucesPorDefecto(int estilo) {
        return ConfigSemaforo.lucesPorDefecto();
    }

    /** Escala del modelo respecto a Blockbench (el renderer de las bombillas aplica la misma). */
    public float escalaModelo() {
        return (float) ESCALA;
    }

    /**
     * Donde va la luz i, en px de Blockbench {x, y}, respecto a la primera luz del semaforo alto (la de los
     * modelos de las bombillas, foco_*.json). Aqui las luces van en columna, cada una a la distancia del estilo.
     */
    public float[] desplazamientoLuz(int estilo, int i) {
        return new float[] {0, -Estilos.ALTO.get(Estilos.valido(estilo)).paso() * i};
    }

    /** Cuanto se adelanta la cuarta luz aparte (px de Blockbench, hacia donde mira el semaforo). */
    public static final float ADELANTO_CUARTA = 4;

    /** Semaforo alto de 4 luces con la cuarta aparte: el modelo es el de 3 y la cuarta la pinta el renderer. */
    public boolean cuartaAparte(ConfigSemaforo c) {
        return lucesFijas(c.estilo) == 0 && c.cuartaAparte && c.luces.size() == 4;
    }

    /**
     * Donde va la cuarta luz aparte {x, y, z}, en px de Blockbench respecto a la primera luz (como
     * {@link #desplazamientoLuz}): por debajo de la cabeza de 3 luces, con su placa (de 10 px) a 1.5 px de ella,
     * mas lo que la haya subido o bajado el jugador, y adelantada.
     */
    public float[] posicionCuartaAparte(int estilo, int altura) {
        float paso = Estilos.ALTO.get(Estilos.valido(estilo)).paso();
        return new float[] {0, -(2 * paso + 11.5f) + altura, -ADELANTO_CUARTA};
    }

    /** Clave (en el jugador) de la configuracion guardada como predeterminada para este tipo de senal. */
    public String claveDefecto() {
        return "semaforo_defecto";
    }

    // ------------------------------------------------------------------ redstone

    /**
     * Con alguna funcion Redstone, el semaforo lleva la redstone el mismo (SemaforoBlockEntity#tick): enciende (o
     * apaga) esas luces y, segun su efecto, no hace nada mas, fuerza via libre o fuerza via ocupada (el rojo de Create).
     * La senal le puede llegar por cable o por una frecuencia de Redstone Link de Create.
     */
    public static boolean usaRedstone(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SemaforoBlockEntity be
                && (be.config.tiene(Indicacion.REDSTONE) || be.isBloqueado());
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide && usaRedstone(level, pos)) {
            revisarRedstone(level, pos);
            return;
        }
        super.neighborChanged(state, level, pos, block, from, moving);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (usaRedstone(level, pos)) {
            revisarRedstone(level, pos);
            return;
        }
        super.tick(state, level, pos, random);
    }

    /** Tras cambiar la configuracion (o cada poco, desde el block entity): decide si la redstone lo pone en rojo. */
    public static void revisarRedstone(Level level, BlockPos pos) {
        BlockState estado = level.getBlockState(pos);
        if (!estado.hasProperty(POWERED))
            return;
        boolean rojo;
        if (level.getBlockEntity(pos) instanceof SemaforoBlockEntity b && b.isBloqueado())
            rojo = true; // bloqueo de emergencia
        else if (level.getBlockEntity(pos) instanceof SemaforoBlockEntity be && be.config.tiene(Indicacion.REDSTONE))
            // con funciones de redstone de cable, la redstone de alrededor solo cuenta a traves de ellas; si todas
            // son de frecuencia, la de alrededor sigue poniendolo en rojo como en Create
            rojo = be.redstoneActiva(ConfigSemaforo.EFECTO_OCUPADA)
                    || !be.config.redstoneDeCable() && level.hasNeighborSignal(pos);
        else
            rojo = level.hasNeighborSignal(pos);
        if (estado.getValue(POWERED) != rojo)
            level.setBlock(pos, estado.setValue(POWERED, rojo), 2);
    }

    /** Con la llave de Create se usa la llave; con cualquier otra cosa en la mano, la ventana (useWithoutItem). */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack enMano, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (enMano.is(AllItems.WRENCH.get()))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Clic derecho: abre la ventana. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide)
            return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer jugador && level.getBlockEntity(pos) instanceof SemaforoBlockEntity be)
            AbrirVentana.enviar(jugador, be);
        return InteractionResult.CONSUME;
    }

    /** Al colocarlo se le pone la configuracion que el jugador guardo como predeterminada. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide)
            return;
        ponerCima(level, pos, state);
        if (!(placer instanceof Player jugador))
            return;
        CompoundTag defecto = GuardarDefecto.leer(jugador, claveDefecto());
        if (defecto != null && level.getBlockEntity(pos) instanceof SemaforoBlockEntity be) {
            be.config.cargar(defecto);
            be.config.quitarEnlaces();
            if (lucesFijas(be.config.estilo) > 0)
                be.config.ajustarNumero(lucesFijas(be.config.estilo));
            be.ajustarEstadoLuces();
            be.notifyUpdate();
            revisarRedstone(level, pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level.getServer() != null)
            RegistroSemaforos.de(level.getServer()).quitar(level.dimension(), pos);
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /** La cabeza sobresale por arriba: un bloque invisible encima recibe los clics (si el hueco esta libre). */
    public static void ponerCima(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof SemaforoBlock semaforo) || !semaforo.llevaCima())
            return;
        BlockPos arriba = pos.above();
        BlockState hay = level.getBlockState(arriba);
        BlockState cima = ModBlocks.CIMA.get().defaultBlockState()
                .setValue(SemaforoCimaBlock.FACING, state.getValue(FACING))
                .setValue(SemaforoCimaBlock.ENCENDIDA, state.getValue(ENCENDIDA));
        if (hay.is(ModBlocks.CIMA.get()) ? hay != cima : hay.isAir())
            level.setBlock(arriba, cima, 3);
    }

    /** Cambia si da luz (el bloque y su cima). */
    public static void ponerEncendida(Level level, BlockPos pos, boolean encendida) {
        BlockState estado = level.getBlockState(pos);
        if (estado.hasProperty(ENCENDIDA) && estado.getValue(ENCENDIDA) != encendida)
            level.setBlock(pos, estado.setValue(ENCENDIDA, encendida), 3);
        BlockState cima = level.getBlockState(pos.above());
        if (cima.hasProperty(SemaforoCimaBlock.ENCENDIDA) && cima.getValue(SemaforoCimaBlock.ENCENDIDA) != encendida)
            level.setBlock(pos.above(), cima.setValue(SemaforoCimaBlock.ENCENDIDA, encendida), 3);
    }

    @Override
    public BlockEntityType<? extends SignalBlockEntity> getBlockEntityType() {
        return ModBlocks.SEMAFORO_BE.get();
    }

    /** Gira una forma pensada mirando al norte hacia {@code hacia}. */
    static VoxelShape girar(VoxelShape forma, Direction hacia) {
        VoxelShape[] res = {Shapes.empty()};
        int vueltas = (hacia.get2DDataValue() - Direction.NORTH.get2DDataValue() + 4) % 4;
        forma.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
            double ax = x0, az = z0, bx = x1, bz = z1;
            for (int i = 0; i < vueltas; i++) { // 90 grados en sentido horario visto desde arriba
                double nax = 1 - bz, nbx = 1 - az;
                az = ax;
                bz = bx;
                ax = nax;
                bx = nbx;
            }
            res[0] = Shapes.or(res[0], Shapes.box(ax, y0, az, bx, y1, bz));
        });
        return res[0];
    }
}
