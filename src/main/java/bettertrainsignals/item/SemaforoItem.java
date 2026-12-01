package bettertrainsignals.item;

import java.util.List;

import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.track.TrackTargetingBlockItem;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Item de los semaforos: se coloca como la senal de Create y lleva una linea de ayuda. */
public class SemaforoItem extends TrackTargetingBlockItem {

    public SemaforoItem(Block block, Properties properties) {
        super(block, properties, EdgePointType.SIGNAL);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext contexto, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, contexto, tooltip, flag);
        tooltip.add(Component.translatable("bettertrainsignals.item.semaforo.info").withStyle(ChatFormatting.GRAY));
    }
}
