package bettertrainsignals.client;

import java.util.Map;
import java.util.Set;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.ModBlocks;
import bettertrainsignals.ponder.PonderSemaforos;
import bettertrainsignals.block.SemaforoBlockEntity;
import bettertrainsignals.senal.Baliza;
import bettertrainsignals.senal.ConfigSemaforo;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

public final class ClientSetup {

    public static void registrar(IEventBus bus) {
        bus.addListener(ClientSetup::alRegistrarRenderers);
        bus.addListener(ClientSetup::alRegistrarModelos);
        bus.addListener(ClientSetup::alHornearModelos);
        bus.addListener(ClientSetup::alRegistrarColoresBloque);
        bus.addListener(ClientSetup::alRegistrarColoresItem);
        bus.addListener(ClientSetup::alIniciar);
    }

    private static void alRegistrarRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.SEMAFORO_BE.get(), SemaforoRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.PLACA_BE.get(), PlacaRenderer::new);
    }

    /** Las bombillas y las balizas no son parte de ningun bloque: hay que pedir que se carguen sus modelos. */
    private static void alRegistrarModelos(ModelEvent.RegisterAdditional event) {
        event.register(SemaforoRenderer.NUCLEO);
        event.register(SemaforoRenderer.CRISTAL);
        event.register(SemaforoRenderer.NUCLEO_APAGADO);
        event.register(SemaforoRenderer.CRISTAL_APAGADO);
        event.register(PlacaRenderer.PLACA);
        for (int visera = 0; visera < 3; visera++)
            for (int estilo = 0; estilo < 2; estilo++)
                event.register(SemaforoRenderer.modeloCuarta(estilo, visera));
        for (ResourceLocation metal : Baliza.METALES)
            event.register(SemaforoRenderer.modeloBaliza(Baliza.Tipo.PEQUENA, metal));
        for (ResourceLocation material : Baliza.MATERIALES)
            event.register(SemaforoRenderer.modeloBaliza(Baliza.Tipo.NORMAL, material));
    }

    private static ResourceLocation tex(String ns, String ruta) {
        return ResourceLocation.fromNamespaceAndPath(ns, "block/" + ruta);
    }

    /**
     * Texturas que se cambian por las del material (ver ModeloCopia): en el semaforo copycat, solo el mastil
     * (gray_concrete; sin material, la textura de copycat de Create); en los postes copycat, la de copycat.
     */
    private static final Set<ResourceLocation> MASTIL = Set.of(tex("minecraft", "gray_concrete"),
            tex(BetterTrainSignals.MOD_ID, "senal_gris")); // el mastil y las tapas grises de detras de las luces
    /** Mastil del semaforo copycat sin material: gris liso de copycat (el marco de copycat_base no cabe). */
    private static final ResourceLocation COPYCAT_LISO = tex(BetterTrainSignals.MOD_ID, "copycat_liso");
    /** Postes copycat: textura con el marco de copycat hecho a la medida de cada cara (tools/generar_recursos.py). */
    private static final Set<ResourceLocation> COPYCAT = Set.of(tex(BetterTrainSignals.MOD_ID, "copycat_poste"));

    private static void alHornearModelos(ModelEvent.ModifyBakingResult event) {
        ModeloCopia.vaciarCache();
        for (Map.Entry<ModelResourceLocation, BakedModel> e : event.getModels().entrySet()) {
            ModelResourceLocation mrl = e.getKey();
            if (!mrl.id().getNamespace().equals(BetterTrainSignals.MOD_ID) || mrl.variant().equals("inventory"))
                continue;
            switch (mrl.id().getPath()) {
                case "semaforo_basico_copycat" -> e.setValue(new ModeloCopia(e.getValue(), MASTIL, COPYCAT_LISO));
                case "poste_semaforo_copycat", "medio_poste_semaforo_copycat", "poste_placa_semaforo_copycat" ->
                        e.setValue(new ModeloCopia(e.getValue(), COPYCAT, null));
                default -> {}
            }
        }
    }

    /** Las caras del cuerpo (tintindex 0) se tinen con el color escogido en la ventana. */
    private static void alRegistrarColoresBloque(RegisterColorHandlersEvent.Block event) {
        event.register((estado, level, pos, tinte) -> {
                    if (tinte >= ModeloCopia.TINTE_MATERIAL) // tinte del material copiado (mastil del copycat)
                        return colorMaterial(level, pos, tinte - ModeloCopia.TINTE_MATERIAL);
                    if (tinte != 0 && tinte != 1)
                        return -1;
                    SemaforoBlockEntity be = level != null && pos != null
                            && level.getBlockEntity(pos) instanceof SemaforoBlockEntity s ? s : null;
                    if (tinte == 1)
                        return be != null ? be.config.colorBorde : ConfigSemaforo.COLOR_BORDE;
                    return be != null ? be.config.colorCuerpo : ConfigSemaforo.COLOR_CUERPO;
                },
                ModBlocks.SEMAFORO.get(), ModBlocks.SEMAFORO_BAJO.get(), ModBlocks.SEMAFORO_COPIA.get());
        event.register((estado, level, pos, tinte) -> tinte >= ModeloCopia.TINTE_MATERIAL
                        ? colorMaterial(level, pos, tinte - ModeloCopia.TINTE_MATERIAL) : -1,
                ModBlocks.POSTE_COPIA.get(), ModBlocks.MEDIO_POSTE_COPIA.get(), ModBlocks.POSTE_PLACA_COPIA.get());
    }

    /** Color de un tinte del bloque copiado (hojas, cesped...), como lo pintaria el propio bloque ahi. */
    private static int colorMaterial(net.minecraft.world.level.BlockAndTintGetter level, net.minecraft.core.BlockPos pos, int tinte) {
        if (level == null || pos == null)
            return -1;
        net.minecraft.world.level.block.state.BlockState material = null;
        if (level.getBlockEntity(pos) instanceof SemaforoBlockEntity be)
            material = be.getMaterialPoste();
        else if (level.getBlockEntity(pos) instanceof bettertrainsignals.block.CopiaBlockEntity be)
            material = be.getMaterial();
        return material == null ? -1
                : net.minecraft.client.Minecraft.getInstance().getBlockColors().getColor(material, level, pos, tinte);
    }

    /** En 1.21 el color de un item es ARGB: sin el alfa (0xFF) las caras tintadas salen transparentes. */
    private static void alRegistrarColoresItem(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tinte) -> tinte == 0 ? 0xFF000000 | ConfigSemaforo.COLOR_CUERPO
                        : tinte == 1 ? 0xFF000000 | ConfigSemaforo.COLOR_BORDE : -1,
                ModBlocks.SEMAFORO_ITEM.get(), ModBlocks.SEMAFORO_BAJO_ITEM.get(), ModBlocks.SEMAFORO_COPIA_ITEM.get());
    }

    private static void alIniciar(FMLClientSetupEvent event) {
        event.enqueueWork(() -> PonderIndex.addPlugin(new PonderSemaforos()));
    }

    private ClientSetup() {}
}
