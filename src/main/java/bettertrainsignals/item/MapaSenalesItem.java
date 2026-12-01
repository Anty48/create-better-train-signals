package bettertrainsignals.item;

import java.util.List;

import bettertrainsignals.red.DatosMapa;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Mapa de senales: clic derecho abre el mapa con todos los semaforos de la dimension (ver PantallaMapa). */
public class MapaSenalesItem extends Item {

    public MapaSenalesItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer jugador)
            DatosMapa.enviar(jugador, true);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext contexto, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.bettertrainsignals.mapa_senales.info").withStyle(ChatFormatting.GRAY));
    }
}
