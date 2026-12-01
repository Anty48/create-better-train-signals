package bettertrainsignals.dev;

import java.util.List;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import bettertrainsignals.BetterTrainSignals;
import bettertrainsignals.ModBlocks;
import bettertrainsignals.block.CopiaBlockEntity;
import bettertrainsignals.block.MedioPosteBlock;
import bettertrainsignals.block.SemaforoBlock;
import bettertrainsignals.block.SemaforoBlockEntity;
import bettertrainsignals.senal.ConfigSemaforo;
import bettertrainsignals.senal.Estilos;
import bettertrainsignals.senal.Indicacion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Prueba automatica de lo que solo se ve en el juego (dejar un archivo run/autotest.flag y lanzar runClient; el
 * archivo se borra al usarlo): mundo plano
 * propio, todos los estilos con una luz encendida por redstone y los copycats con material, capturas en
 * run/screenshots/autotest_*.png, y se cierra sola. Pensada para no molestar: ventana oculta, distancia de render 4
 * y 30 FPS (las opciones del jugador se dejan como estaban).
 */
@Mod.EventBusSubscriber(modid = BetterTrainSignals.MOD_ID, value = Dist.CLIENT)
public final class AutoTest {
    private static final Logger LOG = LogUtils.getLogger();
    public static final boolean ACTIVO = Boolean.getBoolean("bettertrainsignals.autotest") || consumirFlag();
    private static final String MUNDO = "autotest_senales";
    /** Suelo del mundo plano (la hierba esta en y = -61). */
    private static final int S = -60;

    /** Una camara: desde (x, y, z) mirando a (mx, my, mz). */
    private record Vista(String nombre, double x, double y, double z, double mx, double my, double mz) {}

    /** Primeros planos (a 3 bloques, en diagonal): asi se ve si alguna cara parpadea (Z-fighting). */
    private static final List<Vista> VISTAS = vistas();

    private static List<Vista> vistas() {
        List<Vista> v = new java.util.ArrayList<>();
        for (int e = 0; e < Estilos.CUANTOS; e++) { // altos: x = e * 4, cabeza en y = S + 1
            int x = e * 4;
            v.add(new Vista("alto" + e + "_frente", x + 2.2, S + 2.2, 3.4, x, S + 2.4, 0.4));
            v.add(new Vista("alto" + e + "_detras", x - 2.2, S + 2.2, -3.2, x, S + 2.4, 0.5));
        }
        for (int e = 0; e < Estilos.CUANTOS; e++) { // bajas: x = 40 + e * 3, en el suelo
            int x = 40 + e * 3;
            v.add(new Vista("bajo" + e, x + 1.6, S + 0.6, 2.6, x + 0.5, S + 0.6, 0.5));
        }
        // copycats: semaforo con hojas (80), con piedra (83), vacio (86); postes con hojas (89), piedra (91), doble (93)
        v.add(new Vista("copycat_semaforos_detras", 83.5, S + 2.2, -3.5, 83.5, S + 2, 0.5));
        v.add(new Vista("copycat_postes", 91.5, S + 1.2, 3.5, 91.5, S + 1, 0.5));
        v.add(new Vista("copycat_semaforos_frente", 83.5, S + 2.2, 4.5, 83.5, S + 2, 0.5));
        return v;
    }

    private static boolean empezado;
    private static int ticks, paso = -1, espera;
    private static int distanciaAntes, fpsAntes;

    private AutoTest() {}

    private static boolean consumirFlag() {
        java.io.File flag = new java.io.File("autotest.flag");
        return flag.isFile() && flag.delete();
    }

    /** Desde ClientSetup (hilo principal, durante la carga): esconder la ventana lo antes posible. */
    public static void esconderVentana() {
        if (ACTIVO)
            org.lwjgl.glfw.GLFW.glfwHideWindow(Minecraft.getInstance().getWindow().getWindow());
    }

    @SubscribeEvent
    public static void alAbrirPantalla(ScreenEvent.Init.Post event) {
        if (!ACTIVO || empezado
                || !(event.getScreen() instanceof TitleScreen || event.getScreen() instanceof AccessibilityOnboardingScreen))
            return;
        empezado = true;
        Minecraft mc = Minecraft.getInstance();
        esconderVentana();
        mc.options.onboardAccessibility = false;
        mc.options.pauseOnLostFocus = false;
        distanciaAntes = mc.options.renderDistance().get();
        fpsAntes = mc.options.framerateLimit().get();
        mc.options.renderDistance().set(4);
        mc.options.framerateLimit().set(30);
        try (var acceso = mc.getLevelSource().createAccess(MUNDO)) {
            acceso.deleteLevel();
        } catch (Exception e) {
            LOG.info("[autotest] no habia mundo previo ({})", e.toString());
        }
        GameRules reglas = new GameRules();
        reglas.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        reglas.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        reglas.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        LevelSettings ajustes = new LevelSettings(MUNDO, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, reglas,
                WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(MUNDO, ajustes, new WorldOptions(0L, false, false),
                r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    @SubscribeEvent
    public static void alTick(TickEvent.ClientTickEvent event) {
        if (!ACTIVO || event.phase != TickEvent.Phase.END)
            return;
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || mc.level == null || server == null)
            return;
        ticks++;
        if (paso == -1) {
            if (ticks > 40) {
                server.execute(() -> montar(server));
                mc.options.hideGui = true;
                paso = 0;
                espera = 0;
            }
            return;
        }
        if (paso < VISTAS.size()) {
            Vista v = VISTAS.get(paso);
            if (espera == 0)
                server.execute(() -> mover(server, v));
            espera++;
            int hasta = paso == 0 ? 120 : 30; // la primera espera tambien a que se pinten los chunks
            if (espera == hasta)
                Screenshot.grab(mc.gameDirectory, "autotest_" + v.nombre() + ".png", mc.getMainRenderTarget(),
                        msg -> LOG.info("[autotest] {}", msg.getString()));
            if (espera > hasta) {
                if (paso == 0)
                    comprobar(server);
                paso++;
                espera = 0;
            }
            return;
        }
        if (paso == VISTAS.size()) {
            paso++;
            mc.options.renderDistance().set(distanciaAntes);
            mc.options.framerateLimit().set(fpsAntes);
            LOG.info("[autotest] terminado, cerrando");
            mc.stop();
        }
    }

    // ------------------------------------------------------------------ escena

    private static void montar(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setDayTime(6000);
        // estilos altos: poste + semaforo de 3 luces; la de arriba en Redstone, encendida por un bloque de redstone
        // detras del poste (prueba de paso la redstone)
        for (int e = 0; e < Estilos.CUANTOS; e++)
            semaforo(level, new BlockPos(e * 4, S, 0), ModBlocks.SEMAFORO.get(), e, true, null);
        // senales bajas, en el suelo
        for (int e = 0; e < Estilos.CUANTOS; e++)
            semaforo(level, new BlockPos(40 + e * 3, S, 0), ModBlocks.SEMAFORO_BAJO.get(), e, false, null);
        // copycats: semaforo con hojas (tinte), con piedra y sin material; postes con hojas y piedra, medio poste
        // doble con hojas abajo y piedra arriba; y un poste normal para comparar
        BlockState hojas = Blocks.OAK_LEAVES.defaultBlockState(), piedra = Blocks.STONE.defaultBlockState();
        semaforo(level, new BlockPos(80, S, 0), ModBlocks.SEMAFORO_COPIA.get(), 0, true, hojas);
        semaforo(level, new BlockPos(83, S, 0), ModBlocks.SEMAFORO_COPIA.get(), 0, true, piedra);
        semaforo(level, new BlockPos(86, S, 0), ModBlocks.SEMAFORO_COPIA.get(), 0, true, Blocks.AIR.defaultBlockState());
        for (int dy = 0; dy < 2; dy++) {
            poste(level, new BlockPos(89, S + dy, 0), ModBlocks.POSTE_COPIA.get().defaultBlockState(), hojas, null);
            poste(level, new BlockPos(91, S + dy, 0), ModBlocks.POSTE_COPIA.get().defaultBlockState(), piedra, null);
            poste(level, new BlockPos(93, S + dy, 0),
                    ModBlocks.MEDIO_POSTE_COPIA.get().defaultBlockState().setValue(MedioPosteBlock.DOBLE, true), hojas, piedra);
            level.setBlock(new BlockPos(95, S + dy, 0), ModBlocks.POSTE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        ServerPlayer jugador = server.getPlayerList().getPlayers().get(0);
        jugador.getAbilities().flying = true;
        jugador.onUpdateAbilities();
    }

    private static void semaforo(ServerLevel level, BlockPos base, SemaforoBlock bloque, int estilo, boolean conPoste,
                                 BlockState material) {
        BlockPos pos = conPoste ? base.above() : base;
        if (conPoste)
            level.setBlock(base, ModBlocks.POSTE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, bloque.defaultBlockState().setValue(SemaforoBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(pos) instanceof SemaforoBlockEntity be))
            return;
        be.config.estilo = estilo;
        if (bloque.lucesFijas(estilo) > 0) {
            be.config.luces.clear();
            be.config.luces.addAll(bloque.lucesPorDefecto(estilo));
        }
        ConfigSemaforo.Luz primera = be.config.luces.get(0);
        be.config.luces.set(0, new ConfigSemaforo.Luz(primera.color(), Indicacion.REDSTONE, null));
        if (material != null)
            be.setMaterialPoste(material.isAir() ? null : material);
        be.ajustarEstadoLuces();
        be.notifyUpdate();
        // redstone detras (al norte) del poste o de la senal baja
        level.setBlock(base.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void poste(ServerLevel level, BlockPos pos, BlockState estado, BlockState abajo, BlockState arriba) {
        level.setBlock(pos, estado, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof CopiaBlockEntity be) {
            be.setMaterial(false, abajo);
            if (arriba != null)
                be.setMaterial(true, arriba);
        }
    }

    /** Comprobaciones de logica que se pueden leer en el log (ya ha pasado tiempo de sobra para varios ticks). */
    private static void comprobar(MinecraftServer server) {
        server.execute(() -> {
            ServerLevel level = server.overworld();
            int bien = 0, total = 0;
            for (int e = 0; e < Estilos.CUANTOS; e++) {
                BlockPos pos = new BlockPos(e * 4, S + 1, 0);
                if (level.getBlockEntity(pos) instanceof SemaforoBlockEntity be) {
                    total++;
                    BlockState st = level.getBlockState(pos);
                    boolean ok = be.encendida(0) && !st.getValue(SemaforoBlock.POWERED)
                            && st.getValue(SemaforoBlock.ESTILO) == e;
                    if (ok)
                        bien++;
                    else
                        LOG.warn("[autotest] FALLO alto estilo {}: luz0={} powered={} estilo={}", e, be.encendida(0),
                                st.getValue(SemaforoBlock.POWERED), st.getValue(SemaforoBlock.ESTILO));
                }
            }
            LOG.info("[autotest] redstone + estilo (altos): {}/{} bien", bien, total);
        });
    }

    private static void mover(MinecraftServer server, Vista v) {
        ServerPlayer jugador = server.getPlayerList().getPlayers().get(0);
        double dx = v.mx() - v.x(), dy = v.my() - (v.y() + jugador.getEyeHeight()), dz = v.mz() - v.z();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        jugador.teleportTo(server.overworld(), v.x(), v.y(), v.z(), yaw, pitch);
    }
}
