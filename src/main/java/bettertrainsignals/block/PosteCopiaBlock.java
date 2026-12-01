package bettertrainsignals.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Poste copycat: igual que el poste, pero coge la textura del bloque que se le ponga (ver {@link Copia}). */
public class PosteCopiaBlock extends PosteBlock implements EntityBlock {

    public PosteCopiaBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CopiaBlockEntity(pos, state);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack enManoUso, BlockState state,
                                                                  Level level, BlockPos pos, Player player,
                                                                  InteractionHand hand, BlockHitResult hit) {
        return Copia.aItem(usar(state, level, pos, player, hand, hit));
    }

    protected InteractionResult usar(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                     BlockHitResult hit) {
        return Copia.usar(level, pos, player, hand, hit);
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
