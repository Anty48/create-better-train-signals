package bettertrainsignals.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.OverlayState;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.block.SemaforoBlock;
import bettertrainsignals.block.SemaforoBlockEntity;
import bettertrainsignals.senal.ConfigSemaforo;
import net.minecraft.client.Minecraft;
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
 * Pinta las bombillas (el modelo del bloque no las lleva) y la marca de la senal sobre la via igual que Create.
 * Encendida: nucleo del color (algo mas blanco) a brillo maximo, cristal del mismo color translucido y encima
 * el mismo cristal sumando color, que brilla mas en el centro (ver {@link TiposRender}).
 * Apagada: nucleo y cristal con la textura del nixie tube apagado, mas gris. Todo a escala 1.2 como el modelo.
 */
public class SemaforoRenderer implements BlockEntityRenderer<SemaforoBlockEntity> {
    public static final ModelResourceLocation NUCLEO = modelo("foco_nucleo");
    public static final ModelResourceLocation CRISTAL = modelo("foco_cristal");
    public static final ModelResourceLocation NUCLEO_APAGADO = modelo("foco_nucleo_apagado");
    public static final ModelResourceLocation CRISTAL_APAGADO = modelo("foco_cristal_apagado");

    /** Opacidad del cristal encendido (deja ver el nucleo, mas blanco, por detras). */
    private static final float ALFA_CRISTAL = 0.55f;
    /** Intensidad del brillo que se suma sobre el cristal (por cada capa del cristal). */
    private static final float ALFA_BRILLO = 0.3f;
    /** Cuanto se acerca el nucleo encendido al blanco (parece que brilla mas). */
    private static final float BLANCO_NUCLEO = 0.3f;
    /** Distancia entre luces en el modelo de Blockbench (6 px). */
    private static final float PASO = 6 / 16f;

    private final RandomSource azar = RandomSource.create();

    public SemaforoRenderer(BlockEntityRendererProvider.Context context) {}

    private static ModelResourceLocation modelo(String nombre) {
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
        if (!estado.hasProperty(SemaforoBlock.FACING))
            return;
        var modelos = Minecraft.getInstance().getModelManager();
        BakedModel nucleo = modelos.getModel(NUCLEO), cristal = modelos.getModel(CRISTAL);
        BakedModel nucleoApagado = modelos.getModel(NUCLEO_APAGADO), cristalApagado = modelos.getModel(CRISTAL_APAGADO);
        List<ConfigSemaforo.Luz> luces = be.config.luces;
        int n = Math.min(luces.size(), estado.getValue(SemaforoBlock.LUCES));

        Direction cara = estado.getValue(SemaforoBlock.FACING);
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(180 - cara.toYRot())); // NORTH = sin giro
        float escala = (float) SemaforoBlock.ESCALA; // igual que el modelo del bloque
        ms.scale(escala, escala, escala);
        ms.translate(-0.5, 0, -0.5);
        for (int i = 0; i < n; i++) {
            ConfigSemaforo.Luz luz = luces.get(i);
            ms.pushPose();
            ms.translate(0, -PASO * i, 0);
            if (be.encendida(i)) {
                float r = (luz.color() >> 16 & 0xFF) / 255f, g = (luz.color() >> 8 & 0xFF) / 255f, b = (luz.color() & 0xFF) / 255f;
                pintar(ms, buffer.getBuffer(RenderType.beaconBeam(InventoryMenu.BLOCK_ATLAS, false)), nucleo,
                        Mth.lerp(BLANCO_NUCLEO, r, 1), Mth.lerp(BLANCO_NUCLEO, g, 1), Mth.lerp(BLANCO_NUCLEO, b, 1), 1,
                        LightTexture.FULL_BRIGHT);
                pintar(ms, buffer.getBuffer(TiposRender.CRISTAL), cristal, r, g, b, ALFA_CRISTAL, LightTexture.FULL_BRIGHT);
                pintar(ms, buffer.getBuffer(TiposRender.BRILLO), cristal, r, g, b, ALFA_BRILLO, LightTexture.FULL_BRIGHT);
            } else {
                VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
                pintar(ms, vc, nucleoApagado, 1, 1, 1, 1, light);
                pintar(ms, vc, cristalApagado, 1, 1, 1, 1, light);
            }
            ms.popPose();
        }
        ms.popPose();
    }

    private void pintar(PoseStack ms, VertexConsumer vc, BakedModel modelo, float r, float g, float b, float a, int luz) {
        PoseStack.Pose pose = ms.last();
        for (Direction d : Direction.values())
            for (BakedQuad q : modelo.getQuads(null, d, azar))
                vc.putBulkData(pose, q, r, g, b, a, luz, OverlayTexture.NO_OVERLAY);
        for (BakedQuad q : modelo.getQuads(null, null, azar))
            vc.putBulkData(pose, q, r, g, b, a, luz, OverlayTexture.NO_OVERLAY);
    }

    /** Igual que SignalRenderer de Create: dibuja la marca de la senal sobre la via enlazada. */
    private void renderMarcaVia(SemaforoBlockEntity be, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        TrackTargetingBehaviour<SignalBoundary> objetivo = be.edgePoint;
        BlockPos posVia = objetivo.getGlobalPosition();
        Level level = be.getLevel();
        if (level == null || !(level.getBlockState(posVia).getBlock() instanceof ITrackBlock))
            return;
        OverlayState marca = be.getOverlay();
        if (marca == OverlayState.SKIP)
            return;

        BlockPos rel = posVia.subtract(be.getBlockPos());
        ms.pushPose();
        ms.translate(rel.getX(), rel.getY(), rel.getZ());
        RenderedTrackOverlayType tipo = marca == OverlayState.DUAL
                ? RenderedTrackOverlayType.DUAL_SIGNAL : RenderedTrackOverlayType.SIGNAL;
        TrackTargetingBehaviour.render(level, posVia, objetivo.getTargetDirection(), objetivo.getTargetBezier(), ms,
                buffer, light, overlay, tipo, 1);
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
