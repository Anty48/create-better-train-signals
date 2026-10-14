package bettertrainsignals.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.OverlayState;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.block.CabezaSemaforoBlock;
import bettertrainsignals.block.CabezaSemaforoBlockEntity;
import bettertrainsignals.senal.Aspecto;
import bettertrainsignals.senal.ConfigCabeza;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Pinta los focos encendidos (a brillo maximo) encima del modelo estatico del bloque, y la marca de la senal
 * sobre la via igual que Create. Las posiciones de los focos son provisionales: cuando lleguen los bbmodels
 * cada estilo definira donde cae cada foco.
 */
public class CabezaSemaforoRenderer implements BlockEntityRenderer<CabezaSemaforoBlockEntity> {
    private static final ResourceLocation TEXTURA_FOCO =
            new ResourceLocation(BetterTrainSignals.MOD_ID, "textures/block/foco.png");

    /** Columna provisional de focos: tamano, separacion y altura del primero (en bloques). */
    private static final float TAM_FOCO = 0.2f;
    private static final float PASO = 0.26f;
    private static final float Y_ARRIBA = 0.78f;

    public CabezaSemaforoRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(CabezaSemaforoBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                       int light, int overlay) {
        renderFocos(be, ms, buffer);
        renderMarcaVia(be, ms, buffer, light, overlay);
    }

    private void renderFocos(CabezaSemaforoBlockEntity be, PoseStack ms, MultiBufferSource buffer) {
        Aspecto aspecto = be.getAspecto();
        if (aspecto == Aspecto.APAGADO)
            return;
        Direction cara = be.getBlockState().getValue(CabezaSemaforoBlock.FACING);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(TEXTURA_FOCO));

        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(180 - cara.toYRot())); // NORTH = sin giro, cara en z = -0.5
        ms.translate(-0.5, 0, -0.5);
        Matrix4f pose = ms.last().pose();
        Matrix3f normal = ms.last().normal();

        for (ConfigCabeza.Foco foco : be.config.focos) {
            if (foco.enciendeCon() != aspecto)
                continue;
            float y = Y_ARRIBA - foco.posicion() * PASO;
            int rgb = foco.color().rgb;
            float x0 = 0.5f - TAM_FOCO / 2, x1 = 0.5f + TAM_FOCO / 2;
            float y0 = y - TAM_FOCO / 2, y1 = y + TAM_FOCO / 2;
            float z = -0.002f;
            quad(vc, pose, normal, rgb, x1, y0, x0, y1, z);
        }
        ms.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f pose, Matrix3f normal, int rgb,
                             float xa, float y0, float xb, float y1, float z) {
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        vertice(vc, pose, normal, r, g, b, xa, y0, z, 0, 1);
        vertice(vc, pose, normal, r, g, b, xb, y0, z, 1, 1);
        vertice(vc, pose, normal, r, g, b, xb, y1, z, 1, 0);
        vertice(vc, pose, normal, r, g, b, xa, y1, z, 0, 0);
    }

    private static void vertice(VertexConsumer vc, Matrix4f pose, Matrix3f normal, int r, int g, int b,
                                float x, float y, float z, float u, float v) {
        vc.vertex(pose, x, y, z).color(r, g, b, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, -1).endVertex();
    }

    /** Igual que SignalRenderer de Create: dibuja la marca de la senal sobre la via enlazada. */
    private void renderMarcaVia(CabezaSemaforoBlockEntity be, PoseStack ms, MultiBufferSource buffer,
                                int light, int overlay) {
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
    public boolean shouldRenderOffScreen(CabezaSemaforoBlockEntity be) {
        return true; // la marca de la via puede quedar lejos del bloque
    }
}
