package bettertrainsignals.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.ponder.PonderSemaforos;
import bettertrainsignals.red.AbrirVentana;
import bettertrainsignals.red.GuardarDefecto;
import bettertrainsignals.red.GuardarSemaforo;
import net.neoforged.neoforge.network.PacketDistributor;
import bettertrainsignals.senal.ConfigSemaforo;
import bettertrainsignals.senal.Indicacion;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.enums.PonderKeybinds;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Ventana del semaforo, al estilo de la de la estacion de Create: el nombre arriba, la silueta del semaforo de
 * frente a la izquierda (quitar y anadir luces) y a la derecha, a la altura de cada luz, su color y su indicacion.
 * Se guarda al cerrarla.
 */
public class VentanaSemaforo extends AbstractSimiScreen {
    private static final ResourceLocation FONDO = ResourceLocation.fromNamespaceAndPath(BetterTrainSignals.MOD_ID, "textures/gui/semaforo.png");

    // medidas de la textura (tools/generar_recursos.py)
    private static final int ANCHO = 240, ALTO = 200, CUERPO_Y = 20, PIE_Y = 170;

    // silueta: 4 px de pantalla por px del modelo
    private static final int ESCALA = 4;
    private static final int SIL_X = 42, SIL_Y = 30;
    private static final int RADIO_LUZ = 7;

    // filas de la derecha
    private static final int FILA_X = 84, BOTON = 20;
    private static final int DESPL_X = FILA_X + 24, DESPL_ANCHO = 108, DESPL_ALTO = 20;
    /** Separacion entre una fila y la siguiente (o el selector de semaforo que cuelga de ella). */
    private static final int HUECO = DESPL_ALTO + 4;
    private static final int OPCION_ALTO = 14;

    // ventanitas flotantes
    private static final int CELDA = 18, COLUMNAS = 5;
    private static final int ENLACE_ANCHO = 150, ENLACE_FILAS = 7, ENLACE_FILA_ALTO = 12;
    private static final int SEL_ANCHO = 140, SEL_ALTO = 104, SV = 64;

    // colores
    private static final int TEXTO_CABECERA = 0x592424;
    private static final int LATON = 0xFFE4B763;
    private static final int CAMPO_BORDE = 0xFF101010, CAMPO = 0xFF3B3B3B, CAMPO_ENCIMA = 0xFF4E4E4E, CAMPO_LUZ = 0xFF5E5E5E;
    private static final int MENU = 0xFF262626, MENU_ENCIMA = 0xFF4E4E4E;
    private static final int PLACA = 0xFF1E1F24, PLACA_BORDE = 0xFF9C9C9C, VISERA = 0xFF121316;
    private static final int POSTE = 0xFF55595E, POSTE_SOMBRA = 0xFF3E4145;

    private static final class Luz {
        int color;
        Indicacion indicacion;
        /** Semaforo que anuncia si es de anuncio de parada; null = el automatico. */
        BlockPos enlace;

        Luz(int color, Indicacion indicacion, BlockPos enlace) {
            this.color = color;
            this.indicacion = indicacion;
            this.enlace = enlace;
        }

        boolean anuncio() {
            return indicacion == Indicacion.ANUNCIO_PARADA;
        }
    }

    private final BlockPos pos;
    private final List<Luz> luces = new ArrayList<>();
    private final BlockPos autoPos;
    private final String autoNombre;
    private final List<AbrirVentana.Candidato> candidatos;
    private String nombre;

    private EditBox campoNombre;
    private IconButton botonDefecto;
    private int ticksGuardado;

    // que ventanita hay abierta (solo una a la vez)
    private int menuIndicacion = -1;
    private int menuPaleta = -1;
    private int menuEnlace = -1;
    /** Desplazamiento (px) de la columna de la derecha cuando no cabe. */
    private int desplazFilas;
    private EditBox buscador;
    private int desplazEnlace;
    private int selectorPara = -1;
    private float tono, saturacion = 1, brillo = 1;
    private int arrastre; // 1 = cuadro de saturacion/brillo, 2 = barra de tono

    // "?" del anuncio de parada: mantener W para abrir Ponder
    private boolean sobrePregunta;
    private float progresoPonder;

    public static void abrir(AbrirVentana m) {
        ScreenOpener.open(new VentanaSemaforo(m));
    }

    private VentanaSemaforo(AbrirVentana m) {
        super(Component.literal(m.nombre()));
        pos = m.pos();
        nombre = m.nombre();
        ConfigSemaforo config = new ConfigSemaforo();
        config.cargar(m.config());
        for (ConfigSemaforo.Luz l : config.luces)
            luces.add(new Luz(l.color(), l.indicacion(), l.enlace()));
        autoPos = m.autoPos();
        autoNombre = m.autoNombre();
        candidatos = m.candidatos();
    }

    // ------------------------------------------------------------------------------------------ montaje

    @Override
    protected void init() {
        setWindowSize(ANCHO, ALTO);
        super.init();

        campoNombre = new EditBox(new NoShadowFontWrapper(font), guiLeft + 40, guiTop + 4, ANCHO - 80, 10, Component.empty());
        campoNombre.setBordered(false);
        campoNombre.setMaxLength(32);
        campoNombre.setTextColor(TEXTO_CABECERA);
        campoNombre.setValue(nombre);
        campoNombre.setResponder(s -> nombre = s);
        addRenderableWidget(campoNombre);

        IconButton confirmar = new IconButton(guiLeft + ANCHO - 27, guiTop + PIE_Y + 6, AllIcons.I_CONFIRM);
        confirmar.withCallback(this::onClose);
        confirmar.setToolTip(Component.translatable("bettertrainsignals.ventana.confirmar"));
        addRenderableWidget(confirmar);

        botonDefecto = new IconButton(guiLeft + 9, guiTop + PIE_Y + 6, AllIcons.I_CONFIG_SAVE);
        botonDefecto.withCallback(this::guardarDefecto);
        botonDefecto.getToolTip().add(Component.translatable("bettertrainsignals.ventana.guardar_defecto"));
        botonDefecto.getToolTip().add(Component.translatable("bettertrainsignals.ventana.guardar_defecto.info")
                .withStyle(ChatFormatting.GRAY));
        addRenderableWidget(botonDefecto);
    }

    private ConfigSemaforo configActual() {
        ConfigSemaforo c = new ConfigSemaforo();
        c.luces.clear();
        for (Luz l : luces)
            c.luces.add(new ConfigSemaforo.Luz(l.color, l.indicacion, l.anuncio() ? l.enlace : null));
        return c;
    }

    private void guardarDefecto() {
        PacketDistributor.sendToServer(new GuardarDefecto(configActual().guardar()));
        botonDefecto.green = true;
        ticksGuardado = 40;
    }

    @Override
    public void removed() {
        super.removed();
        PacketDistributor.sendToServer(new GuardarSemaforo(pos, nombre, configActual().guardar()));
    }

    @Override
    public void tick() {
        super.tick();
        if (ticksGuardado > 0 && --ticksGuardado == 0)
            botonDefecto.green = false;

        // el nombre centrado en la cabecera, como en la estacion
        int ancho = Mth.clamp(font.width(campoNombre.getValue()) + 6, 20, ANCHO - 60);
        campoNombre.setWidth(ancho);
        campoNombre.setX(guiLeft + (ANCHO - ancho) / 2);

        if (sobrePregunta && !hayVentanita() && PonderKeybinds.PONDER.isDown()) {
            progresoPonder += 0.08f;
            if (progresoPonder >= 1) {
                progresoPonder = 0;
                ScreenOpener.transitionTo(PonderUI.of(PonderSemaforos.ANUNCIO_PARADA));
            }
        } else {
            progresoPonder = Math.max(0, progresoPonder - 0.15f);
        }
    }

    private boolean hayVentanita() {
        return menuIndicacion >= 0 || menuPaleta >= 0 || menuEnlace >= 0 || selectorPara >= 0;
    }

    private void cerrarVentanitas() {
        menuIndicacion = -1;
        menuPaleta = -1;
        menuEnlace = -1;
        buscador = null;
        selectorPara = -1;
        arrastre = 0;
    }

    // ------------------------------------------------------------------------------------------ geometria

    /** Centro de la luz i en la silueta (absoluto). */
    private int luzX() {
        return guiLeft + SIL_X;
    }

    private int luzY(int i) {
        return guiTop + SIL_Y + (5 + 6 * i) * ESCALA;
    }

    private int placaAbajo() {
        return guiTop + SIL_Y + (4 + 6 * luces.size()) * ESCALA;
    }

    /**
     * Parte de arriba de la fila de la luz i: a la altura de la luz, mas el hueco de los selectores de semaforo que
     * cuelgan de las luces de anuncio de parada de encima, menos lo desplazado.
     */
    private int filaY(int i) {
        int y = luzY(i) - DESPL_ALTO / 2 - desplazFilas;
        for (int j = 0; j < i; j++)
            if (luces.get(j).anuncio())
                y += HUECO;
        return y;
    }

    /** Selector del semaforo anunciado por la luz i (solo si es de anuncio de parada). */
    private int enlaceY(int i) {
        return filaY(i) + HUECO;
    }

    /** Zona visible de la columna de la derecha (lo de fuera se recorta y se desplaza con la rueda). */
    private int zonaArriba() {
        return guiTop + CUERPO_Y + 3;
    }

    private int zonaAbajo() {
        return guiTop + PIE_Y - 3;
    }

    private int maxDesplaz() {
        int ultima = luces.size() - 1;
        int fin = filaY(ultima) + desplazFilas + DESPL_ALTO + (luces.get(ultima).anuncio() ? HUECO : 0);
        return Math.max(0, fin - (zonaAbajo() - 3));
    }

    private boolean enZona(double my) {
        return my >= zonaArriba() && my < zonaAbajo();
    }

    private static boolean dentro(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------------------------------ dibujo

    @Override
    protected void renderWindow(GuiGraphics g, int mx, int my, float pt) {
        g.blit(FONDO, guiLeft, guiTop, 0, 0, ANCHO, ALTO);
        boolean libre = !hayVentanita();
        int mxl = libre ? mx : -1000, myl = libre ? my : -1000;

        if (!campoNombre.isFocused())
            AllGuiTextures.STATION_EDIT_NAME.render(g, campoNombre.getX() + campoNombre.getWidth() + 2, guiTop + 1);

        desplazFilas = Mth.clamp(desplazFilas, 0, maxDesplaz());
        int resaltada = -1;
        for (int i = 0; i < luces.size(); i++) {
            int alto = DESPL_ALTO + (luces.get(i).anuncio() ? HUECO : 0);
            if (enZona(myl) && dentro(mxl, myl, guiLeft + FILA_X, filaY(i), DESPL_X - FILA_X + DESPL_ANCHO, alto)
                    || dentroLuz(mxl, myl, i))
                resaltada = i;
        }

        dibujarSilueta(g, mxl, myl, resaltada);
        dibujarFilas(g, mxl, myl);

        g.drawString(font, Component.translatable("bettertrainsignals.ventana.guardar_defecto"),
                guiLeft + 31, guiTop + PIE_Y + 11, ticksGuardado > 0 ? 0x2E7D32 : 0x505050, false);
    }

    private boolean dentroLuz(double mx, double my, int i) {
        int dx = (int) mx - luzX(), dy = (int) my - luzY(i);
        return dx * dx + dy * dy <= (RADIO_LUZ + 2) * (RADIO_LUZ + 2);
    }

    private void dibujarSilueta(GuiGraphics g, int mx, int my, int resaltada) {
        int cx = luzX(), arriba = guiTop + SIL_Y, abajo = placaAbajo();

        // mastil por detras
        g.fill(cx - 8, abajo, cx + 8, guiTop + PIE_Y - 3, POSTE);
        g.fill(cx + 4, abajo, cx + 8, guiTop + PIE_Y - 3, POSTE_SOMBRA);

        // placa escalonada como el modelo: 6 px de ancho entero, y dos escalones a cada lado
        for (int capa = 0; capa < 2; capa++) {
            int borde = capa == 0 ? 1 : 0, color = capa == 0 ? PLACA_BORDE : PLACA;
            for (int k = 0; k < 3; k++) {
                int media = (3 + k) * ESCALA, recorte = k * ESCALA;
                g.fill(cx - media - borde, arriba + recorte - borde, cx + media + borde, abajo - recorte + borde, color);
            }
        }

        for (int i = 0; i < luces.size(); i++) {
            Luz l = luces.get(i);
            int cy = luzY(i);
            if (i == resaltada || i == menuPaleta || i == menuIndicacion)
                disco(g, cx, cy, RADIO_LUZ + 3, 0xFFFFFFFF);
            disco(g, cx, cy, RADIO_LUZ + 2, VISERA);
            boolean apagada = l.indicacion == Indicacion.SIEMPRE_APAGADA;
            disco(g, cx, cy, RADIO_LUZ, 0xFF000000 | (apagada ? oscurecer(l.color, 0.3f) : l.color));
            g.fill(cx - 4, cy - 4, cx - 2, cy - 2, 0x88FFFFFF); // brillo del cristal
            g.drawString(font, String.valueOf(i + 1), cx + 23, cy - 4, i == resaltada ? 0xFFFFFF : 0x9A9A9A, false);

            // boton de quitar luz, en diagonal arriba a la izquierda
            if (luces.size() > ConfigSemaforo.MIN_LUCES) {
                int bx = cx - 21, by = cy - 15;
                boolean encima = dentro(mx, my, bx, by, 9, 9);
                g.fill(bx, by, bx + 9, by + 9, CAMPO_BORDE);
                g.fill(bx + 1, by + 1, bx + 8, by + 8, encima ? 0xFFB33A3A : 0xFF6B6B6B);
                cruz(g, bx + 2, by + 2, 5, 0xFFFFFFFF);
            }
        }

        // boton de anadir luz, debajo de todas
        if (luces.size() < ConfigSemaforo.MAX_LUCES) {
            int bx = cx - 7, by = abajo + 4;
            boolean encima = dentro(mx, my, bx, by, 14, 14);
            g.fill(bx, by, bx + 14, by + 14, CAMPO_BORDE);
            g.fill(bx + 1, by + 1, bx + 13, by + 13, encima ? 0xFF3E8E41 : 0xFF6B6B6B);
            g.fill(bx + 3, by + 6, bx + 11, by + 8, 0xFFFFFFFF);
            g.fill(bx + 6, by + 3, bx + 8, by + 11, 0xFFFFFFFF);
        }
    }

    private void dibujarFilas(GuiGraphics g, int mx, int my) {
        sobrePregunta = false;
        if (!enZona(my)) {
            mx = -1000;
            my = -1000;
        }
        g.enableScissor(guiLeft + FILA_X - 2, zonaArriba(), guiLeft + ANCHO - 4, zonaAbajo());
        for (int i = 0; i < luces.size(); i++) {
            Luz l = luces.get(i);
            int y = filaY(i), bx = guiLeft + FILA_X;

            // boton de la paleta (con el color de la luz dentro)
            boolean encima = dentro(mx, my, bx, y, BOTON, BOTON) || menuPaleta == i;
            (encima ? AllGuiTextures.BUTTON_HOVER : AllGuiTextures.BUTTON).render(g, bx + 1, y + 1);
            g.fill(bx + 4, y + 4, bx + 16, y + 16, CAMPO_BORDE);
            g.fill(bx + 5, y + 5, bx + 15, y + 15, 0xFF000000 | l.color);

            // desplegable de la indicacion
            campo(g, guiLeft + DESPL_X, y, DESPL_ANCHO, DESPL_ALTO, l.indicacion.nombre(),
                    dentro(mx, my, guiLeft + DESPL_X, y, DESPL_ANCHO, DESPL_ALTO) || menuIndicacion == i);

            if (!l.anuncio())
                continue;
            // interrogante del anuncio de parada
            int px = guiLeft + DESPL_X + DESPL_ANCHO + 2, py = y + 4;
            boolean sobre = dentro(mx, my, px, py, 12, 12);
            sobrePregunta |= sobre;
            g.fill(px, py, px + 12, py + 12, CAMPO_BORDE);
            g.fill(px + 1, py + 1, px + 11, py + 11, sobre ? 0xFFFFE28A : LATON);
            g.drawString(font, "?", px + 4, py + 2, TEXTO_CABECERA, false);

            // selector del semaforo anunciado, colgando de su luz
            int ey = enlaceY(i), xLinea = guiLeft + FILA_X + 10;
            g.fill(xLinea, y + BOTON, xLinea + 1, ey + DESPL_ALTO / 2 + 1, 0xFF9A9A9A);
            g.fill(xLinea, ey + DESPL_ALTO / 2, guiLeft + DESPL_X, ey + DESPL_ALTO / 2 + 1, 0xFF9A9A9A);
            campo(g, guiLeft + DESPL_X, ey, DESPL_ANCHO, DESPL_ALTO,
                    Component.translatable("bettertrainsignals.ventana.anuncia", textoEnlace(l.enlace)),
                    dentro(mx, my, guiLeft + DESPL_X, ey, DESPL_ANCHO, DESPL_ALTO) || menuEnlace == i);
        }
        g.disableScissor();

        // barra de desplazamiento si no cabe todo
        int max = maxDesplaz();
        if (max > 0) {
            int x = guiLeft + ANCHO - 8, arriba = zonaArriba() + 1, alto = zonaAbajo() - zonaArriba() - 2;
            int tam = Math.max(10, alto * alto / (alto + max));
            int py = arriba + (alto - tam) * desplazFilas / max;
            g.fill(x, arriba, x + 3, arriba + alto, 0xFF202020);
            g.fill(x, py, x + 3, py + tam, 0xFF9A9A9A);
        }
    }

    /** Caja de desplegable al estilo de los campos oscuros de Create: hasta dos lineas y una flechita. */
    private void campo(GuiGraphics g, int x, int y, int w, int h, Component texto, boolean encima) {
        g.fill(x, y, x + w, y + h, CAMPO_BORDE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, encima ? CAMPO_ENCIMA : CAMPO);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, CAMPO_LUZ);
        List<FormattedCharSequence> lineas = font.split(texto, w - 16);
        int n = Math.min(2, lineas.size());
        int y0 = y + (h - n * 9) / 2 + 1;
        for (int i = 0; i < n; i++)
            g.drawString(font, lineas.get(i), x + 4, y0 + i * 9, 0xFFFFFF, false);
        // flecha hacia abajo
        int ax = x + w - 10, ay = y + h / 2 - 1;
        for (int i = 0; i < 3; i++)
            g.fill(ax + i, ay + i, ax + 5 - i, ay + i + 1, encima ? 0xFFFFFFFF : 0xFFB0B0B0);
    }

    private Component textoEnlace(BlockPos enlace) {
        if (enlace == null) {
            if (autoPos == null)
                return Component.translatable("bettertrainsignals.ventana.automatico_ninguno");
            return Component.translatable("bettertrainsignals.ventana.automatico", nombreDe(autoPos, autoNombre));
        }
        for (AbrirVentana.Candidato c : candidatos)
            if (c.pos().equals(enlace))
                return Component.literal(c.nombre());
        return Component.translatable("bettertrainsignals.ventana.desaparecido", enlace.getX(), enlace.getY(), enlace.getZ());
    }

    private static Component nombreDe(BlockPos p, String nombre) {
        if (nombre != null && !nombre.isEmpty())
            return Component.literal(nombre);
        return Component.translatable("bettertrainsignals.ventana.senal_create", p.getX(), p.getY(), p.getZ());
    }

    @Override
    protected void renderWindowForeground(GuiGraphics g, int mx, int my, float pt) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        if (menuIndicacion >= 0)
            dibujarMenuIndicacion(g, mx, my);
        if (menuEnlace >= 0)
            dibujarMenuEnlace(g, mx, my, pt);
        if (menuPaleta >= 0)
            dibujarPaleta(g, mx, my);
        if (selectorPara >= 0)
            dibujarSelector(g, mx, my);
        g.pose().popPose();

        if (hayVentanita())
            return;
        super.renderWindowForeground(g, mx, my, pt);
        List<Component> ayuda = ayudaBajoRaton(mx, my);
        if (!ayuda.isEmpty())
            g.renderComponentTooltip(font, ayuda, mx, my);
    }

    private List<Component> ayudaBajoRaton(int mx, int my) {
        List<Component> lineas = new ArrayList<>();
        if (sobrePregunta) {
            lineas.add(Indicacion.ANUNCIO_PARADA.nombre());
            MutableComponent tecla = PonderKeybinds.PONDER.message().copy().withStyle(ChatFormatting.GRAY);
            lineas.add(Component.translatable("ponder.ui.hold_to_ponder", tecla).withStyle(ChatFormatting.DARK_GRAY));
            lineas.add(barraProgreso());
            return lineas;
        }
        for (int i = 0; i < luces.size(); i++) {
            int cx = luzX(), cy = luzY(i);
            if (luces.size() > ConfigSemaforo.MIN_LUCES && dentro(mx, my, cx - 21, cy - 15, 9, 9))
                lineas.add(Component.translatable("bettertrainsignals.ventana.quitar_luz"));
            else if (enZona(my) && dentro(mx, my, guiLeft + FILA_X, filaY(i), BOTON, BOTON) || dentroLuz(mx, my, i))
                lineas.add(Component.translatable("bettertrainsignals.ventana.color"));
        }
        if (luces.size() < ConfigSemaforo.MAX_LUCES && dentro(mx, my, luzX() - 7, placaAbajo() + 4, 14, 14))
            lineas.add(Component.translatable("bettertrainsignals.ventana.anadir_luz"));
        return lineas;
    }

    private Component barraProgreso() {
        int llenos = Math.round(progresoPonder * 20);
        return Component.literal("|".repeat(llenos)).withStyle(ChatFormatting.WHITE)
                .append(Component.literal("|".repeat(20 - llenos)).withStyle(ChatFormatting.DARK_GRAY));
    }

    // ------------------------------------------------------------------------------------------ ventanitas

    /** Caja flotante con borde de laton. */
    private static void caja(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, CAMPO_BORDE);
        g.fill(x, y, x + w, y + h, LATON);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, MENU);
    }

    /** Pone la ventanita debajo de la caja que la abre, o encima si no cabe. */
    private int ySegunHueco(int yCaja, int altoCaja, int alto) {
        int abajo = yCaja + altoCaja + 1;
        return abajo + alto + 2 <= height ? abajo : yCaja - alto - 1;
    }

    private int[] rectMenuIndicacion() {
        int h = Indicacion.values().length * OPCION_ALTO + 2;
        return new int[] {guiLeft + DESPL_X, ySegunHueco(filaY(menuIndicacion), DESPL_ALTO, h), DESPL_ANCHO, h};
    }

    private void dibujarMenuIndicacion(GuiGraphics g, int mx, int my) {
        int[] r = rectMenuIndicacion();
        caja(g, r[0], r[1], r[2], r[3]);
        Indicacion actual = luces.get(menuIndicacion).indicacion;
        for (Indicacion ind : Indicacion.values()) {
            int oy = r[1] + 1 + ind.ordinal() * OPCION_ALTO;
            if (dentro(mx, my, r[0] + 1, oy, r[2] - 2, OPCION_ALTO))
                g.fill(r[0] + 1, oy, r[0] + r[2] - 1, oy + OPCION_ALTO, MENU_ENCIMA);
            g.drawString(font, ind.nombre(), r[0] + 5, oy + 3, ind == actual ? LATON : 0xFFFFFF, false);
        }
    }

    private List<AbrirVentana.Candidato> filtrados() {
        String q = buscador == null ? "" : buscador.getValue().toLowerCase(Locale.ROOT).strip();
        List<AbrirVentana.Candidato> lista = new ArrayList<>();
        for (AbrirVentana.Candidato c : candidatos)
            if (q.isEmpty() || c.nombre().toLowerCase(Locale.ROOT).contains(q))
                lista.add(c);
        return lista;
    }

    private int[] rectMenuEnlace() {
        int h = 18 + ENLACE_FILAS * ENLACE_FILA_ALTO + 3;
        int x = Math.min(guiLeft + DESPL_X, guiLeft + ANCHO - 4 - ENLACE_ANCHO);
        return new int[] {x, ySegunHueco(enlaceY(menuEnlace), DESPL_ALTO, h), ENLACE_ANCHO, h};
    }

    private void abrirMenuEnlace(int luz) {
        cerrarVentanitas();
        menuEnlace = luz;
        desplazEnlace = 0;
        int[] r = rectMenuEnlace();
        buscador = new EditBox(font, r[0] + 4, r[1] + 4, r[2] - 8, 11, Component.empty());
        buscador.setHint(Component.translatable("bettertrainsignals.ventana.buscar").withStyle(ChatFormatting.DARK_GRAY));
        buscador.setMaxLength(32);
        buscador.setResponder(s -> desplazEnlace = 0);
        buscador.setFocused(true);
    }

    private void dibujarMenuEnlace(GuiGraphics g, int mx, int my, float pt) {
        int[] r = rectMenuEnlace();
        caja(g, r[0], r[1], r[2], r[3]);
        buscador.render(g, mx, my, pt);

        // la primera fila es siempre "automatico"; despues los semaforos que coinciden con la busqueda
        List<AbrirVentana.Candidato> lista = filtrados();
        int total = lista.size() + 1;
        desplazEnlace = Mth.clamp(desplazEnlace, 0, Math.max(0, total - ENLACE_FILAS));
        for (int f = 0; f < ENLACE_FILAS && f + desplazEnlace < total; f++) {
            int idx = f + desplazEnlace;
            int oy = r[1] + 18 + f * ENLACE_FILA_ALTO;
            boolean elegido;
            Component texto;
            String coords = "";
            if (idx == 0) {
                elegido = luces.get(menuEnlace).enlace == null;
                texto = Component.translatable("bettertrainsignals.ventana.automatico_opcion").withStyle(ChatFormatting.ITALIC);
            } else {
                AbrirVentana.Candidato c = lista.get(idx - 1);
                elegido = c.pos().equals(luces.get(menuEnlace).enlace);
                texto = Component.literal(c.nombre());
                coords = c.pos().getX() + " " + c.pos().getY() + " " + c.pos().getZ();
            }
            if (dentro(mx, my, r[0] + 1, oy, r[2] - 2, ENLACE_FILA_ALTO))
                g.fill(r[0] + 1, oy, r[0] + r[2] - 1, oy + ENLACE_FILA_ALTO, MENU_ENCIMA);
            int anchoCoords = coords.isEmpty() ? 0 : font.width(coords) + 6;
            FormattedCharSequence recortado = Language.getInstance().getVisualOrder(font.substrByWidth(texto, r[2] - 10 - anchoCoords));
            g.drawString(font, recortado, r[0] + 5, oy + 2, elegido ? LATON : 0xFFFFFF, false);
            if (!coords.isEmpty())
                g.drawString(font, coords, r[0] + r[2] - 4 - font.width(coords), oy + 2, 0x7A7A7A, false);
        }
        if (lista.isEmpty() && !candidatos.isEmpty())
            g.drawString(font, Component.translatable("bettertrainsignals.ventana.sin_resultados"),
                    r[0] + 5, r[1] + 18 + ENLACE_FILA_ALTO + 2, 0x7A7A7A, false);
        // barrita de desplazamiento
        if (total > ENLACE_FILAS) {
            int alto = ENLACE_FILAS * ENLACE_FILA_ALTO;
            int tam = Math.max(6, alto * ENLACE_FILAS / total);
            int py = r[1] + 18 + (alto - tam) * desplazEnlace / (total - ENLACE_FILAS);
            g.fill(r[0] + r[2] - 3, py, r[0] + r[2] - 1, py + tam, 0xFF8A8A8A);
        }
    }

    private int[] rectPaleta() {
        int celdas = Paleta.colores().size() + (Paleta.llena() ? 0 : 1);
        int filas = (celdas + COLUMNAS - 1) / COLUMNAS;
        int w = COLUMNAS * CELDA + 4, h = filas * CELDA + 4;
        return new int[] {guiLeft + FILA_X, ySegunHueco(filaY(menuPaleta), BOTON, h), w, h};
    }

    private void dibujarPaleta(GuiGraphics g, int mx, int my) {
        int[] r = rectPaleta();
        caja(g, r[0], r[1], r[2], r[3]);
        List<Integer> colores = Paleta.colores();
        int actual = luces.get(menuPaleta).color;
        for (int i = 0; i <= colores.size(); i++) {
            if (i == colores.size() && Paleta.llena())
                break;
            int x = r[0] + 2 + (i % COLUMNAS) * CELDA + 1, y = r[1] + 2 + (i / COLUMNAS) * CELDA + 1;
            boolean encima = dentro(mx, my, x, y, CELDA - 2, CELDA - 2);
            if (i == colores.size()) { // boton +
                g.fill(x, y, x + 16, y + 16, CAMPO_BORDE);
                g.fill(x + 1, y + 1, x + 15, y + 15, encima ? 0xFF6E6E6E : 0xFF4A4A4A);
                g.fill(x + 4, y + 7, x + 12, y + 9, 0xFFFFFFFF);
                g.fill(x + 7, y + 4, x + 9, y + 12, 0xFFFFFFFF);
                continue;
            }
            int c = colores.get(i);
            boolean elegido = c == actual;
            g.fill(x - 1, y - 1, x + 17, y + 17, elegido ? LATON : encima ? 0xFFFFFFFF : CAMPO_BORDE);
            g.fill(x, y, x + 16, y + 16, CAMPO_BORDE);
            g.fill(x + 1, y + 1, x + 15, y + 15, 0xFF000000 | (encima ? aclarar(c, 0.25f) : c));
            if (encima && Paleta.sePuedeQuitar(i)) { // crucecita para quitarlo
                boolean sobreCruz = dentro(mx, my, x + 9, y, 7, 7);
                g.fill(x + 9, y, x + 16, y + 7, sobreCruz ? 0xFFD04040 : 0xFF7A2020);
                cruz(g, x + 10, y + 1, 5, 0xFFFFFFFF);
            }
        }
    }

    private int[] rectSelector() {
        return new int[] {(width - SEL_ANCHO) / 2, (height - SEL_ALTO) / 2, SEL_ANCHO, SEL_ALTO};
    }

    private void dibujarSelector(GuiGraphics g, int mx, int my) {
        g.fill(0, 0, width, height, 0x66000000);
        int[] r = rectSelector();
        caja(g, r[0], r[1], r[2], r[3]);
        g.drawString(font, Component.translatable("bettertrainsignals.ventana.nuevo_color"), r[0] + 6, r[1] + 5, LATON, false);

        int sx = r[0] + 6, sy = r[1] + 18;
        g.fill(sx - 1, sy - 1, sx + SV + 1, sy + SV + 1, CAMPO_BORDE);
        for (int c = 0; c < SV; c++) // cada columna: de color (arriba) a negro (abajo)
            g.fillGradient(sx + c, sy, sx + c + 1, sy + SV, 0xFF000000 | Mth.hsvToRgb(tono, c / (float) (SV - 1), 1), 0xFF000000);
        int px = sx + Math.round(saturacion * (SV - 1)), py = sy + Math.round((1 - brillo) * (SV - 1));
        g.fill(px - 2, py - 2, px + 3, py + 3, 0xFFFFFFFF);
        g.fill(px - 1, py - 1, px + 2, py + 2, 0xFF000000 | colorSelector());

        int hx = sx + SV + 6;
        g.fill(hx - 1, sy - 1, hx + 11, sy + SV + 1, CAMPO_BORDE);
        for (int f = 0; f < SV; f++)
            g.fill(hx, sy + f, hx + 10, sy + f + 1, 0xFF000000 | Mth.hsvToRgb(f / (float) SV, 1, 1));
        int ty = sy + Math.round(tono * (SV - 1));
        g.fill(hx - 2, ty - 1, hx + 12, ty + 2, 0xFFFFFFFF);
        g.fill(hx - 1, ty, hx + 11, ty + 1, 0xFF000000);

        int vx = hx + 16;
        g.fill(vx - 1, sy - 1, vx + 37, sy + 27, CAMPO_BORDE);
        g.fill(vx, sy, vx + 36, sy + 26, 0xFF000000 | colorSelector());
        g.drawString(font, String.format("#%06X", colorSelector()), vx - 1, sy + 31, 0xB0B0B0, false);

        int by = r[1] + r[3] - 24;
        boton(g, mx, my, r[0] + r[2] - 46, by, AllIcons.I_DISABLE);
        boton(g, mx, my, r[0] + r[2] - 24, by, AllIcons.I_CONFIRM);
    }

    private void boton(GuiGraphics g, int mx, int my, int x, int y, AllIcons icono) {
        (dentro(mx, my, x, y, 18, 18) ? AllGuiTextures.BUTTON_HOVER : AllGuiTextures.BUTTON).render(g, x, y);
        icono.render(g, x + 1, y + 1);
    }

    private int colorSelector() {
        return Mth.hsvToRgb(tono, saturacion, brillo) & 0xFFFFFF;
    }

    private void abrirSelector(int luz) {
        cerrarVentanitas();
        selectorPara = luz;
        float[] hsb = java.awt.Color.RGBtoHSB(luces.get(luz).color >> 16 & 0xFF, luces.get(luz).color >> 8 & 0xFF,
                luces.get(luz).color & 0xFF, null);
        tono = hsb[0];
        saturacion = hsb[1];
        brillo = hsb[2];
    }

    // ------------------------------------------------------------------------------------------ raton y teclado

    @Override
    public boolean mouseClicked(double mx, double my, int boton) {
        if (selectorPara >= 0)
            return clicSelector(mx, my);
        if (menuPaleta >= 0)
            return clicPaleta(mx, my);
        if (menuIndicacion >= 0) {
            int[] r = rectMenuIndicacion();
            if (dentro(mx, my, r[0], r[1] + 1, r[2], r[3] - 2)) {
                int i = ((int) my - r[1] - 1) / OPCION_ALTO;
                if (i >= 0 && i < Indicacion.values().length)
                    luces.get(menuIndicacion).indicacion = Indicacion.values()[i];
                sonido();
            }
            cerrarVentanitas();
            return true;
        }
        if (menuEnlace >= 0)
            return clicEnlace(mx, my, boton);

        if (!dentro(mx, my, campoNombre.getX(), campoNombre.getY() - 2, campoNombre.getWidth() + 12, 13))
            campoNombre.setFocused(false);

        // silueta: quitar, anadir y elegir color pulsando la luz
        for (int i = 0; i < luces.size(); i++) {
            int cx = luzX(), cy = luzY(i);
            if (luces.size() > ConfigSemaforo.MIN_LUCES && dentro(mx, my, cx - 21, cy - 15, 9, 9)) {
                luces.remove(i);
                sonido();
                return true;
            }
            boolean fila = enZona(my);
            if (dentroLuz(mx, my, i) || fila && dentro(mx, my, guiLeft + FILA_X, filaY(i), BOTON, BOTON)) {
                cerrarVentanitas();
                menuPaleta = i;
                sonido();
                return true;
            }
            if (fila && dentro(mx, my, guiLeft + DESPL_X, filaY(i), DESPL_ANCHO, DESPL_ALTO)) {
                cerrarVentanitas();
                menuIndicacion = i;
                sonido();
                return true;
            }
            if (fila && luces.get(i).anuncio() && dentro(mx, my, guiLeft + DESPL_X, enlaceY(i), DESPL_ANCHO, DESPL_ALTO)) {
                abrirMenuEnlace(i);
                sonido();
                return true;
            }
        }
        if (luces.size() < ConfigSemaforo.MAX_LUCES && dentro(mx, my, luzX() - 7, placaAbajo() + 4, 14, 14)) {
            luces.add(new Luz(ConfigSemaforo.BLANCO, Indicacion.SIEMPRE_APAGADA, null));
            sonido();
            return true;
        }
        return super.mouseClicked(mx, my, boton);
    }

    private boolean clicPaleta(double mx, double my) {
        int[] r = rectPaleta();
        List<Integer> colores = Paleta.colores();
        for (int i = 0; i <= colores.size(); i++) {
            if (i == colores.size() && Paleta.llena())
                break;
            int x = r[0] + 2 + (i % COLUMNAS) * CELDA + 1, y = r[1] + 2 + (i / COLUMNAS) * CELDA + 1;
            if (!dentro(mx, my, x, y, CELDA - 2, CELDA - 2))
                continue;
            if (i == colores.size()) {
                abrirSelector(menuPaleta);
            } else if (Paleta.sePuedeQuitar(i) && dentro(mx, my, x + 9, y, 7, 7)) {
                Paleta.quitar(i);
            } else {
                luces.get(menuPaleta).color = colores.get(i);
                cerrarVentanitas();
            }
            sonido();
            return true;
        }
        cerrarVentanitas();
        return true;
    }

    private boolean clicSelector(double mx, double my) {
        int[] r = rectSelector();
        int sx = r[0] + 6, sy = r[1] + 18, hx = sx + SV + 6, by = r[1] + r[3] - 24;
        if (dentro(mx, my, sx, sy, SV, SV)) {
            arrastre = 1;
            arrastrar(mx, my);
        } else if (dentro(mx, my, hx - 2, sy, 14, SV)) {
            arrastre = 2;
            arrastrar(mx, my);
        } else if (dentro(mx, my, r[0] + r[2] - 24, by, 18, 18)) {
            int color = colorSelector();
            Paleta.anadir(color);
            luces.get(selectorPara).color = color;
            cerrarVentanitas();
            sonido();
        } else if (dentro(mx, my, r[0] + r[2] - 46, by, 18, 18) || !dentro(mx, my, r[0], r[1], r[2], r[3])) {
            cerrarVentanitas();
            sonido();
        }
        return true;
    }

    private void arrastrar(double mx, double my) {
        int[] r = rectSelector();
        int sx = r[0] + 6, sy = r[1] + 18;
        if (arrastre == 1) {
            saturacion = Mth.clamp((float) (mx - sx) / (SV - 1), 0, 1);
            brillo = 1 - Mth.clamp((float) (my - sy) / (SV - 1), 0, 1);
        } else if (arrastre == 2) {
            tono = Mth.clamp((float) (my - sy) / (SV - 1), 0, 0.999f);
        }
    }

    @Override
    public boolean mouseDragged(double mx, double my, int boton, double dx, double dy) {
        if (selectorPara >= 0 && arrastre != 0) {
            arrastrar(mx, my);
            return true;
        }
        return super.mouseDragged(mx, my, boton, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int boton) {
        arrastre = 0;
        return super.mouseReleased(mx, my, boton);
    }

    private boolean clicEnlace(double mx, double my, int boton) {
        int[] r = rectMenuEnlace();
        if (!dentro(mx, my, r[0], r[1], r[2], r[3])) {
            cerrarVentanitas();
            return true;
        }
        if (dentro(mx, my, buscador.getX(), buscador.getY(), buscador.getWidth(), buscador.getHeight())) {
            buscador.mouseClicked(mx, my, boton);
            buscador.setFocused(true);
            return true;
        }
        int f = ((int) my - r[1] - 18) / ENLACE_FILA_ALTO;
        if (my < r[1] + 18 || f < 0 || f >= ENLACE_FILAS)
            return true;
        int idx = f + desplazEnlace;
        List<AbrirVentana.Candidato> lista = filtrados();
        if (idx == 0)
            luces.get(menuEnlace).enlace = null;
        else if (idx - 1 < lista.size())
            luces.get(menuEnlace).enlace = lista.get(idx - 1).pos();
        else
            return true;
        sonido();
        cerrarVentanitas();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double deltaX, double delta) {
        if (menuEnlace >= 0) {
            desplazEnlace -= (int) Math.signum(delta);
            return true;
        }
        if (!hayVentanita() && mx >= guiLeft + FILA_X - 4 && enZona(my) && maxDesplaz() > 0) {
            desplazFilas = Mth.clamp(desplazFilas - (int) Math.signum(delta) * 12, 0, maxDesplaz());
            return true;
        }
        return super.mouseScrolled(mx, my, deltaX, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (hayVentanita()) {
            if (key == 256) { // escape: cierra la ventanita, no la ventana
                cerrarVentanitas();
                return true;
            }
            if (menuEnlace >= 0 && buscador != null && buscador.keyPressed(key, scan, mods))
                return true;
            return true;
        }
        if (campoNombre.isFocused() && (key == 257 || key == 335)) { // intro: deja de editar el nombre
            campoNombre.setFocused(false);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (menuEnlace >= 0 && buscador != null)
            return buscador.charTyped(c, mods);
        if (hayVentanita())
            return true;
        return super.charTyped(c, mods);
    }

    private void sonido() {
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance
                .forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.25f));
    }

    // ------------------------------------------------------------------------------------------ utilidades

    private static void disco(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int media = (int) Math.round(Math.sqrt(r * r - dy * dy + 0.5));
            g.fill(cx - media, cy + dy, cx + media + 1, cy + dy + 1, color);
        }
    }

    private static void cruz(GuiGraphics g, int x, int y, int tam, int color) {
        for (int i = 0; i < tam; i++) {
            g.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            g.fill(x + tam - 1 - i, y + i, x + tam - i, y + i + 1, color);
        }
    }

    private static int aclarar(int c, float f) {
        int r = c >> 16 & 0xFF, gr = c >> 8 & 0xFF, b = c & 0xFF;
        r += (int) ((255 - r) * f);
        gr += (int) ((255 - gr) * f);
        b += (int) ((255 - b) * f);
        return r << 16 | gr << 8 | b;
    }

    private static int oscurecer(int c, float f) {
        return (int) ((c >> 16 & 0xFF) * f) << 16 | (int) ((c >> 8 & 0xFF) * f) << 8 | (int) ((c & 0xFF) * f);
    }
}
