package bettertrainsignals.ponder;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.ModBlocks;
import bettertrainsignals.senal.Indicacion;
import net.createmod.ponder.api.registration.IndexExclusionHelper;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/**
 * Escenas de Ponder del mod. Solo se abren desde los "?" de la ventana del semaforo (mantener W): cada una va
 * colgada de un id propio que no es de ningun item, asi el item del semaforo no muestra "manten W".
 */
public class PonderSemaforos implements PonderPlugin {
    /** Ids con los que se abre cada escena (PonderUI.of). La del anuncio de parada va en el bloque de la cima. */
    public static final ResourceLocation ANUNCIO_PARADA = id("semaforo_cima");
    public static final ResourceLocation ANUNCIO_PRECAUCION = id("ponder_anuncio_precaucion");
    public static final ResourceLocation DESVIO_LIBRE = id("ponder_desvio_libre");
    public static final ResourceLocation REDSTONE = id("ponder_redstone");
    public static final ResourceLocation PARPADEO = id("ponder_parpadeo");
    public static final ResourceLocation RETARDO = id("ponder_retardo");

    private static ResourceLocation id(String ruta) {
        return ResourceLocation.fromNamespaceAndPath(BetterTrainSignals.MOD_ID, ruta);
    }

    /** Escena que explica esa indicacion, o null si no tiene. */
    public static ResourceLocation escenaDe(Indicacion indicacion) {
        return switch (indicacion) {
            case ANUNCIO_PARADA -> ANUNCIO_PARADA;
            case ANUNCIO_PRECAUCION -> ANUNCIO_PRECAUCION;
            case OCUPADA_DESVIO_LIBRE -> DESVIO_LIBRE;
            case REDSTONE -> REDSTONE;
            default -> null;
        };
    }

    @Override
    public String getModId() {
        return BetterTrainSignals.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(ANUNCIO_PARADA).addStoryBoard("anuncio_parada", EscenasPonder::anuncioParada);
        helper.forComponents(ANUNCIO_PRECAUCION).addStoryBoard("tres_semaforos", EscenasPonder::anuncioPrecaucion);
        helper.forComponents(DESVIO_LIBRE).addStoryBoard("desvio", EscenasPonder::desvioLibre);
        helper.forComponents(REDSTONE).addStoryBoard("anuncio_parada", EscenasPonder::redstone);
        helper.forComponents(PARPADEO).addStoryBoard("anuncio_parada", EscenasPonder::parpadeo);
        helper.forComponents(RETARDO).addStoryBoard("anuncio_parada", EscenasPonder::retardo);
    }

    @Override
    public void indexExclusions(IndexExclusionHelper helper) {
        helper.exclude(ModBlocks.CIMA.get());
    }
}
