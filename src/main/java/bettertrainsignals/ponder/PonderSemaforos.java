package bettertrainsignals.ponder;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.ModBlocks;
import net.createmod.ponder.api.registration.IndexExclusionHelper;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/**
 * Escenas de Ponder del mod. Solo se abren desde el "?" de la ventana del semaforo: van colgadas del bloque
 * invisible de arriba (que no tiene item), asi el item del semaforo no muestra "manten W".
 */
public class PonderSemaforos implements PonderPlugin {
    /** Id con el que se abre la escena del anuncio de parada (PonderUI.of). */
    public static final ResourceLocation ANUNCIO_PARADA = ResourceLocation.fromNamespaceAndPath(BetterTrainSignals.MOD_ID, "semaforo_cima");

    @Override
    public String getModId() {
        return BetterTrainSignals.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(ANUNCIO_PARADA)
                .addStoryBoard("anuncio_parada", EscenasPonder::anuncioParada);
    }

    @Override
    public void indexExclusions(IndexExclusionHelper helper) {
        helper.exclude(ModBlocks.CIMA.get());
    }
}
