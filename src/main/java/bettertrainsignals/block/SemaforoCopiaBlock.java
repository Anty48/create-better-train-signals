package bettertrainsignals.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Semaforo basico copycat: igual que el semaforo basico, pero su mastil (la parte de poste de la cabeza) copia la
 * textura de un bloque, como los copycats de Create. Clic derecho con un bloque entero en la mano mientras no tiene
 * material (se gasta uno); agachado con la mano vacia se quita y se devuelve. La llave sigue siendo la de Create
 * (tipo de senal) y el clic derecho normal abre la ventana.
 */
public class SemaforoCopiaBlock extends SemaforoBlock {

    public SemaforoCopiaBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack enManoUso, BlockState state, Level level,
                                                                  BlockPos pos, Player player, InteractionHand hand,
                                                                  BlockHitResult hit) {
        InteractionResult r = material(state, level, pos, player, hand, hit);
        return r == null ? super.useItemOn(enManoUso, state, level, pos, player, hand, hit) : Copia.aItem(r);
    }

    /** Poner o quitar el material del mastil; null si no toca (entonces hace lo del semaforo). */
    private InteractionResult material(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                       BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SemaforoBlockEntity be))
            return null;
        ItemStack enMano = player.getItemInHand(hand);

        if (be.getMaterialPoste() == null && enMano.getItem() instanceof BlockItem item
                && !(item.getBlock() instanceof SemaforoBlock) && !(item.getBlock() instanceof PosteBlock)) {
            BlockState material = item.getBlock().defaultBlockState();
            if (!Materiales.copiable(material) || !material.isCollisionShapeFullBlock(level, pos))
                return InteractionResult.PASS;
            if (!level.isClientSide) {
                be.setMaterialPoste(material);
                if (!player.isCreative())
                    enMano.shrink(1);
                sonar(level, pos, material);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (be.getMaterialPoste() != null && player.isShiftKeyDown() && enMano.isEmpty()) {
            if (!level.isClientSide) {
                BlockState material = be.getMaterialPoste();
                if (!player.isCreative() && !player.getInventory().add(new ItemStack(material.getBlock())))
                    Block.popResource(level, pos, new ItemStack(material.getBlock()));
                be.setMaterialPoste(null);
                sonar(level, pos, material);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return null;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide && !state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof SemaforoBlockEntity be && be.getMaterialPoste() != null)
            Block.popResource(level, pos, new ItemStack(be.getMaterialPoste().getBlock()));
        super.onRemove(state, level, pos, newState, isMoving);
    }

    private static void sonar(Level level, BlockPos pos, BlockState sonido) {
        var tipo = sonido.getSoundType();
        level.playSound(null, pos, tipo.getPlaceSound(), SoundSource.BLOCKS, (tipo.getVolume() + 1) / 2, tipo.getPitch() * 0.8f);
    }

    /** Clic central (pick block): el bloque que tiene puesto, si tiene; si no, el copycat. */
    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target,
                                                                net.minecraft.world.level.LevelReader level, BlockPos pos,
                                                                Player player) {
        net.minecraft.world.item.ItemStack material = Copia.clon(state, target, level, pos);
        return material.isEmpty() ? super.getCloneItemStack(state, target, level, pos, player) : material;
    }
}
