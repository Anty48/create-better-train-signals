package bettertrainsignals.block;

import com.simibubi.create.AllItems;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Poste con placa copycat: el poste copia la textura de un bloque (ver {@link Copia}); la placa sigue negra. */
public class PostePlacaCopiaBlock extends PostePlacaBlock {

    public PostePlacaCopiaBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult usar(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                     BlockHitResult hit) {
        if (enLaPlaca(state, level, pos, hit)) // en la placa: siempre el editor
            return abrirEditor(level, pos);
        InteractionResult copia = Copia.usar(level, pos, player, hand, hit); // en el poste: material o llave
        if (copia != InteractionResult.PASS || player.getItemInHand(hand).is(AllItems.WRENCH.get()))
            return copia;
        return super.usar(state, level, pos, player, hand, hit);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()))
            Copia.alQuitar(level, pos);
        super.onRemove(state, level, pos, newState, isMoving);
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
