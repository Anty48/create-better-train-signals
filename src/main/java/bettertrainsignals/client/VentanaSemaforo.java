package bettertrainsignals.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
import bettertrainsignals.ModBlocks;
import bettertrainsignals.block.Materiales;
import bettertrainsignals.block.SemaforoBlock;
import bettertrainsignals.senal.Baliza;
import bettertrainsignals.senal.Estilos;
import bettertrainsignals.senal.ConfigSemaforo;
import bettertrainsignals.senal.Indicacion;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.enums.PonderKeybinds;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

/**
 * Ventana del semaforo, al estilo de la de la estacion de Create: el nombre arriba, la silueta del semaforo de
 * frente a la izquierda (quitar y anadir luces; en la senal baja son 4 fijas en 2x2) y a la derecha, por cada luz,
 * su color, sus opciones (parpadeo y retardo) y su indicacion. Las de anuncio llevan colgando el semaforo que
 * anuncian y una exclamacion roja si ese enlace no tiene sentido (con el motivo y la solucion).
 * Encima de la ventana, tres pestanas como las de un navegador: el semaforo, su estilo (otros modelos parecidos y
 * el color del cuerpo) y la marca que se pinta sobre la via
 * (tipo; si es la baliza normal, el material de las rampas; ajuste lateral; y una vista previa que gira).
 * Se guarda al cerrarla.
 */
public class VentanaSemaforo extends AbstractSimiScreen {
    private static final ResourceLocation FONDO = ResourceLocation.fromNamespaceAndPath(BetterTrainSignals.MOD_ID, "textures/gui/semaforo.png");

    // medidas de la textura (tools/generar_recursos.py)
    private static final int ANCHO = 320, ALTO = 220, CUERPO_Y = 20, PIE_Y = 190;
    /** Medidas de la textura del fondo (la ventana ocupa su esquina de arriba a la izquierda). */
    private static final int TEX_ANCHO = 512, TEX_ALTO = 256;

    // silueta: 4 px de pantalla por px del modelo
    private static final int ESCALA = 4;
    private static final int SIL_X = 42, SIL_Y = 30;
    private static final int RADIO_LUZ = 7;
    /** Placa de la cuarta luz aparte: 5 px del modelo de radio. */
    private static final int RADIO_CUARTA = 5 * ESCALA;

    // filas de la derecha
    private static final int FILA_X = 84, BOTON = 20, OPCIONES_X = FILA_X + 21;
    /** Flechas de prioridad y, a su derecha, el desplegable de cada funcion. */
    private static final int PRIO_X = FILA_X + 42, DESPL_X = FILA_X + 52, DESPL_ANCHO = 120, DESPL_ALTO = 22;
    /** A la derecha del desplegable: interrogante (o aviso), quitar la funcion y anadir otra. */
    private static final int PREG_X = DESPL_X + DESPL_ANCHO + 2, QUITAR_X = PREG_X + 14, ANADIR_X = QUITAR_X + 14;
    /** Recuadro difuminado de cada luz: de TARJETA_X a TARJETA_FIN. */
    private static final int TARJETA_X = FILA_X - 3, TARJETA_FIN = ANADIR_X + 14, SEP_TARJETAS = 8;
    /** Las filas que cuelgan de una funcion (enlace o efecto) van un poco metidas. */
    private static final int COLGANTE_X = DESPL_X + 8, COLGANTE_ANCHO = DESPL_ANCHO - 8;
    /** Senal baja: las tarjetas van seguidas (no a la altura de cada luz). */
    private static final int FILA_BAJA_Y = 30;
    private static final int MAXF = ConfigSemaforo.MAX_FUNCIONES;
    /** Selector de objetos de la frecuencia. */
    private static final int OBJ_COLUMNAS = 8, OBJ_FILAS = 4;
    private static final int OPCIONES_ANCHO = 176, OPCIONES_ALTO = 48;
    /** Separacion entre una fila y la siguiente (o el selector de semaforo que cuelga de ella). */
    private static final int HUECO = DESPL_ALTO + 4;
    private static final int OPCION_ALTO = 14;

    // ventanitas flotantes
    private static final int CELDA = 18, COLUMNAS = 5;
    private static final int ENLACE_ANCHO = 150, ENLACE_FILAS = 7, ENLACE_FILA_ALTO = 12;
    private static final int SEL_ANCHO = 140, SEL_ALTO = 104, SV = 64;

    // pestanas (sobresalen por encima de la ventana) y pestana de la baliza
    private static final int PESTANA_ALTO = 15, PESTANAS = 4;
    /** Pestanas: el semaforo, su estilo, la marca de la via y las configuraciones guardadas. */
    private static final int P_SEMAFORO = 0, P_ESTILO = 1, P_BALIZA = 2, P_GUARDADAS = 3;
    private static final int GUARD_Y = 26, GUARD_FILA = 22, GUARD_FILAS = 6;
    private int desplazGuardadas;
    // pestana de estilo
    /** Izquierda: todos los ajustes, uno por fila (EST_FILAS: y de cada fila); derecha: la vista previa. */
    private static final int EST_X = 8, EST_ANCHO = 140;
    private static final int[] EST_FILAS = {35, 57, 90, 113, 135, 157};
    private static final int F_MODELO = 0, F_VISERAS = 1, F_COLORES = 2, F_DA_LUZ = 3, F_CUARTA = 4, F_CUARTA_ALTURA = 5;
    private static final int PREV_X = 156, PREV_Y = 26, PREV_ANCHO = 156, PREV_ALTO = 160;
    private static final int VISTA_X = 8, VISTA_Y = 26, VISTA_ANCHO = 140, VISTA_ALTO = 124, LATERAL_Y = 165;
    private static final int OPC_X = 156, OPC_ANCHO = 156, OPC_ALTO = 18, TIPO_Y = 36, MAT_Y = 110, MAT_COLUMNAS = 8;

    // colores
    private static final int TEXTO_CABECERA = 0x592424;
    private static final int LATON = 0xFFE4B763;
    private static final int CAMPO_BORDE = 0xFF101010, CAMPO = 0xFF3B3B3B, CAMPO_ENCIMA = 0xFF4E4E4E, CAMPO_LUZ = 0xFF5E5E5E;
    private static final int MENU = 0xFF262626, MENU_ENCIMA = 0xFF4E4E4E;
    private static final int PLACA = 0xFF1E1F24, PLACA_BORDE = 0xFF9C9C9C, VISERA = 0xFF121316;
    private static final int POSTE = 0xFF55595E, POSTE_SOMBRA = 0xFF3E4145;
    private static final int HORMIGON = 0xFF9A9A92, HORMIGON_SOMBRA = 0xFF7C7C75, SOPORTE = 0xFF6E7378;
    private static final int ROJO_AVISO = 0xFFC0302A, AMARILLO_AVISO = 0xFFE0A030;
    /** Bordes de los dos huecos de la frecuencia, como en Create. */
    private static final int HUECO_ROJO = 0xFFB0403A, HUECO_AZUL = 0xFF4A6FC0;

    /** Una funcion de una luz, editable. */
    private static final class Func {
        Indicacion indicacion;
        /** Semaforo que anuncia si es de anuncio; null = el automatico. */
        BlockPos enlace;
        /** Solo en las de Redstone: ConfigSemaforo.EFECTO_*, de cable o de frecuencia y los dos objetos. */
        int efecto;
        boolean frecuencia;
        ResourceLocation frec1, frec2;
        /** En automatico: la senal que encontro el servidor al escogerlo (null = aun no, se buscara). */
        BlockPos autoFijo;

        Func(Indicacion indicacion) {
            this.indicacion = indicacion;
        }

        Func(ConfigSemaforo.Funcion f) {
            indicacion = f.indicacion();
            enlace = f.enlace();
            efecto = f.efecto();
            frecuencia = f.frecuencia();
            frec1 = f.frec1();
            frec2 = f.frec2();
            autoFijo = f.autoFijo();
        }

        boolean anuncio() {
            return indicacion.usaEnlace();
        }

        boolean redstone() {
            return indicacion == Indicacion.REDSTONE;
        }

        /** Lleva una fila colgando debajo: el semaforo anunciado o, en las de Redstone, el efecto. */
        boolean colgante() {
            return anuncio() || redstone();
        }

        ResourceLocation frec(int hueco) {
            return hueco == 0 ? frec1 : frec2;
        }

        ConfigSemaforo.Funcion aConfig() {
            if (anuncio())
                return new ConfigSemaforo.Funcion(indicacion, enlace).conAutoFijo(enlace == null ? autoFijo : null);
            if (!redstone())
                return new ConfigSemaforo.Funcion(indicacion, null);
            return new ConfigSemaforo.Funcion(indicacion, null, efecto, frecuencia, frecuencia ? frec1 : null,
                    frecuencia ? frec2 : null, null);
        }
    }

    private static final class Luz {
        int color;
        boolean parpadea;
        int retardo;
        /** De mas a menos prioridad. */
        final List<Func> funcs = new ArrayList<>();

        Luz(int color, Indicacion indicacion) {
            this.color = color;
            funcs.add(new Func(indicacion));
        }

        Luz(ConfigSemaforo.Luz l) {
            color = l.color();
            parpadea = l.parpadea();
            retardo = l.retardo();
            for (ConfigSemaforo.Funcion f : l.funciones())
                funcs.add(new Func(f));
        }

        ConfigSemaforo.Luz aConfig() {
            List<ConfigSemaforo.Funcion> fs = new ArrayList<>();
            for (Func f : funcs)
                fs.add(f.aConfig());
            return new ConfigSemaforo.Luz(color, fs, parpadea, retardo);
        }

        boolean siempreApagada() {
            return funcs.size() == 1 && funcs.get(0).indicacion == Indicacion.SIEMPRE_APAGADA;
        }
    }

    private final BlockPos pos;
    private final List<Luz> luces = new ArrayList<>();
    private final BlockPos autoPos;
    private final String autoNombre;
    private final int autoInfo;
    /** Senal baja: 4 luces fijas en 2x2. */
    private final boolean baja;
    /** Bloqueo de emergencia (desde el centro de control): la ventana sale oscurecida con el aviso. */
    private boolean bloqueado, confirmarDesbloqueo;
    private final List<AbrirVentana.Candidato> candidatos;
    private String nombre;
    private Baliza.Tipo baliza;
    private ResourceLocation material;
    private int lateral;
    private int estilo;
    private int colorCuerpo, colorBorde;
    private int visera;
    private boolean daLuz;
    private boolean cuartaAparte;
    private int cuartaAltura;
    /** Desplegable de modelos (pestana de estilo) abierto. */
    private boolean menuEstilo;
    /** El selector de color abierto es el del cuerpo (no el de una luz). */
    private static final int SELECTOR_CUERPO = 99, SELECTOR_BORDE = 98;
    private ResourceLocation metal;
    /** 0 = semaforo, 1 = baliza. Se recuerda entre ventanas. */
    private static int pestana;

    private EditBox campoNombre;
    private IconButton botonDefecto;
    private EditBox campoConfig;
    /** Fila de Guardadas que se esta renombrando (indice en la lista) o -1, y su campo. */
    private int renombrando = -1;
    private EditBox campoRenombrar;
    private int ticksGuardado;

    // que ventanita hay abierta (solo una a la vez). Las de una funcion guardan su codigo: luz * MAXF + funcion
    private int menuIndicacion = -1;
    private int menuPaleta = -1;
    private int menuEnlace = -1;
    private int menuOpciones = -1;
    /** Desplegable del efecto de la redstone abierto (codigo de la funcion) o -1. */
    private int menuEfecto = -1;
    /** Selector de objetos para la frecuencia (codigo de la funcion) o -1, y en que hueco (0 o 1). */
    private int menuObjetos = -1, huecoObjetos;
    private EditBox buscadorObjetos;
    private int desplazObjetos;
    /** Exclamacion roja bajo el raton (codigo de la funcion) o -1. */
    private int avisoBajoRaton = -1;
    /** Triangulo amarillo (combinacion sin sentido) bajo el raton (indice de la luz) o -1. */
    private int avisoLuzBajoRaton = -1;
    /** Luz resaltada (raton sobre su bombilla o su tarjeta). */
    private int resaltadaActual = -1;
    /** Desplazamiento (px) de la columna de la derecha cuando no cabe. */
    private int desplazFilas;
    private EditBox buscador;
    private int desplazEnlace;
    private int selectorPara = -1;
    private float tono, saturacion = 1, brillo = 1;
    private int arrastre; // 1 = cuadro de saturacion/brillo, 2 = barra de tono

    // "?" de cada funcion: mantener W para abrir su escena de Ponder
    private ResourceLocation preguntaBajoRaton;
    private Component preguntaTitulo;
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
        cargarConfig(config);
        autoPos = m.autoPos();
        autoNombre = m.autoNombre();
        autoInfo = m.autoInfo();
        baja = m.baja();
        bloqueado = m.bloqueado();
        candidatos = m.candidatos();
    }

    /** Pone en la ventana lo de una configuracion (al abrir, o al usar una guardada). */
    private void cargarConfig(ConfigSemaforo config) {
        luces.clear();
        for (ConfigSemaforo.Luz l : config.luces)
            luces.add(new Luz(l));
        baliza = config.baliza;
        material = config.material;
        lateral = config.lateral;
        estilo = config.estilo;
        colorCuerpo = config.colorCuerpo;
        colorBorde = config.colorBorde;
        visera = config.visera;
        daLuz = config.daLuz;
        cuartaAparte = config.cuartaAparte;
        cuartaAltura = config.cuartaAltura;
        metal = config.metal;
    }

    // ------------------------------------------------------------------------------------------ montaje

    @Override
    protected void init() {
        setWindowSize(ANCHO, ALTO);
        setWindowOffset(0, PESTANA_ALTO / 2); // las pestanas sobresalen por arriba: se centra el conjunto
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

        // nombre de la configuracion a guardar y, a su derecha, el boton de guardarla
        campoConfig = new EditBox(font, guiLeft + 10, guiTop + PIE_Y + 9, 130, 12, Component.empty());
        campoConfig.setMaxLength(32);
        campoConfig.setHint(Component.translatable("bettertrainsignals.ventana.nombre_config").withStyle(ChatFormatting.DARK_GRAY));
        addRenderableWidget(campoConfig);
        botonDefecto = new IconButton(guiLeft + 144, guiTop + PIE_Y + 6, AllIcons.I_CONFIG_SAVE);
        botonDefecto.withCallback(this::guardarConfiguracion);
        botonDefecto.getToolTip().add(Component.translatable("bettertrainsignals.ventana.guardar_config"));
        botonDefecto.getToolTip().add(Component.translatable("bettertrainsignals.ventana.guardar_config.info")
                .withStyle(ChatFormatting.GRAY));
        addRenderableWidget(botonDefecto);
    }

    private ConfigSemaforo configActual() {
        ConfigSemaforo c = new ConfigSemaforo();
        c.luces.clear();
        for (Luz l : luces)
            c.luces.add(l.aConfig());
        c.baliza = baliza;
        c.material = material;
        c.metal = metal;
        c.lateral = lateral;
        c.estilo = estilo;
        c.colorCuerpo = colorCuerpo;
        c.colorBorde = colorBorde;
        c.visera = visera;
        c.daLuz = daLuz;
        c.cuartaAparte = cuartaAparte;
        c.cuartaAltura = cuartaAltura;
        return c;
    }

    /** Guarda la configuracion actual en la lista de la pestana Guardadas (con el nombre del semaforo). */
    private void guardarConfiguracion() {
        ConfigSemaforo c = configActual();
        c.quitarEnlaces();
        String nombreConfig = campoConfig.getValue().isBlank() ? (nombre.isBlank() ? "Config" : nombre.strip())
                : campoConfig.getValue().strip();
        Configuraciones.anadir(nombreConfig, baja, c.guardar());
        campoConfig.setValue("");
        botonDefecto.green = true;
        ticksGuardado = 40;
    }

    private void guardarDefecto() {
        PacketDistributor.sendToServer(new GuardarDefecto(baja ? "semaforo_bajo_defecto" : "semaforo_defecto",
                configActual().guardar()));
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

        if (preguntaBajoRaton != null && PonderKeybinds.PONDER.isDown()) {
            progresoPonder += 0.08f;
            if (progresoPonder >= 1) {
                progresoPonder = 0;
                ScreenOpener.transitionTo(bettertrainsignals.ponder.PantallaPonder.de(preguntaBajoRaton));
            }
        } else {
            progresoPonder = Math.max(0, progresoPonder - 0.15f);
        }
    }

    private boolean hayVentanita() {
        return menuIndicacion >= 0 || menuPaleta >= 0 || menuEnlace >= 0 || menuOpciones >= 0 || menuEfecto >= 0
                || menuObjetos >= 0 || selectorPara >= 0 || menuEstilo;
    }

    private void cerrarVentanitas() {
        menuIndicacion = -1;
        menuPaleta = -1;
        menuEnlace = -1;
        menuOpciones = -1;
        menuEfecto = -1;
        menuObjetos = -1;
        buscadorObjetos = null;
        buscador = null;
        selectorPara = -1;
        menuEstilo = false;
        arrastre = 0;
    }

    // ------------------------------------------------------------------------------------------ geometria

    /** Centro de la luz i en la silueta (absoluto), como en el modelo del estilo (4 px por px del modelo). */
    private int luzX(int i) {
        if (baja)
            return guiLeft + SIL_X + Math.round((focoBajo(i)[0] - 8) * ESCALA);
        return guiLeft + SIL_X;
    }

    private int luzY(int i) {
        if (baja)
            return guiTop + SIL_Y + Math.round((16 - focoBajo(i)[1]) * ESCALA);
        float paso = Estilos.ALTO.get(estilo).paso();
        if (aparte() && i == 3) // debajo de la cabeza de 3, como SemaforoBlock#posicionCuartaAparte (sin salirse)
            return Math.min(guiTop + PIE_Y - 4 - RADIO_CUARTA,
                    guiTop + SIL_Y + Math.round((5 + 2 * paso + 11.5f - cuartaAltura) * ESCALA));
        return guiTop + SIL_Y + Math.round((5 + paso * i) * ESCALA);
    }

    /** Semaforo alto de 4 luces con la cuarta aparte (en su placa, debajo de la cabeza de 3). */
    private boolean aparte() {
        return !baja && cuartaAparte && luces.size() == 4;
    }

    /** Luces que van en la cabeza (sin la cuarta aparte). */
    private int enCabeza() {
        return aparte() ? 3 : luces.size();
    }

    private float[] focoBajo(int i) {
        float[][] focos = Estilos.BAJO.get(estilo).focos();
        return focos[Math.min(i, focos.length - 1)];
    }

    private int placaAbajo() {
        return luzY(enCabeza() - 1) + 5 * ESCALA;
    }

    private static int codigo(int luz, int funcion) {
        return luz * MAXF + funcion;
    }

    private static int luzDe(int codigo) {
        return codigo < 0 ? -1 : codigo / MAXF;
    }

    private Func func(int codigo) {
        return luces.get(codigo / MAXF).funcs.get(codigo % MAXF);
    }

    /** Alto de una funcion: su fila y, si tiene, la que cuelga de ella. */
    private static int altoFunc(Func f) {
        return HUECO + (f.colgante() ? HUECO : 0);
    }

    /** Alto de todas las filas de la luz i (sin el margen de su tarjeta). */
    private int altoLuz(int i) {
        int h = 0;
        for (Func f : luces.get(i).funcs)
            h += altoFunc(f);
        return h - 4;
    }

    /**
     * Parte de arriba de la primera fila de la luz i: a la altura de la luz (en la senal baja, seguidas), pero
     * siempre debajo de la tarjeta de la luz anterior; menos lo desplazado.
     */
    private int filaY(int i) {
        int y = 0, fin = Integer.MIN_VALUE / 2;
        for (int j = 0; j <= i; j++) {
            int base = baja ? guiTop + FILA_BAJA_Y : luzY(j) - DESPL_ALTO / 2;
            y = Math.max(base, fin + SEP_TARJETAS);
            fin = y + altoLuz(j);
        }
        return y - desplazFilas;
    }

    /** Fila de la funcion k de la luz i. */
    private int funcY(int i, int k) {
        int y = filaY(i);
        for (int m = 0; m < k; m++)
            y += altoFunc(luces.get(i).funcs.get(m));
        return y;
    }

    /** Fila que cuelga de la funcion k de la luz i (el semaforo anunciado o el efecto de la redstone). */
    private int colganteY(int i, int k) {
        return funcY(i, k) + HUECO;
    }

    /** Desplegable de la funcion: en las de redstone deja sitio al boton de la fuente y a los huecos. */
    private static int anchoDespl(Func f) {
        return !f.redstone() ? DESPL_ANCHO : f.frecuencia ? DESPL_ANCHO - 58 : DESPL_ANCHO - 20;
    }

    /** Boton de la fuente de la redstone (cable o frecuencia), 18 x 18. */
    private int fuenteX(Func f) {
        return guiLeft + DESPL_X + anchoDespl(f) + 2;
    }

    /** Hueco h (0 o 1) de la frecuencia, 18 x 18. */
    private int huecoX(Func f, int h) {
        return fuenteX(f) + 19 + h * 19;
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
        int fin = filaY(ultima) + desplazFilas + altoLuz(ultima) + 2;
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
        g.blit(FONDO, guiLeft, guiTop, 0, 0, ANCHO, ALTO, TEX_ANCHO, TEX_ALTO);
        boolean libre = !hayVentanita();
        int mxl = libre ? mx : -1000, myl = libre ? my : -1000;

        if (!campoNombre.isFocused())
            AllGuiTextures.STATION_EDIT_NAME.render(g, campoNombre.getX() + campoNombre.getWidth() + 2, guiTop + 1);

        dibujarPestanas(g, mxl, myl);
        if (ticksGuardado > 0)
            g.drawString(font, Component.translatable("bettertrainsignals.ventana.guardado"), guiLeft + 166,
                    guiTop + PIE_Y + 11, 0x2E7D32, false);
        preguntaBajoRaton = null;
        if (pestana == P_BALIZA) {
            dibujarBaliza(g, mxl, myl);
            return;
        }
        if (pestana == P_ESTILO) {
            dibujarEstilo(g, mxl, myl);
            return;
        }
        if (pestana == P_GUARDADAS) {
            dibujarGuardadas(g, mxl, myl);
            return;
        }

        desplazFilas = Mth.clamp(desplazFilas, 0, maxDesplaz());
        int resaltada = -1;
        for (int i = 0; i < luces.size(); i++)
            if (enZona(myl) && dentro(mxl, myl, guiLeft + TARJETA_X, filaY(i) - 2, TARJETA_FIN - TARJETA_X, altoLuz(i) + 4)
                    || dentroLuz(mxl, myl, i))
                resaltada = i;
        resaltadaActual = resaltada;

        dibujarSilueta(g, mxl, myl, resaltada);
        dibujarFilas(g, mxl, myl);
    }

    // ------------------------------------------------------------------------------------------ pestanas

    private static Component nombrePestana(int i) {
        return Component.translatable(i == P_SEMAFORO ? "bettertrainsignals.ventana.pestana_semaforo"
                : i == P_ESTILO ? "bettertrainsignals.ventana.pestana_estilo"
                : i == P_BALIZA ? "bettertrainsignals.ventana.pestana_baliza" : "bettertrainsignals.ventana.pestana_guardadas");
    }

    /** Margen a cada lado del texto de las pestanas: el que quepa (hasta 8 px) para que las cuatro entren. */
    private int margenPestana() {
        int textos = 0;
        for (int j = 0; j < PESTANAS; j++)
            textos += font.width(nombrePestana(j));
        return Math.max(3, Math.min(8, (ANCHO - 8 - textos - 2 * (PESTANAS - 1)) / (2 * PESTANAS)));
    }

    private int[] rectPestana(int i) {
        int m = margenPestana(), x = guiLeft + 4;
        for (int j = 0; j < i; j++)
            x += font.width(nombrePestana(j)) + 2 * m + 2;
        return new int[] {x, guiTop - PESTANA_ALTO, font.width(nombrePestana(i)) + 2 * m, PESTANA_ALTO};
    }

    /** La activa se une a la cabecera de laton (tapa su borde negro); las otras quedan detras, mas oscuras. */
    private void dibujarPestanas(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < PESTANAS; i++) {
            int[] r = rectPestana(i);
            boolean activa = i == pestana, encima = !activa && dentro(mx, my, r[0], r[1], r[2], r[3]);
            int abajo = r[1] + r[3] + (activa ? 1 : 0);
            g.fill(r[0], r[1], r[0] + r[2], abajo, CAMPO_BORDE);
            g.fill(r[0] + 1, r[1] + 1, r[0] + r[2] - 1, abajo, activa ? LATON : encima ? 0xFFC9A05A : 0xFF9C7A45);
            g.fill(r[0] + 1, r[1] + 1, r[0] + r[2] - 1, r[1] + 2, activa ? 0xFFFFEB8C : 0xFFB8935A);
            if (activa)
                g.fill(r[0] + 1, guiTop, r[0] + r[2] - 1, guiTop + 1, 0xFFFFEB8C);
            textoCentrado(g, nombrePestana(i).getString(), r[0], r[1] + 1, r[2], r[3] - 1, activa ? TEXTO_CABECERA : 0x3A1A1A, false);
        }
    }

    // ------------------------------------------------------------------------------------------ guardadas

    /** Lista de configuraciones guardadas de este tipo de senal: usar ahora, poner por defecto, borrar. */
    private void dibujarGuardadas(GuiGraphics g, int mx, int my) {
        List<Configuraciones.Guardada> lista = Configuraciones.de(baja);
        int x = guiLeft + 8, w = ANCHO - 16;
        if (lista.isEmpty()) {
            List<FormattedCharSequence> lineas = font.split(Component.translatable("bettertrainsignals.ventana.guardadas.vacio"), w - 10);
            for (int i = 0; i < lineas.size(); i++)
                g.drawString(font, lineas.get(i), x + 5, guiTop + GUARD_Y + 10 + i * 10, 0x9A9A9A, false);
            return;
        }
        desplazGuardadas = Mth.clamp(desplazGuardadas, 0, Math.max(0, lista.size() - GUARD_FILAS));
        for (int f = 0; f < GUARD_FILAS && f + desplazGuardadas < lista.size(); f++) {
            Configuraciones.Guardada c = lista.get(f + desplazGuardadas);
            int y = guiTop + GUARD_Y + f * GUARD_FILA;
            g.fill(x, y, x + w, y + GUARD_FILA - 2, CAMPO_BORDE);
            g.fill(x + 1, y + 1, x + w - 1, y + GUARD_FILA - 3, CAMPO);
            if (renombrando == f + desplazGuardadas && campoRenombrar != null) {
                campoRenombrar.setX(x + 4);
                campoRenombrar.setY(y + 4);
                campoRenombrar.render(g, mx, my, 0);
            } else {
                g.drawString(font, font.plainSubstrByWidth(c.nombre(), w - 106), x + 6, y + 6, 0xFFFFFF, false);
            }
            String[] iconos = {"\u2714", "\u2302", "\u270E", "\u2715"}; // usar, por defecto (casa), renombrar, borrar
            for (int k = 0; k < 4; k++) {
                int[] r = botonGuardada(f, k);
                boolean sobre = dentro(mx, my, r[0], r[1], r[2], r[3]);
                int fondo = k == 3 ? (sobre ? 0xFFB33A3A : 0xFF6B3030) : sobre ? 0xFFE4B763 : 0xFF8A6A30;
                g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], fondo);
                textoCentrado(g, iconos[k], r[0], r[1], r[2], r[3], k == 3 ? 0xFFFFFF : 0x1A1A1A, false);
            }
        }
    }

    /** Boton k (0 usar, 1 por defecto, 2 renombrar, 3 borrar) de la fila f visible: {x, y, w, h}. */
    private int[] botonGuardada(int f, int k) {
        int x = guiLeft + ANCHO - 10 - (4 - k) * 23, y = guiTop + GUARD_Y + f * GUARD_FILA + 3;
        return new int[] {x, y, 21, 14};
    }

    private void terminarRenombrar() {
        List<Configuraciones.Guardada> lista = Configuraciones.de(baja);
        if (renombrando >= 0 && renombrando < lista.size() && campoRenombrar != null && !campoRenombrar.getValue().isBlank())
            Configuraciones.renombrar(lista.get(renombrando), campoRenombrar.getValue().strip());
        renombrando = -1;
        campoRenombrar = null;
    }

    private boolean clicGuardadas(double mx, double my) {
        List<Configuraciones.Guardada> lista = Configuraciones.de(baja);
        if (renombrando >= 0 && campoRenombrar != null
                && dentro(mx, my, campoRenombrar.getX(), campoRenombrar.getY(), campoRenombrar.getWidth(), campoRenombrar.getHeight()))
            return campoRenombrar.mouseClicked(mx, my, 0);
        terminarRenombrar();
        for (int f = 0; f < GUARD_FILAS && f + desplazGuardadas < lista.size(); f++)
            for (int k = 0; k < 4; k++) {
                int[] r = botonGuardada(f, k);
                if (!dentro(mx, my, r[0], r[1], r[2], r[3]))
                    continue;
                Configuraciones.Guardada c = lista.get(f + desplazGuardadas);
                ConfigSemaforo config = new ConfigSemaforo();
                config.cargar(c.config());
                if (k == 0) {        // usar ahora en este semaforo
                    cargarConfig(config);
                } else if (k == 1) { // la que tendran los semaforos que coloques
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(new GuardarDefecto(baja ? "semaforo_bajo_defecto" : "semaforo_defecto", config.guardar()));
                    botonDefecto.green = true;
                    ticksGuardado = 40;
                } else if (k == 2) { // renombrar: campo de texto en el sitio del nombre (Intro para acabar)
                    renombrando = f + desplazGuardadas;
                    campoRenombrar = new EditBox(font, 0, 0, ANCHO - 16 - 104, 12, Component.empty());
                    campoRenombrar.setMaxLength(32);
                    campoRenombrar.setValue(c.nombre());
                    campoRenombrar.setFocused(true);
                } else {
                    Configuraciones.quitar(c);
                }
                sonido();
                return true;
            }
        return false;
    }

    // ------------------------------------------------------------------------------------------ estilo

    /** Colores 1 y 2: muestra de COLOR_ANCHO y, si no es el de siempre, una cruz para volver a el. */
    private static final int COLOR_ANCHO = 50, COLOR_PASO = 71;

    private int colorX(int k) {
        return guiLeft + EST_X + k * COLOR_PASO;
    }

    /** Ajustes de la columna izquierda: cada fila a su altura (las que no tocan no se dibujan). */
    private int filaEstilo(int fila) {
        return guiTop + EST_FILAS[fila];
    }

    private boolean hayCuartaAltura() {
        return !baja && cuartaAparte;
    }

    private void dibujarEstilo(GuiGraphics g, int mx, int my) {
        int x = guiLeft + EST_X;
        // modelo: desplegable
        int y = filaEstilo(F_MODELO);
        g.drawString(font, Component.translatable("bettertrainsignals.ventana.estilo"), x, y - 10, 0xD0D0D0, false);
        int enLista = baja && estilo == Estilos.POSICION_DER ? Estilos.POSICION : estilo;
        campo(g, x, y, EST_ANCHO, OPC_ALTO, Estilos.nombre(baja, enLista), menuEstilo || dentro(mx, my, x, y, EST_ANCHO, OPC_ALTO));
        // viseras (alto) o lado de la luz suelta (baja de posicion)
        y = filaEstilo(F_VISERAS);
        if (!baja) {
            botonCiclo(g, x, y, EST_ANCHO, OPC_ALTO, Component.translatable("bettertrainsignals.ventana.viseras",
                    Component.translatable("bettertrainsignals.ventana.viseras." + visera)),
                    dentro(mx, my, x, y, EST_ANCHO, OPC_ALTO));
        } else if (estilo == Estilos.POSICION || estilo == Estilos.POSICION_DER) {
            for (int k = 0; k < 2; k++) {
                int bx = x + k * (EST_ANCHO / 2 + 1);
                boolean elegido = (k == 0) == (estilo == Estilos.POSICION);
                opcion(g, bx, y, EST_ANCHO / 2 - 1, OPC_ALTO, Component.translatable(k == 0
                        ? "bettertrainsignals.ventana.lado.izquierda" : "bettertrainsignals.ventana.lado.derecha"),
                        elegido, dentro(mx, my, bx, y, EST_ANCHO / 2 - 1, OPC_ALTO));
            }
        }
        // colores: 1 el cuerpo y 2 el borde blanco, uno al lado del otro (clic: cambiar; cruz: el de siempre)
        int sy = filaEstilo(F_COLORES);
        g.drawString(font, Component.translatable("bettertrainsignals.ventana.colores"), x, sy - 10, 0xD0D0D0, false);
        for (int k = 0; k < 2; k++) {
            int cx0 = colorX(k), color = k == 0 ? colorCuerpo : colorBorde;
            boolean sobre = dentro(mx, my, cx0, sy, COLOR_ANCHO, CELDA);
            g.fill(cx0, sy, cx0 + COLOR_ANCHO, sy + CELDA, sobre ? 0xFFFFFFFF : CAMPO_BORDE);
            g.fill(cx0 + 1, sy + 1, cx0 + COLOR_ANCHO - 1, sy + CELDA - 1, 0xFF000000 | color);
            int luz = ((color >> 16 & 0xFF) + (color >> 8 & 0xFF) + (color & 0xFF)) / 3;
            textoCentrado(g, String.valueOf(k + 1), cx0, sy, COLOR_ANCHO, CELDA, luz > 140 ? 0x202020 : 0xFFFFFF, false);
            if (!colorDeSiempre(k)) { // volver al de siempre
                int bx = cx0 + COLOR_ANCHO + 1;
                boolean sobreQuitar = dentro(mx, my, bx, sy, CELDA, CELDA);
                g.fill(bx, sy, bx + CELDA, sy + CELDA, CAMPO_BORDE);
                g.fill(bx + 1, sy + 1, bx + CELDA - 1, sy + CELDA - 1, sobreQuitar ? 0xFFB33A3A : 0xFF6B6B6B);
                cruz(g, bx + 6, sy + 6, 6, 0xFFFFFFFF);
            }
        }
        // dar luz alrededor (como una antorcha): por defecto no
        y = filaEstilo(F_DA_LUZ);
        opcion(g, x, y, EST_ANCHO, OPC_ALTO, Component.translatable("bettertrainsignals.ventana.da_luz",
                Component.translatable(daLuz ? "options.on" : "options.off")), daLuz, dentro(mx, my, x, y, EST_ANCHO, OPC_ALTO));
        if (!baja) { // cuarta luz aparte (solo cuenta con 4 luces) y su altura
            y = filaEstilo(F_CUARTA);
            opcion(g, x, y, EST_ANCHO, OPC_ALTO, Component.translatable("bettertrainsignals.ventana.cuarta_aparte",
                    Component.translatable(cuartaAparte ? "options.on" : "options.off")), cuartaAparte,
                    dentro(mx, my, x, y, EST_ANCHO, OPC_ALTO));
            if (hayCuartaAltura())
                dibujarPasos(g, mx, my, x, filaEstilo(F_CUARTA_ALTURA), EST_ANCHO,
                        Component.translatable("bettertrainsignals.ventana.cuarta_altura",
                                (cuartaAltura > 0 ? "+" : "") + cuartaAltura).getString(),
                        cuartaAltura > ConfigSemaforo.CUARTA_ALTURA_MIN, cuartaAltura < ConfigSemaforo.CUARTA_ALTURA_MAX,
                        cuartaAltura != 0);
        }

        // derecha: solo la vista previa, en grande
        int vx = guiLeft + PREV_X, vy = guiTop + PREV_Y;
        g.fill(vx, vy, vx + PREV_ANCHO, vy + PREV_ALTO, CAMPO_BORDE);
        g.fill(vx + 1, vy + 1, vx + PREV_ANCHO - 1, vy + PREV_ALTO - 1, 0xFF2E3033);
        g.enableScissor(vx + 1, vy + 1, vx + PREV_ANCHO - 1, vy + PREV_ALTO - 1);
        vistaSemaforo(g, vx + PREV_ANCHO / 2, vy + PREV_ALTO / 2);
        g.disableScissor();
    }

    /** Valor con un boton a cada lado para bajarlo o subirlo: [<] valor [>] (como el ajuste lateral). */
    private void dibujarPasos(GuiGraphics g, int mx, int my, int x, int y, int w, String valor, boolean menos,
                              boolean mas, boolean destacado) {
        g.fill(x, y, x + w, y + OPC_ALTO, CAMPO_BORDE);
        g.fill(x + 1, y + 1, x + w - 1, y + OPC_ALTO - 1, CAMPO);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, CAMPO_LUZ);
        for (int lado = -1; lado <= 1; lado += 2) {
            int bx = lado < 0 ? x : x + w - OPC_ALTO;
            boolean activo = lado < 0 ? menos : mas;
            boolean encima = activo && dentro(mx, my, bx, y, OPC_ALTO, OPC_ALTO);
            g.fill(bx + 1, y + 1, bx + OPC_ALTO - 1, y + OPC_ALTO - 1, encima ? CAMPO_ENCIMA : 0xFF2C2C2C);
            int color = !activo ? 0xFF555555 : encima ? 0xFFFFFFFF : 0xFFB0B0B0;
            int cx = bx + OPC_ALTO / 2, cy = y + OPC_ALTO / 2;
            for (int i = 0; i < 4; i++) { // triangulito con la punta hacia el lado
                int col = cx + lado * (2 - i);
                g.fill(col, cy - i, col + 1, cy + i + 1, color);
            }
        }
        textoCentrado(g, valor, x, y, w, OPC_ALTO, destacado ? LATON : 0xFFFFFF, false);
    }

    /** -1 o +1 si el clic cae en uno de los botones de dibujarPasos (y se puede), 0 si no. */
    private int clicPasos(double mx, double my, int x, int y, int w, boolean menos, boolean mas) {
        if (menos && dentro(mx, my, x, y, OPC_ALTO, OPC_ALTO))
            return -1;
        if (mas && dentro(mx, my, x + w - OPC_ALTO, y, OPC_ALTO, OPC_ALTO))
            return 1;
        return 0;
    }

    /** Desplegable de modelos, debajo de su campo. */
    private int[] rectMenuEstilo() {
        int y = filaEstilo(F_MODELO) + OPC_ALTO;
        return new int[] {guiLeft + EST_X, y, EST_ANCHO, estilosEnLista() * OPCION_ALTO + 2};
    }

    private void dibujarMenuEstilo(GuiGraphics g, int mx, int my) {
        int[] r = rectMenuEstilo();
        caja(g, r[0], r[1], r[2], r[3]);
        int actual = baja && estilo == Estilos.POSICION_DER ? Estilos.POSICION : estilo;
        for (int e = 0; e < estilosEnLista(); e++) {
            int oy = r[1] + 1 + e * OPCION_ALTO;
            if (dentro(mx, my, r[0] + 1, oy, r[2] - 2, OPCION_ALTO))
                g.fill(r[0] + 1, oy, r[0] + r[2] - 1, oy + OPCION_ALTO, MENU_ENCIMA);
            g.drawString(font, Estilos.nombre(baja, e), r[0] + 5, oy + 3, e == actual ? LATON : 0xFFFFFF, false);
        }
    }

    private boolean clicMenuEstilo(double mx, double my) {
        int[] r = rectMenuEstilo();
        if (dentro(mx, my, r[0], r[1] + 1, r[2], r[3] - 2)) {
            int e = ((int) my - r[1] - 1) / OPCION_ALTO;
            if (e >= 0 && e < estilosEnLista() && e != estilo && !(baja && e == Estilos.POSICION && estilo == Estilos.POSICION_DER))
                cambiarEstilo(e);
            sonido();
        }
        cerrarVentanitas();
        return true;
    }

    /** El semaforo con el estilo y las texturas escogidas, con las luces de sus colores, girando poco a poco. */
    private void vistaSemaforo(GuiGraphics g, int cx, int cy) {
        SemaforoBlock bloque = baja ? ModBlocks.SEMAFORO_BAJO.get() : ModBlocks.SEMAFORO.get();
        BlockState estado = bloque.defaultBlockState().setValue(SemaforoBlock.ESTILO, estilo)
                .setValue(SemaforoBlock.FACING, Direction.NORTH).setValue(SemaforoBlock.VISERA, visera);
        if (!baja)
            estado = estado.setValue(SemaforoBlock.LUCES, aparte() ? 3 : Mth.clamp(luces.size(), ConfigSemaforo.MIN_LUCES, ConfigSemaforo.MAX_LUCES));
        ModelData datos = ModelData.EMPTY;
        float escala = baja ? 80 : 52, alto = baja ? 0.5f : 1.1f;
        if (!baja) { // centrada en el semaforo: de arriba de la cabeza a lo mas bajo (la cuarta aparte, si va)
            float e0 = bloque.escalaModelo() / 16, paso = Estilos.ALTO.get(estilo).paso();
            float arriba = 27.5f * e0;
            float abajo = (aparte() ? 22.5f + bloque.posicionCuartaAparte(estilo, cuartaAltura)[1] - 5.5f
                    : 22.5f - paso * (Mth.clamp(luces.size(), 2, 4) - 1) - 5.5f) * e0;
            alto = (arriba + abajo) / 2;
            escala = Math.min(58, (PREV_ALTO - 24) / (arriba - abajo));
        }
        float giro = 200 + (float) Math.sin(Util.getMillis() / 2500.0) * 35;
        PoseStack ms = g.pose();
        ms.pushPose();
        ms.translate(cx, cy, 150);
        ms.scale(escala, -escala, escala);
        ms.mulPose(Axis.XP.rotationDegrees(12));
        ms.mulPose(Axis.YP.rotationDegrees(giro));
        ms.translate(-0.5, -alto, -0.5);
        Lighting.setupFor3DItems();
        var vc = g.bufferSource().getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        SemaforoRenderer.pintarConDatos(ms, vc, Minecraft.getInstance().getBlockRenderer().getBlockModel(estado), estado,
                datos, colorCuerpo, colorBorde, LightTexture.FULL_BRIGHT);
        // luces encendidas con su color, en su sitio (como las pinta el renderer)
        float e = bloque.escalaModelo();
        ms.translate(0.5, 0, 0.5);
        ms.scale(e, e, e);
        ms.translate(-0.5, 0, -0.5);
        for (int i = 0; i < luces.size(); i++) {
            boolean suelta = aparte() && i == 3;
            float[] d = suelta ? bloque.posicionCuartaAparte(estilo, cuartaAltura) : bloque.desplazamientoLuz(estilo, i);
            ms.pushPose();
            ms.translate(d[0] / 16, d[1] / 16, suelta ? d[2] / 16 : 0);
            if (suelta)
                SemaforoRenderer.pintarTintado(ms, vc, Minecraft.getInstance().getModelManager()
                        .getModel(SemaforoRenderer.modeloCuarta(estilo, visera)), colorCuerpo, colorBorde, LightTexture.FULL_BRIGHT);
            int c = luces.get(i).color;
            SemaforoRenderer.pintarFoco(ms, vc, (c >> 16 & 0xFF) / 255f, (c >> 8 & 0xFF) / 255f, (c & 0xFF) / 255f);
            ms.popPose();
        }
        g.flush();
        ms.popPose();
    }

    private int estilosEnLista() {
        return baja ? Estilos.BAJO_EN_LISTA : Estilos.CUANTOS;
    }

    private boolean colorDeSiempre(int k) {
        return k == 0 ? colorCuerpo == ConfigSemaforo.COLOR_CUERPO : colorBorde == ConfigSemaforo.COLOR_BORDE;
    }

    private void cambiarEstilo(int e) {
        if (e == estilo)
            return;
        estilo = e;
        if (baja) { // cada estilo de la baja tiene sus focos: se ponen sus luces
            luces.clear();
            for (ConfigSemaforo.Luz l : Estilos.BAJO.get(e).porDefecto())
                luces.add(new Luz(l));
        }
    }

    private boolean clicEstilo(double mx, double my, int boton) {
        int x = guiLeft + EST_X;
        if (dentro(mx, my, x, filaEstilo(F_MODELO), EST_ANCHO, OPC_ALTO)) {
            cerrarVentanitas();
            menuEstilo = true;
            sonido();
            return true;
        }
        int y = filaEstilo(F_VISERAS);
        if (!baja && dentro(mx, my, x, y, EST_ANCHO, OPC_ALTO)) {
            visera = (visera + (boton == 1 ? 2 : 1)) % 3;
            sonido();
            return true;
        }
        if (baja && (estilo == Estilos.POSICION || estilo == Estilos.POSICION_DER))
            for (int k = 0; k < 2; k++)
                if (dentro(mx, my, x + k * (EST_ANCHO / 2 + 1), y, EST_ANCHO / 2 - 1, OPC_ALTO)) {
                    // mismo semaforo al reves: se conservan las luces
                    estilo = k == 0 ? Estilos.POSICION : Estilos.POSICION_DER;
                    sonido();
                    return true;
                }
        int sy = filaEstilo(F_COLORES);
        for (int k = 0; k < 2; k++) {
            if (dentro(mx, my, colorX(k), sy, COLOR_ANCHO, CELDA)) {
                abrirSelector(k == 0 ? SELECTOR_CUERPO : SELECTOR_BORDE);
                sonido();
                return true;
            }
            if (!colorDeSiempre(k) && dentro(mx, my, colorX(k) + COLOR_ANCHO + 1, sy, CELDA, CELDA)) {
                if (k == 0)
                    colorCuerpo = ConfigSemaforo.COLOR_CUERPO;
                else
                    colorBorde = ConfigSemaforo.COLOR_BORDE;
                sonido();
                return true;
            }
        }
        if (dentro(mx, my, x, filaEstilo(F_DA_LUZ), EST_ANCHO, OPC_ALTO)) {
            daLuz = !daLuz;
            sonido();
            return true;
        }
        if (!baja && dentro(mx, my, x, filaEstilo(F_CUARTA), EST_ANCHO, OPC_ALTO)) {
            cuartaAparte = !cuartaAparte;
            sonido();
            return true;
        }
        if (hayCuartaAltura()) {
            int d = clicPasos(mx, my, x, filaEstilo(F_CUARTA_ALTURA), EST_ANCHO,
                    cuartaAltura > ConfigSemaforo.CUARTA_ALTURA_MIN, cuartaAltura < ConfigSemaforo.CUARTA_ALTURA_MAX);
            if (d != 0) {
                cuartaAltura += d;
                sonido();
                return true;
            }
        }
        return false;
    }

    private List<Component> ayudaEstilo(int mx, int my) {
        List<Component> lineas = new ArrayList<>();
        int x = guiLeft + EST_X, sy = filaEstilo(F_COLORES);
        if (dentro(mx, my, x, filaEstilo(F_DA_LUZ), EST_ANCHO, OPC_ALTO)) {
            lineas.add(Component.translatable("bettertrainsignals.ventana.da_luz.info").withStyle(ChatFormatting.GRAY));
        } else if (!baja && dentro(mx, my, x, filaEstilo(F_CUARTA), EST_ANCHO, OPC_ALTO)) {
            lineas.add(Component.translatable("bettertrainsignals.ventana.cuarta_aparte.info").withStyle(ChatFormatting.GRAY));
            if (luces.size() < ConfigSemaforo.MAX_LUCES)
                lineas.add(Component.translatable("bettertrainsignals.ventana.cuarta_aparte.cuatro").withStyle(ChatFormatting.YELLOW));
        } else if (hayCuartaAltura() && dentro(mx, my, x, filaEstilo(F_CUARTA_ALTURA), EST_ANCHO, OPC_ALTO)) {
            lineas.add(Component.translatable("bettertrainsignals.ventana.cuarta_altura.info").withStyle(ChatFormatting.GRAY));
        } else {
            for (int k = 0; k < 2; k++) {
                if (dentro(mx, my, colorX(k), sy, COLOR_ANCHO, CELDA)) {
                    lineas.add(Component.translatable("bettertrainsignals.ventana.color" + (k + 1)));
                    lineas.add(Component.translatable("bettertrainsignals.ventana.color" + (k + 1) + ".info").withStyle(ChatFormatting.GRAY));
                } else if (!colorDeSiempre(k) && dentro(mx, my, colorX(k) + COLOR_ANCHO + 1, sy, CELDA, CELDA)) {
                    lineas.add(Component.translatable("bettertrainsignals.ventana.color.quitar"));
                }
            }
        }
        return lineas;
    }

    // ------------------------------------------------------------------------------------------ baliza

    private void dibujarBaliza(GuiGraphics g, int mx, int my) {
        int vx = guiLeft + VISTA_X, vy = guiTop + VISTA_Y;
        g.fill(vx, vy, vx + VISTA_ANCHO, vy + VISTA_ALTO, CAMPO_BORDE);
        g.fill(vx + 1, vy + 1, vx + VISTA_ANCHO - 1, vy + VISTA_ALTO - 1, 0xFF2E3033);
        g.enableScissor(vx + 1, vy + 1, vx + VISTA_ANCHO - 1, vy + VISTA_ALTO - 1);
        vistaBaliza(g, vx + VISTA_ANCHO / 2, vy + VISTA_ALTO / 2);
        g.disableScissor();
        dibujarLateral(g, mx, my);

        int x = guiLeft + OPC_X;
        g.drawString(font, Component.translatable("bettertrainsignals.ventana.tipo_baliza"), x, guiTop + TIPO_Y - 11,
                0xD0D0D0, false);
        for (Baliza.Tipo t : Baliza.Tipo.values()) {
            int y = guiTop + TIPO_Y + t.ordinal() * (OPC_ALTO + 2);
            opcion(g, x, y, OPC_ANCHO, OPC_ALTO, t.nombre(), t == baliza, dentro(mx, my, x, y, OPC_ANCHO, OPC_ALTO));
        }

        int y0 = guiTop + MAT_Y;
        List<ResourceLocation> opciones = Baliza.opciones(baliza);
        if (opciones.isEmpty()) {
            List<FormattedCharSequence> lineas = font.split(Component.translatable("bettertrainsignals.baliza."
                    + baliza.name().toLowerCase(Locale.ROOT) + ".info"), OPC_ANCHO);
            for (int i = 0; i < lineas.size(); i++)
                g.drawString(font, lineas.get(i), x, y0 - 11 + i * 10, 0x8A8A8A, false);
            return;
        }
        g.drawString(font, Component.translatable(baliza == Baliza.Tipo.PEQUENA ? "bettertrainsignals.ventana.metal"
                : "bettertrainsignals.ventana.material"), x, y0 - 11, 0xD0D0D0, false);
        ResourceLocation elegido = baliza == Baliza.Tipo.PEQUENA ? metal : material;
        for (int i = 0; i < opciones.size(); i++) {
            int cx = x + (i % MAT_COLUMNAS) * CELDA, cy = y0 + (i / MAT_COLUMNAS) * CELDA;
            boolean encima = dentro(mx, my, cx, cy, CELDA, CELDA);
            g.fill(cx, cy, cx + CELDA, cy + CELDA, opciones.get(i).equals(elegido) ? LATON : encima ? 0xFFFFFFFF : CAMPO_BORDE);
            g.fill(cx + 1, cy + 1, cx + CELDA - 1, cy + CELDA - 1, encima ? CAMPO_ENCIMA : CAMPO);
            g.renderItem(icono(opciones.get(i)), cx + 1, cy + 1);
        }
    }

    private static ItemStack icono(ResourceLocation bloque) {
        return new ItemStack(BuiltInRegistries.ITEM.get(bloque));
    }

    /** La baliza escogida en 3D, girando poco a poco. */
    private void vistaBaliza(GuiGraphics g, int cx, int cy) {
        PoseStack ms = g.pose();
        float escala = baliza == Baliza.Tipo.NORMAL ? 38 : baliza == Baliza.Tipo.PEQUENA ? 50 : 62;
        float giro = Util.getMillis() % 16000L / 16000f * 360;
        ms.pushPose();
        ms.translate(cx, cy, 150);
        ms.scale(escala, -escala, escala);
        ms.mulPose(Axis.XP.rotationDegrees(30));
        ms.mulPose(Axis.YP.rotationDegrees(giro));
        ms.translate(-0.5, -0.1, -0.5);
        Lighting.setupFor3DItems();
        SemaforoRenderer.pintarBaliza(ms, g.bufferSource().getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS)),
                baliza, baliza == Baliza.Tipo.PEQUENA ? metal : material, false, LightTexture.FULL_BRIGHT);
        g.flush();
        ms.popPose();
    }

    /** Ajuste lateral, debajo de la vista previa: [<] valor [>]. */
    private void dibujarLateral(GuiGraphics g, int mx, int my) {
        int x = guiLeft + VISTA_X, y = guiTop + LATERAL_Y;
        g.drawString(font, Component.translatable("bettertrainsignals.ventana.lateral"), x, y - 11, 0xD0D0D0, false);
        g.fill(x, y, x + VISTA_ANCHO, y + OPC_ALTO, CAMPO_BORDE);
        g.fill(x + 1, y + 1, x + VISTA_ANCHO - 1, y + OPC_ALTO - 1, CAMPO);
        g.fill(x + 1, y + 1, x + VISTA_ANCHO - 1, y + 2, CAMPO_LUZ);
        for (int lado = -1; lado <= 1; lado += 2) {
            int bx = lado < 0 ? x : x + VISTA_ANCHO - OPC_ALTO;
            boolean activo = lado < 0 ? lateral > -Baliza.MAX_LATERAL : lateral < Baliza.MAX_LATERAL;
            boolean encima = activo && dentro(mx, my, bx, y, OPC_ALTO, OPC_ALTO);
            g.fill(bx + 1, y + 1, bx + OPC_ALTO - 1, y + OPC_ALTO - 1, encima ? CAMPO_ENCIMA : 0xFF2C2C2C);
            int color = !activo ? 0xFF555555 : encima ? 0xFFFFFFFF : 0xFFB0B0B0;
            int cx = bx + OPC_ALTO / 2, cy = y + OPC_ALTO / 2;
            for (int i = 0; i < 4; i++) { // triangulito con la punta hacia el lado
                int col = cx + lado * (2 - i);
                g.fill(col, cy - i, col + 1, cy + i + 1, color);
            }
        }
        String valor = (lateral > 0 ? "+" : "") + lateral + " px";
        textoCentrado(g, valor, x, y, VISTA_ANCHO, OPC_ALTO, lateral == 0 ? 0xFFFFFF : LATON, false);
    }

    /** Boton que va cambiando de valor (clic: siguiente, clic derecho: anterior): gris claro y con flechitas. */
    private void botonCiclo(GuiGraphics g, int x, int y, int w, int h, Component texto, boolean encima) {
        g.fill(x, y, x + w, y + h, CAMPO_BORDE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, encima ? 0xFF7A808A : 0xFF5E646D);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF8E949D);
        int cy = y + h / 2;
        for (int i = 0; i < 3; i++) { // flechitas a los lados: se puede ir adelante y atras
            g.fill(x + 4 + i, cy - i, x + 5 + i, cy + i + 1, 0xFFE0E0E0);
            g.fill(x + w - 5 - i, cy - i, x + w - 4 - i, cy + i + 1, 0xFFE0E0E0);
        }
        String t = font.plainSubstrByWidth(texto.getString(), w - 22);
        textoCentrado(g, t, x, y, w, h, 0xFFFFFF, false);
    }

    /** Opcion de una lista (sin flechita): la escogida con borde y texto de laton. */
    private void opcion(GuiGraphics g, int x, int y, int w, int h, Component texto, boolean elegida, boolean encima) {
        g.fill(x, y, x + w, y + h, elegida ? LATON : CAMPO_BORDE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, encima ? CAMPO_ENCIMA : CAMPO);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, CAMPO_LUZ);
        // si no cabe, se encoge un poco (y si aun asi no cabe, se corta)
        int disponible = w - 10, ancho = font.width(texto);
        float escala = ancho > disponible ? Math.max(0.75f, disponible / (float) ancho) : 1;
        g.pose().pushPose();
        g.pose().translate(x + 5, y + (h - 8 * escala) / 2f, 0);
        g.pose().scale(escala, escala, 1);
        FormattedCharSequence recortado = Language.getInstance().getVisualOrder(
                font.substrByWidth(texto, (int) (disponible / escala)));
        g.drawString(font, recortado, 0, 0, elegida ? LATON : 0xFFFFFF, false);
        g.pose().popPose();
    }

    private boolean clicBaliza(double mx, double my) {
        int lx = guiLeft + VISTA_X, ly = guiTop + LATERAL_Y;
        if (dentro(mx, my, lx, ly, OPC_ALTO, OPC_ALTO) && lateral > -Baliza.MAX_LATERAL
                || dentro(mx, my, lx + VISTA_ANCHO - OPC_ALTO, ly, OPC_ALTO, OPC_ALTO) && lateral < Baliza.MAX_LATERAL) {
            lateral += mx < lx + VISTA_ANCHO / 2 ? -1 : 1;
            sonido();
            return true;
        }
        int x = guiLeft + OPC_X;
        for (Baliza.Tipo t : Baliza.Tipo.values())
            if (dentro(mx, my, x, guiTop + TIPO_Y + t.ordinal() * (OPC_ALTO + 2), OPC_ANCHO, OPC_ALTO)) {
                baliza = t;
                sonido();
                return true;
            }
        int i = materialBajo(mx, my);
        if (i < 0)
            return false;
        if (baliza == Baliza.Tipo.PEQUENA)
            metal = Baliza.METALES.get(i);
        else
            material = Baliza.MATERIALES.get(i);
        sonido();
        return true;
    }

    private int materialBajo(double mx, double my) {
        int x = guiLeft + OPC_X, y0 = guiTop + MAT_Y;
        int n = Baliza.opciones(baliza).size();
        for (int i = 0; i < n; i++)
            if (dentro(mx, my, x + (i % MAT_COLUMNAS) * CELDA, y0 + (i / MAT_COLUMNAS) * CELDA, CELDA, CELDA))
                return i;
        return -1;
    }

    private boolean dentroLuz(double mx, double my, int i) {
        int dx = (int) mx - luzX(i), dy = (int) my - luzY(i);
        return dx * dx + dy * dy <= (RADIO_LUZ + 2) * (RADIO_LUZ + 2);
    }

    private void dibujarSilueta(GuiGraphics g, int mx, int my, int resaltada) {
        if (baja && estilo == 0) {
            dibujarSiluetaBaja(g, resaltada);
            return;
        }
        if (baja) {
            dibujarSiluetaGenerica(g, resaltada);
            return;
        }
        int cx = luzX(0), arriba = guiTop + SIL_Y, abajo = placaAbajo();

        String id = Estilos.ALTO.get(estilo).id();
        // mastil por detras (en los discos sube por detras de todos: es lo que los aguanta)
        int mastil = id.equals("discos") ? luzY(0) : abajo;
        rectC(g, cx, 8, mastil, guiTop + PIE_Y - 3, POSTE);
        g.fill(cx + 5, mastil, cx + 9, guiTop + PIE_Y - 3, POSTE_SOMBRA);

        if (estilo == 0) { // placa escalonada como el modelo: 6 px de ancho entero, y dos escalones a cada lado
            for (int capa = 0; capa < 2; capa++) {
                int borde = capa == 0 ? 1 : 0, color = capa == 0 ? PLACA_BORDE : PLACA;
                for (int k = 0; k < 3; k++) {
                    int media = (3 + k) * ESCALA, recorte = k * ESCALA;
                    rectC(g, cx, media + borde, arriba + recorte - borde, abajo - recorte + borde, color);
                }
            }
        } else if (id.equals("discos")) { // un disco con borde blanco por luz, unidos por el mastil
            for (int i = 0; i < enCabeza(); i++) {
                disco(g, cx, luzY(i), RADIO_LUZ + 7, 0xFFDADADA);
                disco(g, cx, luzY(i), RADIO_LUZ + 6, PLACA);
            }
        } else { // panel (con borde blanco), caja o caja estrecha
            int media = id.equals("panel") ? 18 : id.equals("caja") ? 14 : 12;
            rectC(g, cx, media + 1, arriba - 1, abajo + 1, id.equals("panel") ? 0xFFDADADA : PLACA_BORDE);
            rectC(g, cx, media, arriba, abajo, PLACA);
        }

        if (aparte()) { // la placa octogonal de la cuarta luz, con su borde (en el juego va adelantada)
            disco(g, cx, luzY(3), RADIO_CUARTA, 0xFFDADADA);
            disco(g, cx, luzY(3), RADIO_CUARTA - 2, PLACA);
        }
        for (int i = 0; i < luces.size(); i++) {
            Luz l = luces.get(i);
            int cy = luzY(i);
            if (i == resaltada || i == menuPaleta || i == luzDe(menuIndicacion) || i == menuOpciones)
                disco(g, cx, cy, RADIO_LUZ + 3, 0xFFFFFFFF);
            disco(g, cx, cy, RADIO_LUZ + 2, VISERA);
            boolean apagada = l.siempreApagada();
            disco(g, cx, cy, RADIO_LUZ, 0xFF000000 | (apagada ? oscurecer(l.color, 0.3f) : l.color));
            g.fill(cx - 5, cy - 5, cx - 3, cy - 3, 0x88FFFFFF); // brillo del cristal (sin tocar el numero)
            numeroCentrado(g, i, cx - RADIO_LUZ, cy - RADIO_LUZ, 2 * RADIO_LUZ + 1, apagada ? oscurecer(l.color, 0.3f) : l.color);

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
            boolean encima = dentro(mx, my, bx, by, 15, 15);
            g.fill(bx, by, bx + 15, by + 15, CAMPO_BORDE);
            g.fill(bx + 1, by + 1, bx + 14, by + 14, encima ? 0xFF3E8E41 : 0xFF6B6B6B);
            g.fill(bx + 3, by + 6, bx + 12, by + 9, 0xFFFFFFFF);
            g.fill(bx + 6, by + 3, bx + 9, by + 12, 0xFFFFFFFF);
        }
    }

    /** Senal baja de los otros estilos: un cuerpo negro alrededor de sus focos y un pie o base de hormigon. */
    private void dibujarSiluetaGenerica(GuiGraphics g, int resaltada) {
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y0 = Integer.MAX_VALUE, y1 = Integer.MIN_VALUE;
        for (int i = 0; i < luces.size(); i++) {
            x0 = Math.min(x0, luzX(i));
            x1 = Math.max(x1, luzX(i));
            y0 = Math.min(y0, luzY(i));
            y1 = Math.max(y1, luzY(i));
        }
        int m = RADIO_LUZ + 6, suelo = guiTop + SIL_Y + 16 * ESCALA;
        rectC(g, guiLeft + SIL_X, 24, y1 + m, suelo, HORMIGON);
        boolean conBorde = Estilos.BAJO.get(estilo).id().equals("dos");
        g.fill(x0 - m - 1, y0 - m - 1, x1 + m + 2, y1 + m + 2, conBorde ? 0xFFDADADA : PLACA_BORDE);
        g.fill(x0 - m, y0 - m, x1 + m + 1, y1 + m + 1, PLACA);
        dibujarFocosBajos(g, resaltada);
    }

    private void dibujarFocosBajos(GuiGraphics g, int resaltada) {
        for (int i = 0; i < luces.size(); i++) {
            Luz l = luces.get(i);
            int lx = luzX(i), ly = luzY(i);
            if (i == resaltada || i == menuPaleta || i == luzDe(menuIndicacion) || i == menuOpciones)
                disco(g, lx, ly, RADIO_LUZ + 3, 0xFFFFFFFF);
            disco(g, lx, ly, RADIO_LUZ + 2, VISERA);
            boolean apagada = l.siempreApagada();
            disco(g, lx, ly, RADIO_LUZ, 0xFF000000 | (apagada ? oscurecer(l.color, 0.3f) : l.color));
            g.fill(lx - 5, ly - 5, lx - 3, ly - 3, 0x88FFFFFF);
            numeroCentrado(g, i, lx - RADIO_LUZ, ly - RADIO_LUZ, 2 * RADIO_LUZ + 1, apagada ? oscurecer(l.color, 0.3f) : l.color);
        }
    }

    /** Senal baja de frente: dado de hormigon, soporte y 2 cuerpos negros de 2 focos (4 px por px del modelo). */
    private void dibujarSiluetaBaja(GuiGraphics g, int resaltada) {
        int cx = guiLeft + SIL_X, arriba = guiTop + SIL_Y;
        // dado (y 0..3 del modelo), soporte (3..4) y placa del numero
        rectC(g, cx, 26, arriba + 52, arriba + 64, HORMIGON);
        g.fill(cx + 15, arriba + 52, cx + 27, arriba + 64, HORMIGON_SOMBRA);
        rectC(g, cx, 28, arriba + 48, arriba + 52, SOPORTE);
        rectC(g, cx, 14, arriba + 54, arriba + 62, 0xFF16171A);
        // cuerpos (x 1.5..7.5 y 8.5..14.5, y 4..16)
        for (int lado = -1; lado <= 1; lado += 2) { // cada cuerpo centrado en su columna de luces (cx -+ 14)
            rectC(g, cx + lado * 14, 12, arriba, arriba + 48, PLACA_BORDE);
            rectC(g, cx + lado * 14, 11, arriba + 1, arriba + 47, PLACA);
        }
        dibujarFocosBajos(g, resaltada);
    }

    /**
     * Columna de la derecha: por cada luz, un recuadro difuminado con su numero (el mismo que lleva la bombilla), su
     * color, sus opciones y sus funciones de mas a menos prioridad (flechas para subirlas y bajarlas, quitar, y un +
     * en la ultima para anadir otra). Las de redstone llevan al lado de donde sale la senal (cable o frecuencia de
     * Create, con sus dos objetos); las de anuncio y redstone, una fila colgando con el semaforo anunciado o el efecto.
     */
    private void dibujarFilas(GuiGraphics g, int mx, int my) {
        avisoBajoRaton = -1;
        avisoLuzBajoRaton = -1;
        if (!enZona(my)) {
            mx = -1000;
            my = -1000;
        }
        g.enableScissor(guiLeft + TARJETA_X - 1, zonaArriba(), guiLeft + ANCHO - 10, zonaAbajo());
        for (int i = 0; i < luces.size(); i++) {
            Luz l = luces.get(i);
            int y = filaY(i), bx = guiLeft + FILA_X;

            // recuadro difuminado de la luz
            int tx0 = guiLeft + TARJETA_X, tx1 = guiLeft + TARJETA_FIN, ty0 = y - 2, ty1 = y + altoLuz(i) + 2;
            boolean sobreTarjeta = i == resaltadaActual;
            g.fill(tx0, ty0, tx1, ty1, sobreTarjeta ? 0x2CFFFFFF : 0x16FFFFFF);
            g.fill(tx0, ty0, tx1, ty0 + 1, 0x22FFFFFF);
            g.fill(tx0, ty1 - 1, tx1, ty1, 0x22000000);
            // boton de la paleta (con el color de la luz dentro)
            boolean encima = dentro(mx, my, bx, y, BOTON, BOTON) || menuPaleta == i;
            int by = y + (DESPL_ALTO - 18) / 2; // botones de 18 px centrados en la fila
            (encima ? AllGuiTextures.BUTTON_HOVER : AllGuiTextures.BUTTON).render(g, bx + 1, by);
            // cuadro de 13 x 13 (11 x 11 de color): el numero (5 x 7) queda centrado al pixel
            g.fill(bx + 3, by + 2, bx + 16, by + 15, CAMPO_BORDE);
            g.fill(bx + 4, by + 3, bx + 15, by + 14, 0xFF000000 | l.color);
            // su numero (el de la bombilla del dibujo) dentro del color
            numeroCentrado(g, i, bx + 4, by + 3, 11, l.color);

            // opciones de la luz (parpadeo y retardo)
            int ox = guiLeft + OPCIONES_X;
            boolean sobreOpciones = dentro(mx, my, ox, y, 18, BOTON) || menuOpciones == i;
            (sobreOpciones ? AllGuiTextures.BUTTON_HOVER : AllGuiTextures.BUTTON).render(g, ox, by);
            iconoOpciones(g, ox + 9, by + 9, l);

            // combinacion de funciones que no tiene sentido: triangulo amarillo debajo del color
            if (l.funcs.size() > 1 && !ConfigSemaforo.avisos(l.aConfig()).isEmpty()) {
                int ax = bx + 4, ay = y + HUECO + 1;
                boolean sobre = dentro(mx, my, ax, ay, 13, 12);
                if (sobre)
                    avisoLuzBajoRaton = i;
                triangulo(g, ax, ay, sobre ? 0xFFFFD070 : AMARILLO_AVISO);
            }

            for (int k = 0; k < l.funcs.size(); k++)
                dibujarFuncion(g, mx, my, i, k);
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

    /** Una funcion de la luz i: prioridad, desplegable, fuente y huecos (redstone), ?, quitar, anadir y su colgante. */
    private void dibujarFuncion(GuiGraphics g, int mx, int my, int i, int k) {
        Luz l = luces.get(i);
        Func f = l.funcs.get(k);
        int fy = funcY(i, k), cod = codigo(i, k), n = l.funcs.size();

        if (n > 1) { // flechas de prioridad: arriba la que manda
            flechaPrioridad(g, guiLeft + PRIO_X, fy + 1, true, k > 0, dentro(mx, my, guiLeft + PRIO_X, fy + 1, 9, 10));
            flechaPrioridad(g, guiLeft + PRIO_X, fy + 11, false, k < n - 1, dentro(mx, my, guiLeft + PRIO_X, fy + 11, 9, 10));
        }

        int ancho = anchoDespl(f);
        campo(g, guiLeft + DESPL_X, fy, ancho, DESPL_ALTO, f.indicacion.nombre(),
                dentro(mx, my, guiLeft + DESPL_X, fy, ancho, DESPL_ALTO) || menuIndicacion == cod);

        if (f.redstone()) {
            int fx = fuenteX(f), sy = fy + 2;
            (dentro(mx, my, fx, sy, 18, 18) ? AllGuiTextures.BUTTON_HOVER : AllGuiTextures.BUTTON).render(g, fx, sy);
            g.renderItem(f.frecuencia ? new ItemStack(com.simibubi.create.AllBlocks.REDSTONE_LINK.get())
                    : new ItemStack(net.minecraft.world.item.Items.REDSTONE), fx + 1, sy + 1);
            if (f.frecuencia)
                for (int h = 0; h < 2; h++) {
                    int hx = huecoX(f, h);
                    boolean sobre = dentro(mx, my, hx, sy, 18, 18) || menuObjetos == cod && huecoObjetos == h;
                    g.fill(hx, sy, hx + 18, sy + 18, h == 0 ? HUECO_ROJO : HUECO_AZUL);
                    g.fill(hx + 1, sy + 1, hx + 17, sy + 17, sobre ? 0xFF8B8B8B : 0xFF6E6E6E);
                    ResourceLocation obj = f.frec(h);
                    if (obj != null)
                        g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(obj)), hx + 1, sy + 1);
                }
        }

        ResourceLocation escena = PonderSemaforos.escenaDe(f.indicacion);
        if (escena != null) // interrogante: mantener W abre su escena de Ponder
            pregunta(g, mx, my, guiLeft + PREG_X, fy + 5, escena, f.indicacion.nombre());
        if (n > 1) // quitar esta funcion
            botonPequeno(g, guiLeft + QUITAR_X, fy + 5, false, dentro(mx, my, guiLeft + QUITAR_X, fy + 5, 12, 12));
        if (k == n - 1 && n < MAXF) // anadir otra (con menos prioridad), sin ocupar otra fila
            botonPequeno(g, guiLeft + ANADIR_X, fy + 5, true, dentro(mx, my, guiLeft + ANADIR_X, fy + 5, 12, 12));

        if (!f.colgante())
            return;
        // fila colgando de la funcion: el semaforo anunciado o, en las de Redstone, que hace la redstone
        int ey = colganteY(i, k), xLinea = guiLeft + DESPL_X + 3;
        g.fill(xLinea, fy + DESPL_ALTO, xLinea + 1, ey + DESPL_ALTO / 2 + 1, 0xFF9A9A9A);
        g.fill(xLinea, ey + DESPL_ALTO / 2, guiLeft + COLGANTE_X, ey + DESPL_ALTO / 2 + 1, 0xFF9A9A9A);
        boolean sobreColgante = dentro(mx, my, guiLeft + COLGANTE_X, ey, COLGANTE_ANCHO, DESPL_ALTO);
        if (f.redstone()) {
            campo(g, guiLeft + COLGANTE_X, ey, COLGANTE_ANCHO, DESPL_ALTO, Component.translatable("bettertrainsignals.ventana.efecto",
                    Component.translatable("bettertrainsignals.ventana.efecto." + f.efecto)), sobreColgante || menuEfecto == cod);
            return;
        }
        campo(g, guiLeft + COLGANTE_X, ey, COLGANTE_ANCHO, DESPL_ALTO,
                Component.translatable("bettertrainsignals.ventana.anuncia", textoEnlace(f)), sobreColgante || menuEnlace == cod);
        if (aviso(f) != null) { // exclamacion roja: el enlace no tiene sentido
            int px = guiLeft + PREG_X, ay = ey + 5;
            boolean sobre = dentro(mx, my, px, ay, 12, 12);
            if (sobre)
                avisoBajoRaton = cod;
            g.fill(px, ay, px + 12, ay + 12, CAMPO_BORDE);
            g.fill(px + 1, ay + 1, px + 11, ay + 11, sobre ? 0xFFE0504A : ROJO_AVISO);
            textoCentrado(g, "!", px, ay, 12, 12, 0xFFFFFF, false);
        }
    }

    /** Flecha de prioridad (9 x 10): hacia arriba sube la funcion, hacia abajo la baja. */
    private static void flechaPrioridad(GuiGraphics g, int x, int y, boolean arriba, boolean activa, boolean encima) {
        int color = !activa ? 0xFF4A4A4A : encima ? 0xFFFFFFFF : 0xFFB0B0B0;
        if (activa && encima)
            g.fill(x, y, x + 9, y + 10, 0x40FFFFFF);
        for (int f = 0; f < 3; f++) { // triangulo de 5 de base y 3 de alto
            int yy = arriba ? y + 4 + f : y + 6 - f;
            g.fill(x + 2 + (2 - f), yy, x + 7 - (2 - f), yy + 1, color);
        }
    }

    /** Boton de 12 x 12: + verde (anadir) o x roja (quitar). */
    private static void botonPequeno(GuiGraphics g, int x, int y, boolean anadir, boolean encima) {
        g.fill(x, y, x + 12, y + 12, CAMPO_BORDE);
        g.fill(x + 1, y + 1, x + 11, y + 11, encima ? (anadir ? 0xFF3E8E41 : 0xFFB33A3A) : 0xFF6B6B6B);
        if (anadir) {
            g.fill(x + 3, y + 5, x + 9, y + 7, 0xFFFFFFFF);
            g.fill(x + 5, y + 3, x + 7, y + 9, 0xFFFFFFFF);
        } else {
            cruz(g, x + 3, y + 3, 6, 0xFFFFFFFF);
        }
    }

    /** Triangulo de aviso (13 x 12) con una exclamacion. */
    private static void triangulo(GuiGraphics g, int x, int y, int color) {
        for (int f = 0; f < 11; f++) {
            int media = f / 2;
            g.fill(x + 6 - media, y + f, x + 7 + media, y + f + 1, color);
        }
        g.fill(x + 6, y + 3, x + 7, y + 7, 0xFF202020);
        g.fill(x + 6, y + 8, x + 7, y + 9, 0xFF202020);
    }

    /** Interrogante de laton; con el raton encima, mantener W abre la escena de Ponder. */
    private void pregunta(GuiGraphics g, int mx, int my, int x, int y, ResourceLocation escena, Component titulo) {
        boolean sobre = dentro(mx, my, x, y, 12, 12);
        if (sobre) {
            preguntaBajoRaton = escena;
            preguntaTitulo = titulo;
        }
        g.fill(x, y, x + 12, y + 12, CAMPO_BORDE);
        g.fill(x + 1, y + 1, x + 11, y + 11, sobre ? 0xFFFFE28A : LATON);
        textoCentrado(g, "?", x, y, 12, 12, TEXTO_CABECERA, false);
    }

    /** Bombilla del boton de opciones: de laton si tiene alguna opcion; con rayos si parpadea; punto si tiene retardo. */
    private static final String[] BOMBILLA = {".XXXX.", "XXXXXX", "XXXXXX", "XXXXXX", ".XXXX.", "..XX..", ".RRRR.", "..RR.."};

    private void iconoOpciones(GuiGraphics g, int cx, int cy, Luz l) {
        boolean activo = l.parpadea || l.retardo > 0;
        int color = activo ? LATON : 0xFFB0B0B0, rosca = activo ? 0xFF8A6A30 : 0xFF6B6B6B;
        // (cx, cy) es la esquina entre los 4 pixeles del centro del boton; la bombilla mide 6 x 8
        int x0 = cx - 3, y0 = cy - 4;
        for (int f = 0; f < BOMBILLA.length; f++)
            for (int c = 0; c < 6; c++) {
                char p = BOMBILLA[f].charAt(c);
                if (p != '.')
                    g.fill(x0 + c, y0 + f, x0 + c + 1, y0 + f + 1, p == 'X' ? color : rosca);
            }
        if (l.parpadea) { // rayos saliendo del globo, simetricos
            g.fill(x0 + 2, y0 - 3, x0 + 4, y0 - 1, color);  // arriba
            g.fill(x0 - 3, y0 + 2, x0 - 1, y0 + 3, color);  // izquierda
            g.fill(x0 + 7, y0 + 2, x0 + 9, y0 + 3, color);  // derecha
            g.fill(x0 - 2, y0 - 2, x0 - 1, y0 - 1, color);  // diagonales
            g.fill(x0 + 7, y0 - 2, x0 + 8, y0 - 1, color);
        }
        if (l.retardo > 0) {
            String t = String.valueOf(l.retardo);
            g.pose().pushPose();
            g.pose().translate(cx + 7 - font.width(t) * 0.5f, cy + 3, 0);
            g.pose().scale(0.5f, 0.5f, 1);
            g.drawString(font, t, 0, 0, 0xFFFFFF, false);
            g.pose().popPose();
        }
    }

    /**
     * Si el enlace de una luz de anuncio no tiene sentido: {motivo, solucion}. Null si esta bien o no se sabe
     * (semaforo descargado o sin semaforo delante).
     */
    private Component[] aviso(Func l) {
        if (!l.anuncio())
            return null;
        BlockPos destino = l.enlace != null ? l.enlace : autoDe(l);
        int info = 0;
        if (destino != null && destino.equals(autoPos)) {
            info = autoInfo;
        } else if (destino != null) {
            info = AbrirVentana.CONOCIDO | AbrirVentana.CON_OCUPADA | AbrirVentana.SENAL_CREATE; // si no es un semaforo
            for (AbrirVentana.Candidato c : candidatos)
                if (c.pos().equals(destino))
                    info = c.info();
            if (l.enlace != null && (info & AbrirVentana.SENAL_CREATE) != 0)
                info = 0; // enlace a mano que ya no esta: lo dice el propio texto
        }
        if ((info & AbrirVentana.CONOCIDO) == 0)
            return null;
        Component otro = l.enlace == null ? nombreAuto(destino) : textoEnlace(l);
        String base = "bettertrainsignals.aviso.";
        if (l.indicacion == Indicacion.ANUNCIO_PRECAUCION && (info & AbrirVentana.CON_ANUNCIO) == 0) {
            String caso = (info & AbrirVentana.SENAL_CREATE) != 0 ? "precaucion_create" : "precaucion_sin_anuncio";
            return new Component[] {Component.translatable(base + caso, otro),
                    Component.translatable(base + caso + ".solucion", otro)};
        }
        if (l.indicacion == Indicacion.ANUNCIO_PARADA && (info & AbrirVentana.CON_OCUPADA) == 0)
            return new Component[] {Component.translatable(base + "parada_sin_ocupada", otro),
                    Component.translatable(base + "parada_sin_ocupada.solucion", otro)};
        return null;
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

    /** Senal del automatico de la funcion: la que quedo fija o, si aun no hay, la que se escogeria ahora. */
    private BlockPos autoDe(Func f) {
        return f.autoFijo != null ? f.autoFijo : autoPos;
    }

    private Component nombreAuto(BlockPos p) {
        if (p.equals(autoPos))
            return nombreDe(autoPos, autoNombre);
        for (AbrirVentana.Candidato c : candidatos)
            if (c.pos().equals(p))
                return Component.literal(c.nombre());
        return nombreDe(p, null); // senal normal de Create
    }

    private Component textoEnlace(Func f) {
        BlockPos enlace = f.enlace;
        if (enlace == null) {
            BlockPos auto = autoDe(f);
            if (auto == null)
                return Component.translatable("bettertrainsignals.ventana.automatico_ninguno");
            return Component.translatable("bettertrainsignals.ventana.automatico", nombreAuto(auto));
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

    /** Aviso del bloqueo: cuadro rojo con una exclamacion, el motivo y el boton para quitarlo. {x, y, w, h}. */
    private int[] rectBloqueo() {
        return new int[] {guiLeft + 28, guiTop + 50, ANCHO - 56, 92};
    }

    private int[] botonDesbloquear() {
        int[] r = rectBloqueo();
        return new int[] {r[0] + 20, r[1] + r[3] - 26, r[2] - 40, 18};
    }

    private void dibujarBloqueo(GuiGraphics g, int mx, int my) {
        g.fill(guiLeft - 2, guiTop - PESTANA_ALTO - 2, guiLeft + ANCHO + 2, guiTop + ALTO + 2, 0xC0000000);
        int[] r = rectBloqueo();
        g.fill(r[0] - 2, r[1] - 2, r[0] + r[2] + 2, r[1] + r[3] + 2, 0xFFC0302A);
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], 0xFF2A0C0C);
        // exclamacion grande
        g.pose().pushPose();
        g.pose().translate(r[0] + 14, r[1] + 10, 0);
        g.pose().scale(2, 2, 1);
        g.drawString(font, "!", 0, 0, 0xFFE0504A, false);
        g.pose().popPose();
        List<FormattedCharSequence> lineas = font.split(Component.translatable("bettertrainsignals.bloqueo.mensaje"), r[2] - 44);
        for (int i = 0; i < lineas.size() && i < 5; i++)
            g.drawString(font, lineas.get(i), r[0] + 30, r[1] + 10 + i * 10, 0xFFFFFF, false);
        int[] b = botonDesbloquear();
        boolean sobre = dentro(mx, my, b[0], b[1], b[2], b[3]);
        g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], sobre ? 0xFFE0504A : 0xFFC0302A);
        textoCentrado(g, Component.translatable(confirmarDesbloqueo ? "bettertrainsignals.bloqueo.seguro"
                : "bettertrainsignals.bloqueo.quitar").getString(), b[0], b[1], b[2], b[3], 0xFFFFFF, false);
    }

    @Override
    protected void renderWindowForeground(GuiGraphics g, int mx, int my, float pt) {
        if (bloqueado) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            dibujarBloqueo(g, mx, my);
            g.pose().popPose();
            return;
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        if (menuIndicacion >= 0)
            dibujarMenuIndicacion(g, mx, my);
        if (menuEnlace >= 0)
            dibujarMenuEnlace(g, mx, my, pt);
        if (menuPaleta >= 0)
            dibujarPaleta(g, mx, my);
        if (menuOpciones >= 0)
            dibujarOpciones(g, mx, my);
        if (menuEfecto >= 0)
            dibujarMenuEfecto(g, mx, my);
        if (menuObjetos >= 0)
            dibujarMenuObjetos(g, mx, my, pt);
        if (menuEstilo)
            dibujarMenuEstilo(g, mx, my);
        if (selectorPara >= 0)
            dibujarSelector(g, mx, my);
        g.pose().popPose();

        if (hayVentanita()) {
            if (menuOpciones >= 0 && preguntaBajoRaton != null)
                g.renderComponentTooltip(font, ayudaPonder(), mx, my);
            if (menuObjetos >= 0) { // nombre del objeto bajo el raton
                int[] r = rectObjetos();
                int x0 = r[0] + 3, y0 = r[1] + 18;
                if (mx >= x0 && my >= y0 && mx < x0 + OBJ_COLUMNAS * CELDA && my < y0 + OBJ_FILAS * CELDA) {
                    int idx = (mx - x0) / CELDA + ((my - y0) / CELDA + desplazObjetos) * OBJ_COLUMNAS;
                    List<ItemStack> lista = objetosFiltrados();
                    if (idx < lista.size()) { // por delante de los objetos del selector (que van a z 300 + 150)
                        g.pose().pushPose();
                        g.pose().translate(0, 0, 400);
                        g.renderTooltip(font, lista.get(idx) == null
                                ? Component.translatable("bettertrainsignals.ventana.frecuencia.vaciar")
                                : lista.get(idx).getHoverName(), mx, my);
                        g.pose().popPose();
                    }
                }
            }
            return;
        }
        super.renderWindowForeground(g, mx, my, pt);
        List<Component> ayuda = ayudaBajoRaton(mx, my);
        if (!ayuda.isEmpty()) { // las lineas largas (avisos) se parten
            List<FormattedCharSequence> lineas = new ArrayList<>();
            for (Component c : ayuda)
                lineas.addAll(font.split(c, 220));
            g.renderTooltip(font, lineas, mx, my);
        }
    }

    private List<Component> ayudaBajoRaton(int mx, int my) {
        List<Component> lineas = new ArrayList<>();
        if (pestana == P_ESTILO)
            return ayudaEstilo(mx, my);
        if (pestana == P_GUARDADAS) {
            String[] claves = {"usar", "defecto", "renombrar", "borrar"};
            for (int f = 0; f < GUARD_FILAS; f++)
                for (int k = 0; k < 4; k++) {
                    int[] r = botonGuardada(f, k);
                    if (dentro(mx, my, r[0], r[1], r[2], r[3]) && f + desplazGuardadas < Configuraciones.de(baja).size())
                        lineas.add(Component.translatable("bettertrainsignals.ventana.guardadas." + claves[k]));
                }
            return lineas;
        }
        if (pestana == P_BALIZA) {
            int i = materialBajo(mx, my);
            if (i >= 0)
                lineas.add(icono(Baliza.opciones(baliza).get(i)).getHoverName());
            if (dentro(mx, my, guiLeft + VISTA_X, guiTop + LATERAL_Y - 11, VISTA_ANCHO, OPC_ALTO + 11)) {
                lineas.add(Component.translatable("bettertrainsignals.ventana.lateral"));
                lineas.add(Component.translatable("bettertrainsignals.ventana.lateral.info").withStyle(ChatFormatting.GRAY));
            }
            return lineas;
        }
        if (avisoLuzBajoRaton >= 0 && avisoLuzBajoRaton < luces.size()) {
            lineas.add(Component.translatable("bettertrainsignals.aviso.funciones.titulo").withStyle(ChatFormatting.GOLD));
            for (Component a : ConfigSemaforo.avisos(luces.get(avisoLuzBajoRaton).aConfig()))
                lineas.add(Component.literal("- ").append(a));
            lineas.add(Component.translatable("bettertrainsignals.aviso.funciones.igual").withStyle(ChatFormatting.GRAY));
            return lineas;
        }
        if (avisoBajoRaton >= 0 && luzDe(avisoBajoRaton) < luces.size()) {
            Component[] a = aviso(func(avisoBajoRaton));
            if (a != null) {
                lineas.add(Component.translatable("bettertrainsignals.aviso.titulo").withStyle(ChatFormatting.RED));
                lineas.add(a[0]);
                lineas.add(a[1].copy().withStyle(ChatFormatting.GRAY));
                return lineas;
            }
        }
        if (preguntaBajoRaton != null)
            return ayudaPonder();
        for (int i = 0; i < luces.size(); i++) {
            int cx = luzX(i), cy = luzY(i);
            if (!baja && luces.size() > ConfigSemaforo.MIN_LUCES && dentro(mx, my, cx - 21, cy - 15, 9, 9))
                lineas.add(Component.translatable("bettertrainsignals.ventana.quitar_luz"));
            else if (enZona(my) && dentro(mx, my, guiLeft + FILA_X, filaY(i), BOTON, BOTON) || dentroLuz(mx, my, i)) {
                lineas.add(Component.translatable("bettertrainsignals.ventana.luz_id", i + 1));
                lineas.add(Component.translatable("bettertrainsignals.ventana.color").withStyle(ChatFormatting.GRAY));
            } else if (enZona(my) && dentro(mx, my, guiLeft + OPCIONES_X, filaY(i), 18, BOTON)) {
                Luz l = luces.get(i);
                lineas.add(Component.translatable("bettertrainsignals.ventana.opciones"));
                lineas.add(Component.translatable("bettertrainsignals.ventana.parpadeo." + (l.parpadea ? "si" : "no"))
                        .withStyle(ChatFormatting.GRAY));
                lineas.add(Component.translatable("bettertrainsignals.ventana.retardo.valor", l.retardo)
                        .withStyle(ChatFormatting.GRAY));
            } else if (enZona(my)) {
                ayudaFunciones(lineas, mx, my, i);
            }
        }
        if (!baja && luces.size() < ConfigSemaforo.MAX_LUCES && dentro(mx, my, luzX(0) - 7, placaAbajo() + 4, 14, 14))
            lineas.add(Component.translatable("bettertrainsignals.ventana.anadir_luz"));
        return lineas;
    }

    /** Ayuda de los botones de las funciones de la luz i (prioridad, fuente, huecos, quitar y anadir). */
    private void ayudaFunciones(List<Component> lineas, int mx, int my, int i) {
        Luz l = luces.get(i);
        int n = l.funcs.size();
        for (int k = 0; k < n; k++) {
            Func f = l.funcs.get(k);
            int fy = funcY(i, k);
            if (n > 1 && dentro(mx, my, guiLeft + PRIO_X, fy + 1, 9, 20)) {
                boolean subir = my < fy + 11;
                if (subir ? k == 0 : k == n - 1)
                    lineas.add(Component.translatable("bettertrainsignals.ventana.prioridad", k + 1, n));
                else
                    lineas.add(Component.translatable(subir ? "bettertrainsignals.ventana.prioridad.subir"
                            : "bettertrainsignals.ventana.prioridad.bajar"));
                lineas.add(Component.translatable("bettertrainsignals.ventana.prioridad.info").withStyle(ChatFormatting.GRAY));
                return;
            }
            if (f.redstone() && dentro(mx, my, fuenteX(f), fy + 2, 18, 18)) {
                lineas.add(Component.translatable(f.frecuencia ? "bettertrainsignals.ventana.fuente.frecuencia"
                        : "bettertrainsignals.ventana.fuente.cable"));
                lineas.add(Component.translatable("bettertrainsignals.ventana.fuente.info").withStyle(ChatFormatting.GRAY));
                return;
            }
            if (f.redstone() && f.frecuencia)
                for (int h = 0; h < 2; h++)
                    if (dentro(mx, my, huecoX(f, h), fy + 2, 18, 18)) {
                        ResourceLocation obj = f.frec(h);
                        lineas.add(Component.translatable("bettertrainsignals.ventana.frecuencia.hueco", h + 1,
                                obj == null ? Component.translatable("bettertrainsignals.ventana.frecuencia.vacio")
                                        : new ItemStack(BuiltInRegistries.ITEM.get(obj)).getHoverName()));
                        lineas.add(Component.translatable("bettertrainsignals.ventana.frecuencia.info").withStyle(ChatFormatting.GRAY));
                        return;
                    }
            if (n > 1 && dentro(mx, my, guiLeft + QUITAR_X, fy + 5, 12, 12)) {
                lineas.add(Component.translatable("bettertrainsignals.ventana.quitar_funcion"));
                return;
            }
            if (k == n - 1 && n < MAXF && dentro(mx, my, guiLeft + ANADIR_X, fy + 5, 12, 12)) {
                lineas.add(Component.translatable("bettertrainsignals.ventana.anadir_funcion"));
                lineas.add(Component.translatable("bettertrainsignals.ventana.anadir_funcion.info").withStyle(ChatFormatting.GRAY));
                return;
            }
        }
    }

    private List<Component> ayudaPonder() {
        List<Component> lineas = new ArrayList<>();
        lineas.add(preguntaTitulo);
        MutableComponent tecla = PonderKeybinds.PONDER.message().copy().withStyle(ChatFormatting.GRAY);
        lineas.add(Component.translatable("ponder.ui.hold_to_ponder", tecla).withStyle(ChatFormatting.DARK_GRAY));
        lineas.add(barraProgreso());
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

    /** El desplegable es tan ancho como su opcion mas larga (puede pasar del campo) y no se sale de la ventana. */
    private int[] rectMenuIndicacion() {
        int h = Indicacion.values().length * OPCION_ALTO + 2;
        int w = DESPL_ANCHO;
        for (Indicacion ind : Indicacion.values())
            w = Math.max(w, font.width(ind.nombre()) + 12);
        int x = Math.min(guiLeft + DESPL_X, guiLeft + ANCHO - 4 - w);
        return new int[] {x, ySegunHueco(funcY(luzDe(menuIndicacion), menuIndicacion % MAXF), DESPL_ALTO, h), w, h};
    }

    private int[] rectMenuEfecto() {
        int h = ConfigSemaforo.EFECTOS * OPCION_ALTO + 2, w = COLGANTE_ANCHO;
        for (int k = 0; k < ConfigSemaforo.EFECTOS; k++)
            w = Math.max(w, font.width(Component.translatable("bettertrainsignals.ventana.efecto." + k)) + 12);
        int x = Math.min(guiLeft + COLGANTE_X, guiLeft + ANCHO - 4 - w);
        return new int[] {x, ySegunHueco(colganteY(luzDe(menuEfecto), menuEfecto % MAXF), DESPL_ALTO, h), w, h};
    }

    private void dibujarMenuEfecto(GuiGraphics g, int mx, int my) {
        int[] r = rectMenuEfecto();
        caja(g, r[0], r[1], r[2], r[3]);
        int actual = func(menuEfecto).efecto;
        for (int k = 0; k < ConfigSemaforo.EFECTOS; k++) {
            int oy = r[1] + 1 + k * OPCION_ALTO;
            if (dentro(mx, my, r[0] + 1, oy, r[2] - 2, OPCION_ALTO))
                g.fill(r[0] + 1, oy, r[0] + r[2] - 1, oy + OPCION_ALTO, MENU_ENCIMA);
            g.drawString(font, Component.translatable("bettertrainsignals.ventana.efecto." + k), r[0] + 5, oy + 3,
                    k == actual ? LATON : 0xFFFFFF, false);
        }
    }

    private void dibujarMenuIndicacion(GuiGraphics g, int mx, int my) {
        int[] r = rectMenuIndicacion();
        caja(g, r[0], r[1], r[2], r[3]);
        Indicacion actual = func(menuIndicacion).indicacion;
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
        int x = Math.min(guiLeft + COLGANTE_X, guiLeft + ANCHO - 4 - ENLACE_ANCHO);
        return new int[] {x, ySegunHueco(colganteY(luzDe(menuEnlace), menuEnlace % MAXF), DESPL_ALTO, h), ENLACE_ANCHO, h};
    }

    private void abrirMenuEnlace(int codigo) {
        cerrarVentanitas();
        menuEnlace = codigo;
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
                elegido = func(menuEnlace).enlace == null;
                texto = Component.translatable("bettertrainsignals.ventana.automatico_opcion").withStyle(ChatFormatting.ITALIC);
            } else {
                AbrirVentana.Candidato c = lista.get(idx - 1);
                elegido = c.pos().equals(func(menuEnlace).enlace);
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

    // ------------------------------------------------------------------------------------------ objetos (frecuencia)

    private int[] rectObjetos() {
        int w = OBJ_COLUMNAS * CELDA + 6, h = 18 + OBJ_FILAS * CELDA + 4;
        Func f = func(menuObjetos);
        int x = Math.max(guiLeft + 4, Math.min(huecoX(f, huecoObjetos) - 2, guiLeft + ANCHO - 4 - w));
        return new int[] {x, ySegunHueco(funcY(luzDe(menuObjetos), menuObjetos % MAXF) + 2, 18, h), w, h};
    }

    private void abrirMenuObjetos(int codigo, int hueco) {
        cerrarVentanitas();
        menuObjetos = codigo;
        huecoObjetos = hueco;
        desplazObjetos = 0;
        int[] r = rectObjetos();
        buscadorObjetos = new EditBox(font, r[0] + 4, r[1] + 4, r[2] - 8, 11, Component.empty());
        buscadorObjetos.setHint(Component.translatable("bettertrainsignals.ventana.buscar_objeto").withStyle(ChatFormatting.DARK_GRAY));
        buscadorObjetos.setMaxLength(32);
        buscadorObjetos.setResponder(s -> desplazObjetos = 0);
        buscadorObjetos.setFocused(true);
    }

    /**
     * Sin buscar: los objetos del inventario del jugador (cada uno una vez). Buscando: todos los objetos del juego
     * cuyo nombre o id contiene el texto. La primera celda (null) deja el hueco vacio.
     */
    private List<ItemStack> objetosFiltrados() {
        String q = buscadorObjetos == null ? "" : buscadorObjetos.getValue().toLowerCase(Locale.ROOT).strip();
        List<ItemStack> lista = new ArrayList<>();
        lista.add(null);
        java.util.Set<net.minecraft.world.item.Item> vistos = new java.util.HashSet<>();
        if (q.isEmpty()) {
            var jugador = Minecraft.getInstance().player;
            if (jugador != null)
                for (ItemStack st : jugador.getInventory().items)
                    if (!st.isEmpty() && vistos.add(st.getItem()))
                        lista.add(new ItemStack(st.getItem()));
            return lista;
        }
        for (net.minecraft.world.item.Item item : BuiltInRegistries.ITEM) {
            if (item == net.minecraft.world.item.Items.AIR)
                continue;
            ItemStack st = new ItemStack(item);
            if (st.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)
                    || BuiltInRegistries.ITEM.getKey(item).toString().contains(q)) {
                lista.add(st);
                if (lista.size() > 400)
                    break;
            }
        }
        return lista;
    }

    private void dibujarMenuObjetos(GuiGraphics g, int mx, int my, float pt) {
        int[] r = rectObjetos();
        caja(g, r[0], r[1], r[2], r[3]);
        buscadorObjetos.render(g, mx, my, pt);
        List<ItemStack> lista = objetosFiltrados();
        int filas = (lista.size() + OBJ_COLUMNAS - 1) / OBJ_COLUMNAS;
        desplazObjetos = Mth.clamp(desplazObjetos, 0, Math.max(0, filas - OBJ_FILAS));
        ResourceLocation actual = func(menuObjetos).frec(huecoObjetos);
        int x0 = r[0] + 3, y0 = r[1] + 18;
        for (int c = 0; c < OBJ_FILAS * OBJ_COLUMNAS; c++) {
            int idx = c + desplazObjetos * OBJ_COLUMNAS;
            if (idx >= lista.size())
                break;
            int x = x0 + (c % OBJ_COLUMNAS) * CELDA, y = y0 + (c / OBJ_COLUMNAS) * CELDA;
            ItemStack st = lista.get(idx);
            boolean elegido = st == null ? actual == null : BuiltInRegistries.ITEM.getKey(st.getItem()).equals(actual);
            boolean encima = dentro(mx, my, x, y, CELDA, CELDA);
            g.fill(x, y, x + CELDA, y + CELDA, elegido ? LATON : encima ? 0xFFFFFFFF : CAMPO_BORDE);
            g.fill(x + 1, y + 1, x + CELDA - 1, y + CELDA - 1, encima ? CAMPO_ENCIMA : CAMPO);
            if (st == null)
                cruz(g, x + 5, y + 5, 8, 0xFF9A9A9A);
            else
                g.renderItem(st, x + 1, y + 1);
        }
        if (lista.size() == 1) { // inventario vacio o nada encontrado
            List<FormattedCharSequence> lineas = font.split(Component.translatable(buscadorObjetos.getValue().isBlank()
                    ? "bettertrainsignals.ventana.objetos.inventario_vacio" : "bettertrainsignals.ventana.objetos.sin_resultados"), r[2] - 30);
            for (int k = 0; k < lineas.size() && k < 3; k++)
                g.drawString(font, lineas.get(k), x0 + CELDA + 4, y0 + 2 + k * 10, 0x9A9A9A, false);
        }
        if (filas > OBJ_FILAS) { // barrita de desplazamiento
            int alto = OBJ_FILAS * CELDA, tam = Math.max(6, alto * OBJ_FILAS / filas);
            int py = y0 + (alto - tam) * desplazObjetos / (filas - OBJ_FILAS);
            g.fill(r[0] + r[2] - 3, py, r[0] + r[2] - 1, py + tam, 0xFF8A8A8A);
        }
    }

    /** Clic en el selector de objetos: el buscador, o una celda (la primera vacia el hueco). Fuera, lo cierra. */
    private boolean clicObjetos(double mx, double my, int boton) {
        int[] r = rectObjetos();
        if (!dentro(mx, my, r[0], r[1], r[2], r[3])) {
            cerrarVentanitas();
            return true;
        }
        if (dentro(mx, my, buscadorObjetos.getX(), buscadorObjetos.getY(), buscadorObjetos.getWidth(), buscadorObjetos.getHeight())) {
            buscadorObjetos.mouseClicked(mx, my, boton);
            buscadorObjetos.setFocused(true);
            return true;
        }
        int x0 = r[0] + 3, y0 = r[1] + 18;
        if (mx < x0 || my < y0)
            return true;
        int col = ((int) mx - x0) / CELDA, fila = ((int) my - y0) / CELDA;
        if (col >= OBJ_COLUMNAS || fila >= OBJ_FILAS)
            return true;
        List<ItemStack> lista = objetosFiltrados();
        int idx = col + (fila + desplazObjetos) * OBJ_COLUMNAS;
        if (idx >= lista.size())
            return true;
        ItemStack st = lista.get(idx);
        ResourceLocation id = st == null ? null : BuiltInRegistries.ITEM.getKey(st.getItem());
        Func f = func(menuObjetos);
        if (huecoObjetos == 0)
            f.frec1 = id;
        else
            f.frec2 = id;
        sonido();
        cerrarVentanitas();
        return true;
    }

    private int[] rectOpciones() {
        return new int[] {guiLeft + OPCIONES_X, ySegunHueco(filaY(menuOpciones), BOTON, OPCIONES_ALTO), OPCIONES_ANCHO,
                OPCIONES_ALTO};
    }

    /** Parpadeo (casilla) y "se mantiene encendida" [<] N s [>]. */
    private void dibujarOpciones(GuiGraphics g, int mx, int my) {
        int[] r = rectOpciones();
        caja(g, r[0], r[1], r[2], r[3]);
        Luz l = luces.get(menuOpciones);
        int x = r[0] + 5, y = r[1] + 5;
        boolean sobreParpadeo = dentro(mx, my, r[0] + 1, r[1] + 2, r[2] - 20, 14);
        if (sobreParpadeo)
            g.fill(r[0] + 1, r[1] + 2, r[0] + r[2] - 1, r[1] + 16, MENU_ENCIMA);
        g.fill(x, y, x + 9, y + 9, CAMPO_BORDE);
        g.fill(x + 1, y + 1, x + 8, y + 8, l.parpadea ? LATON : CAMPO);
        if (l.parpadea)
            g.fill(x + 3, y + 3, x + 6, y + 6, TEXTO_CABECERA);
        g.drawString(font, Component.translatable("bettertrainsignals.ventana.parpadeo"), x + 13, y + 1, 0xFFFFFF, false);
        pregunta(g, mx, my, r[0] + r[2] - 16, r[1] + 3, PonderSemaforos.PARPADEO,
                Component.translatable("bettertrainsignals.ventana.parpadeo"));

        int y2 = r[1] + 20;
        g.drawString(font, Component.translatable("bettertrainsignals.ventana.retardo"), x, y2, 0xD0D0D0, false);
        pregunta(g, mx, my, r[0] + r[2] - 16, y2 - 2, PonderSemaforos.RETARDO,
                Component.translatable("bettertrainsignals.ventana.retardo"));
        int y3 = r[1] + 31;
        for (int lado = -1; lado <= 1; lado += 2) {
            int bx = lado < 0 ? x : x + 52;
            boolean activo = lado < 0 ? l.retardo > 0 : l.retardo < ConfigSemaforo.MAX_RETARDO;
            boolean encima = activo && dentro(mx, my, bx, y3, 12, 12);
            g.fill(bx, y3, bx + 12, y3 + 12, CAMPO_BORDE);
            g.fill(bx + 1, y3 + 1, bx + 11, y3 + 11, encima ? CAMPO_ENCIMA : 0xFF2C2C2C);
            int color = !activo ? 0xFF555555 : encima ? 0xFFFFFFFF : 0xFFB0B0B0;
            int cx = bx + 6, cy = y3 + 6;
            for (int i = 0; i < 3; i++) {
                int col = cx + lado * (1 - i);
                g.fill(col, cy - i, col + 1, cy + i + 1, color);
            }
        }
        String valor = l.retardo == 0 ? "-" : l.retardo + " s";
        textoCentrado(g, valor, x + 12, y3, 40, 12, l.retardo == 0 ? 0x9A9A9A : LATON, false);
        g.drawString(font, Component.translatable("bettertrainsignals.ventana.retardo.mayus"), x + 70, y3 + 2, 0x7A7A7A, false);
    }

    private boolean clicOpciones(double mx, double my) {
        int[] r = rectOpciones();
        if (!dentro(mx, my, r[0], r[1], r[2], r[3])) {
            cerrarVentanitas();
            return true;
        }
        Luz l = luces.get(menuOpciones);
        int x = r[0] + 5, y3 = r[1] + 31;
        int paso = hasShiftDown() ? 5 : 1;
        if (dentro(mx, my, r[0] + 1, r[1] + 2, r[2] - 20, 14)) {
            l.parpadea = !l.parpadea;
            sonido();
        } else if (dentro(mx, my, x, y3, 12, 12) && l.retardo > 0) {
            l.retardo = Math.max(0, l.retardo - paso);
            sonido();
        } else if (dentro(mx, my, x + 52, y3, 12, 12) && l.retardo < ConfigSemaforo.MAX_RETARDO) {
            l.retardo = Math.min(ConfigSemaforo.MAX_RETARDO, l.retardo + paso);
            sonido();
        }
        return true;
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
        int c = luz == SELECTOR_CUERPO ? colorCuerpo : luz == SELECTOR_BORDE ? colorBorde : luces.get(luz).color;
        float[] hsb = java.awt.Color.RGBtoHSB(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, null);
        tono = hsb[0];
        saturacion = hsb[1];
        brillo = hsb[2];
    }

    // ------------------------------------------------------------------------------------------ raton y teclado

    @Override
    public boolean mouseClicked(double mx, double my, int boton) {
        if (bloqueado) { // solo el boton del aviso: primero pide confirmacion
            int[] b = botonDesbloquear();
            if (dentro(mx, my, b[0], b[1], b[2], b[3])) {
                if (confirmarDesbloqueo) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(new bettertrainsignals.red.BloqueoEmergencia(pos, false));
                    bloqueado = false;
                } else {
                    confirmarDesbloqueo = true;
                }
                sonido();
            } else {
                confirmarDesbloqueo = false;
            }
            return true;
        }
        if (selectorPara >= 0)
            return clicSelector(mx, my);
        if (menuEstilo)
            return clicMenuEstilo(mx, my);
        if (menuPaleta >= 0)
            return clicPaleta(mx, my);
        if (menuEfecto >= 0) {
            int[] r = rectMenuEfecto();
            if (dentro(mx, my, r[0], r[1] + 1, r[2], r[3] - 2)) {
                int k = ((int) my - r[1] - 1) / OPCION_ALTO;
                if (k >= 0 && k < ConfigSemaforo.EFECTOS)
                    func(menuEfecto).efecto = k;
                sonido();
            }
            cerrarVentanitas();
            return true;
        }
        if (menuIndicacion >= 0) {
            int[] r = rectMenuIndicacion();
            if (dentro(mx, my, r[0], r[1] + 1, r[2], r[3] - 2)) {
                int i = ((int) my - r[1] - 1) / OPCION_ALTO;
                if (i >= 0 && i < Indicacion.values().length)
                    func(menuIndicacion).indicacion = Indicacion.values()[i];
                sonido();
            }
            cerrarVentanitas();
            return true;
        }
        if (menuEnlace >= 0)
            return clicEnlace(mx, my, boton);
        if (menuOpciones >= 0)
            return clicOpciones(mx, my);
        if (menuObjetos >= 0)
            return clicObjetos(mx, my, boton);

        if (!dentro(mx, my, campoNombre.getX(), campoNombre.getY() - 2, campoNombre.getWidth() + 12, 13))
            campoNombre.setFocused(false);

        for (int i = 0; i < PESTANAS; i++) {
            int[] r = rectPestana(i);
            if (dentro(mx, my, r[0], r[1], r[2], r[3])) {
                if (pestana != i) {
                    pestana = i;
                    sonido();
                }
                return true;
            }
        }
        if (pestana == P_BALIZA)
            return clicBaliza(mx, my) || super.mouseClicked(mx, my, boton);
        if (pestana == P_ESTILO)
            return clicEstilo(mx, my, boton) || super.mouseClicked(mx, my, boton);
        if (pestana == P_GUARDADAS)
            return clicGuardadas(mx, my) || super.mouseClicked(mx, my, boton);

        // silueta: quitar, anadir y elegir color pulsando la luz
        for (int i = 0; i < luces.size(); i++) {
            int cx = luzX(i), cy = luzY(i);
            if (!baja && luces.size() > ConfigSemaforo.MIN_LUCES && dentro(mx, my, cx - 21, cy - 15, 9, 9)) {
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
            if (fila && dentro(mx, my, guiLeft + OPCIONES_X, filaY(i), 18, BOTON)) {
                cerrarVentanitas();
                menuOpciones = i;
                sonido();
                return true;
            }
            if (fila && clicFunciones(mx, my, boton, i))
                return true;
        }
        if (!baja && luces.size() < ConfigSemaforo.MAX_LUCES && dentro(mx, my, luzX(0) - 7, placaAbajo() + 4, 14, 14)) {
            luces.add(new Luz(ConfigSemaforo.BLANCO, Indicacion.SIEMPRE_APAGADA));
            sonido();
            return true;
        }
        return super.mouseClicked(mx, my, boton);
    }

    /** Clic en las funciones de la luz i: prioridad, desplegable, fuente, huecos, quitar, anadir y colgante. */
    private boolean clicFunciones(double mx, double my, int boton, int i) {
        Luz l = luces.get(i);
        int n = l.funcs.size();
        for (int k = 0; k < n; k++) {
            Func f = l.funcs.get(k);
            int fy = funcY(i, k), cod = codigo(i, k);
            if (n > 1 && k > 0 && dentro(mx, my, guiLeft + PRIO_X, fy + 1, 9, 10)) { // subir
                java.util.Collections.swap(l.funcs, k, k - 1);
                sonido();
                return true;
            }
            if (n > 1 && k < n - 1 && dentro(mx, my, guiLeft + PRIO_X, fy + 11, 9, 10)) { // bajar
                java.util.Collections.swap(l.funcs, k, k + 1);
                sonido();
                return true;
            }
            if (dentro(mx, my, guiLeft + DESPL_X, fy, anchoDespl(f), DESPL_ALTO)) {
                cerrarVentanitas();
                menuIndicacion = cod;
                sonido();
                return true;
            }
            if (f.redstone()) {
                if (dentro(mx, my, fuenteX(f), fy + 2, 18, 18)) { // cable <-> frecuencia de Create
                    f.frecuencia = !f.frecuencia;
                    sonido();
                    return true;
                }
                if (f.frecuencia)
                    for (int h = 0; h < 2; h++)
                        if (dentro(mx, my, huecoX(f, h), fy + 2, 18, 18)) {
                            if (boton == 1) { // clic derecho: vaciar
                                if (h == 0)
                                    f.frec1 = null;
                                else
                                    f.frec2 = null;
                            } else {
                                abrirMenuObjetos(cod, h);
                            }
                            sonido();
                            return true;
                        }
            }
            if (n > 1 && dentro(mx, my, guiLeft + QUITAR_X, fy + 5, 12, 12)) {
                l.funcs.remove(k);
                sonido();
                return true;
            }
            if (k == n - 1 && n < MAXF && dentro(mx, my, guiLeft + ANADIR_X, fy + 5, 12, 12)) {
                l.funcs.add(new Func(Indicacion.REDSTONE)); // lo mas normal: redstone encima de otra funcion
                sonido();
                return true;
            }
            if (f.colgante() && dentro(mx, my, guiLeft + COLGANTE_X, colganteY(i, k), COLGANTE_ANCHO, DESPL_ALTO)) {
                if (f.redstone()) { // desplegable con los efectos
                    cerrarVentanitas();
                    menuEfecto = cod;
                } else {
                    abrirMenuEnlace(cod);
                }
                sonido();
                return true;
            }
        }
        return false;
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
            if (selectorPara == SELECTOR_CUERPO) {
                colorCuerpo = color;
            } else if (selectorPara == SELECTOR_BORDE) {
                colorBorde = color;
            } else {
                Paleta.anadir(color);
                luces.get(selectorPara).color = color;
            }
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
        if (idx == 0) { // automatico: se vuelve a buscar la mas cercana y se queda fija
            func(menuEnlace).enlace = null;
            func(menuEnlace).autoFijo = null;
        }
        else if (idx - 1 < lista.size())
            func(menuEnlace).enlace = lista.get(idx - 1).pos();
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
        if (menuObjetos >= 0) {
            desplazObjetos -= (int) Math.signum(delta);
            return true;
        }
        if (pestana == P_GUARDADAS) {
            desplazGuardadas -= (int) Math.signum(delta);
            return true;
        }
        if (pestana == P_SEMAFORO && !hayVentanita() && mx >= guiLeft + FILA_X - 4 && enZona(my) && maxDesplaz() > 0) {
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
            if (menuObjetos >= 0 && buscadorObjetos != null && buscadorObjetos.keyPressed(key, scan, mods))
                return true;
            return true;
        }
        if (campoNombre.isFocused() && (key == 257 || key == 335)) { // intro: deja de editar el nombre
            campoNombre.setFocused(false);
            return true;
        }
        if (campoRenombrar != null) {
            if (key == 257 || key == 335 || key == 256) {
                if (key == 256)
                    campoRenombrar.setValue("");
                terminarRenombrar();
                return true;
            }
            return campoRenombrar.keyPressed(key, scan, mods) || true;
        }
        if (campoConfig.isFocused() && (key == 257 || key == 335)) { // intro en el nombre: guarda
            guardarConfiguracion();
            campoConfig.setFocused(false);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (menuEnlace >= 0 && buscador != null)
            return buscador.charTyped(c, mods);
        if (menuObjetos >= 0 && buscadorObjetos != null)
            return buscadorObjetos.charTyped(c, mods);
        if (hayVentanita())
            return true;
        if (campoRenombrar != null)
            return campoRenombrar.charTyped(c, mods);
        return super.charTyped(c, mods);
    }

    private void sonido() {
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance
                .forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.25f));
    }

    // ------------------------------------------------------------------------------------------ utilidades

    /**
     * Disco centrado en el pixel (cx, cy) (diametro impar). Lo demas de la silueta tambien se centra en ese pixel:
     * de cx - a a cx + a + 1.
     */
    private static void disco(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int media = (int) Math.round(Math.sqrt(r * r - dy * dy + 0.5));
            g.fill(cx - media, cy + dy, cx + media + 1, cy + dy + 1, color);
        }
    }

    /** Rectangulo centrado en el pixel cx (de cx - media a cx + media, ambos incluidos). */
    private static void rectC(GuiGraphics g, int cx, int media, int y0, int y1, int color) {
        g.fill(cx - media, y0, cx + media + 1, y1, color);
    }

    /**
     * Numero de la luz i centrado al pixel en un cuadrado de {@code lado} px (impar) del color {@code fondo}: sin
     * sombra (la sombra lo descentra), blanco sobre colores oscuros y casi negro sobre los claros.
     */
    private void numeroCentrado(GuiGraphics g, int i, int x, int y, int lado, int fondo) {
        int luz = ((fondo >> 16 & 0xFF) * 3 + (fondo >> 8 & 0xFF) * 6 + (fondo & 0xFF)) / 10;
        textoCentrado(g, String.valueOf(i + 1), x, y, lado, lado, luz > 150 ? 0x1E1E1E : 0xFFFFFF, false);
    }

    /** Texto centrado de verdad en una caja (el ancho de la fuente incluye 1 px de espacio al final). */
    private void textoCentrado(GuiGraphics g, String texto, int x, int y, int w, int h, int color, boolean sombra) {
        int ancho = font.width(texto) - 1;
        g.drawString(font, texto, x + Math.round((w - ancho) / 2f), y + Math.round((h - 7) / 2f), color, sombra);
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
