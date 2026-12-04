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
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Editor del poste con placa, como el de Rodalies Decorations: solo la placa negra en grande y el texto encima,
 * tal como quedara (blanco, del mismo tamano, centrado). Se escribe directamente; Intro o Esc guardan y cierran.
 */
public class PantallaPlaca extends Screen {
    private final BlockPos pos;
    private String texto;
    /** Altura de la placa en px respecto a la de siempre (PlacaBlockEntity.MIN_ALTURA..MAX_ALTURA). */
    private int altura;
    private boolean arrastrando;

    /** Barra de la altura: de y = ARRIBA a y = ABAJO del modelo (algo mas que el bloque), PX px de pantalla por px. */
    private static final int ARRIBA = 19, ABAJO = -3, PX = 5, BARRA_ANCHO = 34;

    public static void abrir(BlockPos pos, String texto, int altura) {
        Minecraft.getInstance().setScreen(new PantallaPlaca(pos, texto, altura));
    }

    private PantallaPlaca(BlockPos pos, String texto, int altura) {
        super(Component.translatable("block.bettertrainsignals.poste_placa_semaforo"));
        this.pos = pos;
        this.texto = texto;
        this.altura = altura;
    }

    /** {x, y, ancho, alto} de la barra: a la derecha de la placa, centrada con ella. */
    private int[] barra() {
        int h = 100, w = Math.round(h * PlacaRenderer.ANCHO / PlacaRenderer.ALTO);
        int alto = (ARRIBA - ABAJO) * PX;
        return new int[] {(width + w) / 2 + 16, height / 2 - alto / 2, BARRA_ANCHO, alto};
    }

    /** y de pantalla de una altura del modelo (px del bloque, 0 = el suelo del bloque). */
    private int yPantalla(int[] r, double yModelo) {
        return (int) Math.round(r[1] + (ARRIBA - yModelo) * PX);
    }

    private boolean enBarra(double mx, double my) {
        int[] r = barra();
        return mx >= r[0] && my >= r[1] && mx < r[0] + r[2] && my < r[1] + r[3];
    }

    /** La placa con su centro donde esta el raton, de pixel en pixel. */
    private void moverA(double my) {
        int[] r = barra();
        double yModelo = ARRIBA - (my - r[1]) / PX;
        int nueva = Mth.clamp((int) Math.round(yModelo - 11.5), PlacaBlockEntity.MIN_ALTURA, PlacaBlockEntity.MAX_ALTURA);
        if (nueva != altura) {
            altura = nueva;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 2, 0.15f));
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (b == 0 && enBarra(mx, my)) {
            arrastrando = true;
            moverA(my);
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (arrastrando) {
            moverA(my);
            return true;
        }
        return super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        arrastrando = false;
        return super.mouseReleased(mx, my, b);
    }

    /** El poste en pequeno (un bloque y un poco mas por arriba y por abajo) y la placa a su altura. */
    private void dibujarBarra(GuiGraphics g, int mx, int my) {
        int[] r = barra();
        boolean encima = arrastrando || enBarra(mx, my);
        g.fill(r[0] - 1, r[1] - 1, r[0] + r[2] + 1, r[1] + r[3] + 1, encima ? 0xFFFFFFFF : 0xFF101010);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], 0xFF26282C);               // fuera del bloque: mas oscuro
        int y16 = yPantalla(r, 16), y0 = yPantalla(r, 0);
        g.fill(r[0], y16, r[0] + r[2], y0, 0xFF3B3E44);                         // el bloque
        int cx = r[0] + r[2] / 2;
        g.fill(cx - 4, r[1], cx + 4, r[1] + r[3], 0xFF8A8F96);                  // el poste (sigue arriba y abajo)
        for (int x = r[0]; x < r[0] + r[2]; x += 4) {                            // bordes del bloque, a rayas
            g.fill(x, y16, Math.min(x + 2, r[0] + r[2]), y16 + 1, 0xFFE4B763);
            g.fill(x, y0 - 1, Math.min(x + 2, r[0] + r[2]), y0, 0xFFE4B763);
        }
        int pArriba = yPantalla(r, 15 + altura), pAbajo = yPantalla(r, 8 + altura);
        g.fill(r[0] + 3, pArriba - 1, r[0] + r[2] - 3, pAbajo + 1, encima ? 0xFFFFFFFF : 0xFF5A5F66);
        g.fill(r[0] + 4, pArriba, r[0] + r[2] - 4, pAbajo, 0xFF16171A);
        int ly = (pArriba + pAbajo) / 2;                                         // agarre: tres rayitas
        for (int k = -1; k <= 1; k++)
            g.fill(cx - 5, ly + k * 3, cx + 5, ly + k * 3 + 1, 0xFF8A8F96);
        String valor = (altura > 0 ? "+" : "") + altura + " px";
        g.drawCenteredString(font, valor, cx, r[1] - 12, altura == 0 ? 0xFFFFFF : 0xE4B763); // encima: debajo va la ayuda
        if (encima && !arrastrando)
            g.renderTooltip(font, font.split(Component.translatable("bettertrainsignals.placa.altura"), 170), mx, my);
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
        dibujarBarra(g, mx, my);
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
        if (key == 265 || key == 264) { // flechas arriba y abajo: la placa, de pixel en pixel
            altura = Mth.clamp(altura + (key == 265 ? 1 : -1), PlacaBlockEntity.MIN_ALTURA, PlacaBlockEntity.MAX_ALTURA);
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
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new GuardarPlaca(pos, texto, altura));
    }
}
