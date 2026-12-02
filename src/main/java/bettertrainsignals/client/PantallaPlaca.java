package bettertrainsignals.client;

import bettertrainsignals.block.PlacaBlockEntity;
import bettertrainsignals.red.GuardarPlaca;
import bettertrainsignals.red.ModRed;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Editor del poste con placa, como el de Rodalies Decorations: solo la placa negra en grande y el texto encima,
 * tal como quedara (blanco, del mismo tamano, centrado). Se escribe directamente; Intro o Esc guardan y cierran.
 */
public class PantallaPlaca extends Screen {
    private final BlockPos pos;
    private String texto;

    public static void abrir(BlockPos pos, String texto) {
        Minecraft.getInstance().setScreen(new PantallaPlaca(pos, texto));
    }

    private PantallaPlaca(BlockPos pos, String texto) {
        super(Component.translatable("block.bettertrainsignals.poste_placa_semaforo"));
        this.pos = pos;
        this.texto = texto;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * En 1.21 Screen.render() vuelve a llamar a renderBackground (desenfoque) y lo aplicaria ENCIMA de lo ya
     * dibujado: todo saldria borroso. El fondo se pinta una vez al principio de render().
     */
    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt); // desenfoque una sola vez, antes de dibujar nada
        // placa: misma proporcion que la del modelo (9.6 x 7 px), en grande
        int h = 100, w = Math.round(h * PlacaRenderer.ANCHO / PlacaRenderer.ALTO), x = (width - w) / 2, y = (height - h) / 2;
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0xFF5A5F66);
        g.fill(x, y, x + w, y + h, 0xFF16171A);
        // el texto como en el juego: lo mas grande que quepa, centrado (mismo margen, en proporcion)
        float px = h / PlacaRenderer.ALTO; // pixeles de pantalla por bloque
        float m = PlacaRenderer.MARGEN * px;
        float escala = PlacaRenderer.escala(font, texto, w - 2 * m, h - 2 * m);
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f, 0);
        g.pose().scale(escala, escala, 1);
        g.pose().translate(-(font.width(texto) - 1) / 2f, -3.5f, 0); // centro real de las letras
        g.drawString(font, texto, 0, 0, 0xFFFFFF, false);
        // cursor: barrita parpadeante justo detras de la ultima letra (dentro de la placa)
        if (Util.getMillis() / 500 % 2 == 0 && texto.codePointCount(0, texto.length()) < PlacaBlockEntity.MAX) {
            int cx = texto.isEmpty() ? 0 : font.width(texto);
            g.fill(cx, 0, cx + 1, 7, 0xFFFFFFFF);
        }
        g.pose().popPose();
        g.drawCenteredString(font, Component.translatable("bettertrainsignals.placa.ayuda", PlacaBlockEntity.MAX),
                width / 2, y + h + 14, 0xA0A0A0);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (c >= ' ' && texto.codePointCount(0, texto.length()) < PlacaBlockEntity.MAX) {
            texto = PlacaBlockEntity.limpiar(texto + c);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 259 && !texto.isEmpty()) { // borrar
            texto = texto.substring(0, texto.offsetByCodePoints(texto.length(), -1));
            return true;
        }
        if (key == 257 || key == 335) { // intro
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void removed() {
        super.removed();
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new GuardarPlaca(pos, texto));
    }
}
