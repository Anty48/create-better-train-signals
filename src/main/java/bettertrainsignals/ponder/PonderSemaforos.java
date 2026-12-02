package bettertrainsignals.ponder;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.ModBlocks;
import bettertrainsignals.senal.Indicacion;
import net.createmod.ponder.api.registration.IndexExclusionHelper;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/**
 * Escenas de Ponder del mod. Solo se abren desde los "?" de la ventana del semaforo (mantener W), cada una sola
 * (ver {@link PantallaPonder}). Todas cuelgan del bloque de la cima: es un bloque de verdad (Ponder saca de el el
 * icono de la ventana; con un id inventado, en 1.21 revienta) pero no tiene item, asi que ningun item muestra
 * "manten W".
 */
public class PonderSemaforos implements PonderPlugin {
    /** Componente del que cuelgan todas las escenas: el bloque de la cima (sin item). */
    public static final ResourceLocation COMPONENTE = id("semaforo_cima");
    /** Cada escena, por su id (el de scene.title en EscenasPonder). */
    public static final ResourceLocation ANUNCIO_PARADA = id("anuncio_parada");
    public static final ResourceLocation ANUNCIO_PRECAUCION = id("anuncio_precaucion");
    public static final ResourceLocation DESVIO_LIBRE = id("desvio_libre");
    public static final ResourceLocation REDSTONE = id("redstone");
    public static final ResourceLocation PARPADEO = id("parpadeo");
    public static final ResourceLocation RETARDO = id("retardo");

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
        helper.forComponents(COMPONENTE)
                .addStoryBoard("anuncio_parada", EscenasPonder::anuncioParada)
                .addStoryBoard("tres_semaforos", EscenasPonder::anuncioPrecaucion)
                .addStoryBoard("desvio", EscenasPonder::desvioLibre)
                .addStoryBoard("anuncio_parada", EscenasPonder::redstone)
                .addStoryBoard("anuncio_parada", EscenasPonder::parpadeo)
                .addStoryBoard("anuncio_parada", EscenasPonder::retardo);
    }

    @Override
    public void indexExclusions(IndexExclusionHelper helper) {
        helper.exclude(ModBlocks.CIMA.get());
    }
}
