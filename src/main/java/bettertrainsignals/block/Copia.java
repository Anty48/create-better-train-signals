package bettertrainsignals.block;

import com.simibubi.create.AllItems;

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

/**
 * Como los copycats de Create: clic derecho con un bloque en la mano le pone su textura (y se gasta uno),
 * con la llave inglesa se quita (y se devuelve). Al romperlo tambien se devuelve el bloque.
 */
final class Copia {

    /**
     * Port 1.21: el clic con un objeto en la mano pasa por useItemOn. PASS (como antes: que se use el objeto, p.ej.
     * colocar el bloque) es SKIP_DEFAULT_BLOCK_INTERACTION; lo demas, lo mismo.
     */
    public static net.minecraft.world.ItemInteractionResult aItem(InteractionResult r) {
        return switch (r) {
            case PASS -> net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            case FAIL -> net.minecraft.world.ItemInteractionResult.FAIL;
            case SUCCESS, SUCCESS_NO_ITEM_USED -> net.minecraft.world.ItemInteractionResult.SUCCESS;
            case CONSUME -> net.minecraft.world.ItemInteractionResult.CONSUME;
            case CONSUME_PARTIAL -> net.minecraft.world.ItemInteractionResult.CONSUME_PARTIAL;
        };
    }

    /** El bloque de material para el clic central (en un medio poste doble, el de la mitad apuntada). */
    static ItemStack clon(BlockState state, net.minecraft.world.phys.HitResult target,
                          net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        BlockState material = null;
        if (level.getBlockEntity(pos) instanceof CopiaBlockEntity be) {
            boolean arriba = MedioPosteBlock.doble(state) && target != null
                    && target.getLocation().y - pos.getY() >= 0.5;
            material = be.getMaterial(arriba);
        } else if (level.getBlockEntity(pos) instanceof SemaforoBlockEntity be) {
            material = be.getMaterialPoste();
        }
        return material == null ? ItemStack.EMPTY : new ItemStack(material.getBlock());
    }

    static InteractionResult usar(Level level, BlockPos pos, Player jugador, InteractionHand mano,
                                  net.minecraft.world.phys.BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CopiaBlockEntity be))
            return InteractionResult.PASS;
        ItemStack enMano = jugador.getItemInHand(mano);
        // en un medio poste doble, cada mitad tiene su material: cuenta la mitad donde se hace clic
        boolean arriba = MedioPosteBlock.doble(be.getBlockState()) && hit.getLocation().y - pos.getY() >= 0.5;

        if (enMano.is(AllItems.WRENCH.get())) {
            BlockState quitado = be.getMaterial(arriba);
            if (quitado == null)
                return InteractionResult.PASS;
            if (!level.isClientSide) {
                devolver(level, pos, jugador, quitado);
                be.setMaterial(arriba, null);
                sonar(level, pos, be.getBlockState());
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // como en Create: solo si aun no tiene material y con bloques enteros (asi encima se pueden poner
        // semaforos y otros bloques con el clic derecho de siempre)
        if (be.getMaterial(arriba) != null || !(enMano.getItem() instanceof BlockItem item)
                || item.getBlock() instanceof PosteBlock)
            return InteractionResult.PASS;
        BlockState material = item.getBlock().defaultBlockState();
        if (!Materiales.copiable(material) || !material.isCollisionShapeFullBlock(level, pos))
            return InteractionResult.PASS;
        if (!level.isClientSide) {
            be.setMaterial(arriba, material);
            if (!jugador.isCreative())
                enMano.shrink(1);
            sonar(level, pos, material);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void alQuitar(Level level, BlockPos pos) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CopiaBlockEntity be)
            for (boolean arriba : new boolean[] {false, true})
                if (be.getMaterial(arriba) != null)
                    Block.popResource(level, pos, new ItemStack(be.getMaterial(arriba).getBlock()));
    }

    private static void devolver(Level level, BlockPos pos, Player jugador, BlockState material) {
        if (!jugador.isCreative() && !jugador.getInventory().add(new ItemStack(material.getBlock())))
            Block.popResource(level, pos, new ItemStack(material.getBlock()));
    }

    private static void sonar(Level level, BlockPos pos, BlockState sonido) {
        var tipo = sonido.getSoundType();
        level.playSound(null, pos, tipo.getPlaceSound(), SoundSource.BLOCKS, (tipo.getVolume() + 1) / 2, tipo.getPitch() * 0.8f);
    }

    private Copia() {}
}
