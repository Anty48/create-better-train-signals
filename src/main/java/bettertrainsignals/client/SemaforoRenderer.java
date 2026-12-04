package bettertrainsignals.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.OverlayState;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.createmod.ponder.api.level.PonderLevel;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.block.SemaforoBlock;
import bettertrainsignals.block.SemaforoBlockEntity;
import bettertrainsignals.senal.Baliza;
import bettertrainsignals.senal.ConfigSemaforo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Pinta las bombillas (el modelo del bloque no las lleva) y, sobre la via enlazada, la marca escogida en la
 * ventana: la placa de Create o una baliza, corrida a un lado si se ha pedido.
 * Encendida: nucleo del color (algo mas blanco) a brillo maximo, cristal del mismo color translucido y encima
 * el mismo cristal sumando color, que brilla mas en el centro (ver {@link TiposRender}).
 * Apagada: nucleo y cristal con la textura del nixie tube apagado, mas gris. Todo a escala 1.2 como el modelo.
 */
public class SemaforoRenderer implements BlockEntityRenderer<SemaforoBlockEntity> {
    public static final ModelResourceLocation NUCLEO = modelo("foco_nucleo");
    public static final ModelResourceLocation CRISTAL = modelo("foco_cristal");
    public static final ModelResourceLocation NUCLEO_APAGADO = modelo("foco_nucleo_apagado");
    public static final ModelResourceLocation CRISTAL_APAGADO = modelo("foco_cristal_apagado");

    /** Placa de la cuarta luz aparte, segun las viseras (0 cortas, 1 normales, 2 largas). */
    private static final String[] CUARTA = {"_cortas", "", "_largas"};

    /** Con el estilo estandar, la placa con las texturas de la suya; con los demas, las de los estilos. */
    public static ModelResourceLocation modeloCuarta(int estilo, int visera) {
        return modelo("cuarta_luz" + (estilo == 0 ? "_estandar" : "") + CUARTA[Math.max(0, Math.min(2, visera))]);
    }

    /** Opacidad del cristal encendido (deja ver el nucleo, mas blanco, por detras). */
    private static final float ALFA_CRISTAL = 0.55f;
    /** Intensidad del brillo que se suma sobre el cristal (por cada capa del cristal). */
    private static final float ALFA_BRILLO = 0.3f;
    /** Cuanto se acerca el nucleo encendido al blanco (parece que brilla mas). */
    private static final float BLANCO_NUCLEO = 0.3f;
    /** Las luces que parpadean van encendidas la primera mitad de cada periodo (en ticks): una vez por segundo. */
    private static final int PERIODO_PARPADEO = 20;

    /**
     * Cuanto se sube la baliza respecto a donde Create pone su placa. En via recta el origen de Create queda en el
     * suelo del bloque y la cabeza del rail (donde van las ruedas) llega a 5.54 px: la cara de arriba de la baliza
     * (6 px en Blockbench) queda a 6.5 px, menos de 1 px por encima del rail. Las rampas quedan hundidas en el suelo.
     */
    private static final float ALTURA = 0.5f / 16;

    private static final RandomSource AZAR = RandomSource.create();

    public SemaforoRenderer(BlockEntityRendererProvider.Context context) {}

    static ModelResourceLocation modelo(String nombre) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(BetterTrainSignals.MOD_ID, "block/" + nombre));
    }

    @Override
    public void render(SemaforoBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                       int light, int overlay) {
        renderLuces(be, ms, buffer, light);
        renderMarcaVia(be, ms, buffer, light, overlay);
    }

    private void renderLuces(SemaforoBlockEntity be, PoseStack ms, MultiBufferSource buffer, int light) {
        BlockState estado = be.getBlockState();
        if (!estado.hasProperty(SemaforoBlock.FACING) || !(estado.getBlock() instanceof SemaforoBlock semaforo))
            return;
        var modelos = Minecraft.getInstance().getModelManager();
        BakedModel nucleo = modelos.getModel(NUCLEO), cristal = modelos.getModel(CRISTAL);
        BakedModel nucleoApagado = modelos.getModel(NUCLEO_APAGADO), cristalApagado = modelos.getModel(CRISTAL_APAGADO);
        List<ConfigSemaforo.Luz> luces = be.config.luces;
        boolean aparte = semaforo.cuartaAparte(be.config); // el modelo es el de 3: la cuarta va aqui, con su placa
        int n = Math.min(luces.size(), estado.getValue(SemaforoBlock.LUCES) + (aparte ? 1 : 0));
        int visera = estado.hasProperty(SemaforoBlock.VISERA) ? estado.getValue(SemaforoBlock.VISERA) : 1;

        ms.pushPose();
        ms.translate(0.5, estado.getValue(SemaforoBlock.MEDIO) ? -0.5 : 0, 0.5);
        // NORTH = sin giro; en diagonal, 45 grados mas (en sentido horario, como el modelo)
        ms.mulPose(Axis.YP.rotationDegrees(180 - bettertrainsignals.block.Diagonal.yaw(estado, SemaforoBlock.FACING)));
        float escala = semaforo.escalaModelo(); // igual que el modelo del bloque
        ms.scale(escala, escala, escala);
        ms.translate(-0.5, 0, -0.5);
        Level level = be.getLevel();
        // reloj de animacion de catnip: va tambien en Ponder (y no se para con el juego en pausa)
        boolean faseEncendida = level == null
                || net.createmod.catnip.animation.AnimationTickHolder.getTicks(level) % PERIODO_PARPADEO < PERIODO_PARPADEO / 2;
        for (int i = 0; i < n; i++) {
            ConfigSemaforo.Luz luz = luces.get(i);
            ms.pushPose();
            int estilo = estado.getValue(SemaforoBlock.ESTILO);
            boolean suelta = aparte && i == 3;
            float[] d = suelta ? semaforo.posicionCuartaAparte(estilo, be.config.cuartaAltura) : semaforo.desplazamientoLuz(estilo, i); // bombillas: en la primera luz
            ms.translate(d[0] / 16, d[1] / 16, suelta ? d[2] / 16 : 0);
            if (suelta)
                pintarTintado(ms, buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS)),
                        modelos.getModel(modeloCuarta(estilo, visera)), be.config.colorCuerpo, be.config.colorBorde, light);
            if (be.encendida(i) && (!luz.parpadea() || faseEncendida)) {
                float r = (luz.color() >> 16 & 0xFF) / 255f, g = (luz.color() >> 8 & 0xFF) / 255f, b = (luz.color() & 0xFF) / 255f;
                pintar(ms, buffer.getBuffer(RenderType.beaconBeam(InventoryMenu.BLOCK_ATLAS, false)), nucleo,
                        Mth.lerp(BLANCO_NUCLEO, r, 1), Mth.lerp(BLANCO_NUCLEO, g, 1), Mth.lerp(BLANCO_NUCLEO, b, 1), 1,
                        LightTexture.FULL_BRIGHT);
                pintar(ms, buffer.getBuffer(TiposRender.CRISTAL), cristal, r, g, b, ALFA_CRISTAL, LightTexture.FULL_BRIGHT);
                pintar(ms, buffer.getBuffer(TiposRender.BRILLO), cristal, r, g, b, ALFA_BRILLO, LightTexture.FULL_BRIGHT);
            } else {
                // apagada: solo el cristal (el nucleo queda dentro y no se veria; pintarlo solo hace parpadear)
                VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
                pintar(ms, vc, cristalApagado, 1, 1, 1, 1, light);
            }
            ms.popPose();
        }
        ms.popPose();
    }

    static void pintar(PoseStack ms, VertexConsumer vc, BakedModel modelo, float r, float g, float b, float a, int luz) {
        PoseStack.Pose pose = ms.last();
        for (Direction d : Direction.values())
            for (BakedQuad q : modelo.getQuads(null, d, AZAR))
                vc.putBulkData(pose, q, r, g, b, a, luz, OverlayTexture.NO_OVERLAY);
        for (BakedQuad q : modelo.getQuads(null, null, AZAR))
            vc.putBulkData(pose, q, r, g, b, a, luz, OverlayTexture.NO_OVERLAY);
    }

    /** Un modelo suelto (sin estado) con el tinte 0 del color del cuerpo y el 1 del borde, como el bloque. */
    static void pintarTintado(PoseStack ms, VertexConsumer vc, BakedModel modelo, int tinte, int tinte2, int luz) {
        PoseStack.Pose pose = ms.last();
        List<BakedQuad> quads = new java.util.ArrayList<>(modelo.getQuads(null, null, AZAR));
        for (Direction d : Direction.values())
            quads.addAll(modelo.getQuads(null, d, AZAR));
        for (BakedQuad q : quads) {
            int c = !q.isTinted() || q.getTintIndex() > 1 ? 0xFFFFFF : q.getTintIndex() == 0 ? tinte : tinte2;
            vc.putBulkData(pose, q, (c >> 16 & 0xFF) / 255f, (c >> 8 & 0xFF) / 255f, (c & 0xFF) / 255f, 1, luz,
                    OverlayTexture.NO_OVERLAY, false);
        }
    }

    /** Un modelo de bloque con su estado y sus datos (texturas copiadas), sin tinte (vista previa de la ventana). */
    static void pintarConDatos(PoseStack ms, VertexConsumer vc, BakedModel modelo, BlockState estado,
                               net.neoforged.neoforge.client.model.data.ModelData datos, int tinte, int tinte2, int luz) {
        PoseStack.Pose pose = ms.last();
        List<BakedQuad> quads = new java.util.ArrayList<>(modelo.getQuads(estado, null, AZAR, datos, null));
        for (Direction d : Direction.values())
            quads.addAll(modelo.getQuads(estado, d, AZAR, datos, null));
        for (BakedQuad q : quads) // tintindex 0: color del cuerpo; 1: color del borde
            if (q.isTinted() && q.getTintIndex() <= 1) {
                int c = q.getTintIndex() == 0 ? tinte : tinte2;
                vc.putBulkData(pose, q, (c >> 16 & 0xFF) / 255f, (c >> 8 & 0xFF) / 255f, (c & 0xFF) / 255f, 1, luz,
                        OverlayTexture.NO_OVERLAY, false);
            } else
                vc.putBulkData(pose, q, 1, 1, 1, 1, luz, OverlayTexture.NO_OVERLAY, false);
    }

    /** Una bombilla encendida de ese color, opaca (vista previa de la ventana). */
    static void pintarFoco(PoseStack ms, VertexConsumer vc, float r, float g, float b) {
        var modelos = Minecraft.getInstance().getModelManager();
        pintar(ms, vc, modelos.getModel(CRISTAL), r * 0.8f, g * 0.8f, b * 0.8f, 1, LightTexture.FULL_BRIGHT);
        pintar(ms, vc, modelos.getModel(NUCLEO), Mth.lerp(BLANCO_NUCLEO, r, 1), Mth.lerp(BLANCO_NUCLEO, g, 1),
                Mth.lerp(BLANCO_NUCLEO, b, 1), 1, LightTexture.FULL_BRIGHT);
    }

    /** Modelo de la baliza segun el tipo y el material (los genera tools/generar_recursos.py). */
    public static ModelResourceLocation modeloBaliza(Baliza.Tipo tipo, ResourceLocation material) {
        return modelo(tipo == Baliza.Tipo.PEQUENA ? "baliza/pequena_" + material.getPath() : "baliza/normal_" + material.getPath());
    }

    /** Pinta la marca tal cual, sin subirla ni correrla (tambien para la vista previa de la ventana). */
    public static void pintarBaliza(PoseStack ms, VertexConsumer vc, Baliza.Tipo tipo, ResourceLocation material,
                                    boolean doble, int luz) {
        BakedModel modelo = tipo != Baliza.Tipo.CREATE
                ? Minecraft.getInstance().getModelManager().getModel(modeloBaliza(tipo, material))
                : (doble ? AllPartialModels.TRACK_SIGNAL_DUAL_OVERLAY : AllPartialModels.TRACK_SIGNAL_OVERLAY).get();
        pintar(ms, vc, modelo, 1, 1, 1, 1, luz);
    }

    /**
     * Como TrackTargetingBehaviour.render de Create (que usa SignalRenderer): la via coloca y orienta la placa
     * (recta, curva, en pendiente o inclinada) y la flecha apunta igual que la de Create; pero en lugar de su
     * placa se pinta la baliza, a la altura del rail. Con el tipo CREATE se pinta la placa de Create donde la
     * pone Create. Despues se corre de lado el ajuste lateral (+X = derecha mirando hacia donde apunta la flecha).
     */
    private void renderMarcaVia(SemaforoBlockEntity be, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        TrackTargetingBehaviour<SignalBoundary> objetivo = be.edgePoint;
        BlockPos posVia = objetivo.getGlobalPosition();
        Level level = be.getLevel();
        if (level == null || level instanceof SchematicLevel && !(level instanceof PonderLevel))
            return;
        BlockState via = level.getBlockState(posVia);
        if (!(via.getBlock() instanceof ITrackBlock track))
            return;
        OverlayState marca = be.getOverlay();
        if (marca == OverlayState.SKIP)
            return;

        BlockPos rel = posVia.subtract(be.getBlockPos());
        ms.pushPose();
        ms.translate(rel.getX(), rel.getY(), rel.getZ());
        RenderedTrackOverlayType tipo = marca == OverlayState.DUAL
                ? RenderedTrackOverlayType.DUAL_SIGNAL : RenderedTrackOverlayType.SIGNAL;
        if (track.prepareTrackOverlay(TransformStack.of(ms), level, posVia, via, objetivo.getTargetBezier(),
                objetivo.getTargetDirection(), tipo) != null) {
            ms.translate(be.config.lateral / 16f, be.config.baliza == Baliza.Tipo.CREATE ? 0 : ALTURA, 0);
            pintarBaliza(ms, buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS)), be.config.baliza,
                    be.config.baliza == Baliza.Tipo.PEQUENA ? be.config.metal : be.config.material,
                    tipo == RenderedTrackOverlayType.DUAL_SIGNAL,
                    LevelRenderer.getLightColor(level, posVia));
        }
        ms.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(SemaforoBlockEntity be) {
        return true; // la marca de la via puede quedar lejos del bloque
    }

    /** En NeoForge la caja de dibujo va en el renderer: la cabeza sobresale y la marca de la via queda lejos. */
    @Override
    public AABB getRenderBoundingBox(SemaforoBlockEntity be) {
        return AABB.INFINITE;
    }

    @Override
    public int getViewDistance() {
        return 256; // las luces se tienen que ver desde lejos, como en la realidad
    }
}
