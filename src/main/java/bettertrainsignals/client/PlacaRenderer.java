package bettertrainsignals.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import bettertrainsignals.block.Diagonal;
import bettertrainsignals.block.PlacaBlockEntity;
import bettertrainsignals.block.PostePlacaBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * Texto de la placa del poste: blanco, centrado y lo mas grande que quepa en la placa (en el modelo: x 4..12,
 * y 8..15, cara delantera en z = 4.5, con el x1.2 en horizontal del poste), dejando medio pixel de margen.
 */
public class PlacaRenderer implements BlockEntityRenderer<PlacaBlockEntity> {
    /** Medidas de la placa en bloques (con la escala del poste) y el margen alrededor del texto. */
    static final float ANCHO = 8 * 1.2f / 16, ALTO = 7 / 16f, MARGEN = 0.75f / 16;
    /** La placa negra (tools/generar_recursos.py), sin el poste. */
    public static final net.minecraft.client.resources.model.ModelResourceLocation PLACA = SemaforoRenderer.modelo("placa_poste");
    private final Font font;

    public PlacaRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    /** Escala del texto para que quepa en (ancho x alto): las letras miden 7 de alto y su ancho menos 1. */
    static float escala(Font font, String texto, float ancho, float alto) {
        int w = Math.max(1, font.width(texto) - 1);
        // las letras no pasan del 60 % del alto: una sola letra no llena la placa entera
        return Math.min(ancho / w, alto * 0.6f / 7f);
    }

    @Override
    public void render(PlacaBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int luz, int overlay) {
        String texto = be.getTexto();
        if (!be.getBlockState().hasProperty(PostePlacaBlock.FACING))
            return;
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(180 - Diagonal.yaw(be.getBlockState(), PostePlacaBlock.FACING))); // NORTH = sin giro
        // la placa (no va en el modelo del bloque: asi se puede poner a cualquier altura), 1.2 veces mas ancha
        ms.pushPose();
        ms.scale(1.2f, 1, 1.2f);
        ms.translate(-0.5, be.getAltura() / 16f, -0.5);
        SemaforoRenderer.pintar(ms, buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS)),
                Minecraft.getInstance().getModelManager().getModel(PLACA), 1, 1, 1, 1, luz);
        ms.popPose();
        if (texto.isEmpty()) {
            ms.popPose();
            return;
        }
        // centro de la placa: y = 11.5 px; delante de su cara (z = 4.5 escalado 1.2 desde el centro) un pelo
        double zCara = (8 - (8 - 4.5) * 1.2) / 16 - 0.5;
        ms.translate(0, (11.5 + be.getAltura()) / 16, zCara - 0.002);
        ms.mulPose(Axis.YP.rotationDegrees(180)); // el texto mira hacia fuera de la placa
        float escala = escala(font, texto, ANCHO - 2 * MARGEN, ALTO - 2 * MARGEN);
        ms.scale(escala, -escala, escala);
        // las letras van de 0 a 7 en vertical y de 0 a ancho-1 en horizontal: centrar eso
        font.drawInBatch(texto, -(font.width(texto) - 1) / 2f, -3.5f, 0xFFFFFFFF, false, ms.last().pose(), buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, luz);
        ms.popPose();
    }

    /** La placa puede salirse un poco del bloque por arriba o por abajo. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(PlacaBlockEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(0.25, 0.25, 0.25);
    }

    @Override
    public int getViewDistance() {
        return 256; // la placa es parte del poste: no puede desaparecer antes que el
    }
}
