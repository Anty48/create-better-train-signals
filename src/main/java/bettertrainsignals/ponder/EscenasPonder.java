package bettertrainsignals.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import bettertrainsignals.block.SemaforoBlock;
import bettertrainsignals.block.SemaforoBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Escenas de Ponder (estructuras en assets/bettertrainsignals/ponder/, las genera tools/generar_recursos.py):
 * anuncio_parada.nbt tiene dos semaforos en una via recta (el 1 anuncia la parada del 2) y tres_semaforos.nbt
 * tres (el 1 anuncia precaucion del 2, que anuncia la parada del 3). El tren llega por el norte y los semaforos
 * miran a la camara. En Ponder las luces no se calculan: las pone cada escena (bits de "Encendidas").
 */
public final class EscenasPonder {

    public static void anuncioParada(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("anuncio_parada", "Announcing a stop");
        scene.configureBasePlate(-4, 5, 15); // cuadrado de 15 centrado en la via (x = 3)
        scene.removeShadow(); // la sombra es del cuadrado entero, no de la estructura (7 de ancho)
        scene.scaleSceneView(0.6f);
        scene.showBasePlate();
        scene.idle(10);

        // via a lo largo de Z; los semaforos miran al norte, hacia la camara y hacia el tren, que llega por el norte
        BlockPos semaforo1 = util.grid().at(1, 2, 10);
        BlockPos semaforo2 = util.grid().at(1, 2, 16);
        Selection via = util.select().fromTo(3, 1, 5, 3, 1, 19);
        Selection grupo1 = util.select().fromTo(1, 1, 10, 1, 3, 10);
        Selection grupo2 = util.select().fromTo(1, 1, 16, 1, 3, 16);
        Selection tren = util.select().fromTo(2, 2, 0, 4, 3, 4);

        scene.world().showSection(via, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(grupo1, Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(grupo2, Direction.DOWN);
        scene.idle(20);

        Vec3 luces1 = new Vec3(1.5, 3.6, 10.3);
        Vec3 luces2 = new Vec3(1.5, 3.6, 16.3);
        scene.overlay().showText(60)
                .text("This signal is called Signal 1...")
                .pointAt(luces1)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(70);
        scene.overlay().showText(60)
                .text("...and this one, Signal 2")
                .pointAt(luces2)
                .placeNearTarget();
        scene.idle(70);

        scene.overlay().showLine(PonderPalette.OUTPUT, luces1, luces2, 90);
        scene.overlay().showText(90)
                .text("In Signal 1's window, its bottom light is set to Stop announcement, linked to Signal 2")
                .pointAt(new Vec3(1.5, 3.0, 10.3))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        // llega el tren por el norte
        ElementLink<WorldSectionElement> trenLink = scene.world().showIndependentSection(tren, Direction.DOWN);
        scene.idle(15);
        BlockPos bogie = util.grid().at(3, 2, 2);

        mover(scene, trenLink, bogie, 7, 35); // la cabeza pasa el semaforo 1
        luces(scene, util, semaforo1, VIA_OCUPADA);
        mover(scene, trenLink, bogie, 6, 30); // la cabeza pasa el semaforo 2
        luces(scene, util, semaforo2, VIA_OCUPADA);
        mover(scene, trenLink, bogie, 5, 25); // la cola sale de la seccion del semaforo 1
        luces(scene, util, semaforo1, ANUNCIO_PARADA);
        scene.idle(10);

        scene.overlay().showText(80)
                .text("While Signal 2 shows Track occupied...")
                .pointAt(luces2)
                .placeNearTarget()
                .colored(PonderPalette.RED)
                .attachKeyFrame();
        scene.idle(40);
        scene.overlay().showText(80)
                .text("...Signal 1 shows Stop announcement")
                .pointAt(luces1)
                .placeNearTarget()
                .colored(PonderPalette.OUTPUT);
        scene.idle(90);

        mover(scene, trenLink, bogie, 10, 50); // el tren se va
        luces(scene, util, semaforo2, VIA_LIBRE);
        luces(scene, util, semaforo1, VIA_LIBRE);
        scene.world().hideIndependentSection(trenLink, Direction.UP);
        scene.idle(15);

        scene.overlay().showControls(luces1.add(0, 0.8, 0), Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(80)
                .text("Right-click a signal to name it, change its lights and pick the signal it announces")
                .pointAt(luces1)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }

    // ------------------------------------------------------------------------------------------ escenas nuevas

    /** Base comun de las escenas de dos semaforos: placa, via y los dos semaforos. */
    private static void dosSemaforos(CreateSceneBuilder scene, SceneBuildingUtil util) {
        scene.configureBasePlate(-4, 5, 15); // cuadrado de 15 centrado en la via (x = 3)
        scene.removeShadow(); // la sombra es del cuadrado entero, no de la estructura (7 de ancho)
        scene.scaleSceneView(0.6f);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3, 1, 5, 3, 1, 19), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 10, 1, 3, 10), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(1, 1, 16, 1, 3, 16), Direction.DOWN);
        scene.idle(20);
    }

    /** Cambia una luz de la configuracion de un semaforo de la escena. */
    private static void luzConfig(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos pos, int luz,
                                  java.util.function.Consumer<CompoundTag> cambio) {
        scene.world().modifyBlockEntityNBT(util.select().position(pos), SemaforoBlockEntity.class, nbt -> {
            ListTag luces = nbt.getCompound("Config").getList("Luces", Tag.TAG_COMPOUND);
            if (luz < luces.size())
                cambio.accept(luces.getCompound(luz));
        });
    }

    public static void parpadeo(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("parpadeo", "Flashing lights");
        dosSemaforos(scene, util);
        BlockPos s1 = util.grid().at(1, 2, 10), s2 = util.grid().at(1, 2, 16);
        Vec3 luces1 = new Vec3(1.5, 3.6, 10.3), luces2 = new Vec3(1.5, 3.6, 16.3);

        scene.overlay().showText(80)
                .text("In the signal window, the bulb button next to each light's color opens its options")
                .pointAt(luces1).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        luzConfig(scene, util, s1, 2, t -> t.putBoolean("Parpadea", true));
        luces(scene, util, s1, ANUNCIO_PARADA);
        scene.overlay().showText(80)
                .text("With Flashing on, the light blinks once per second while it is lit")
                .pointAt(luces1).placeNearTarget().colored(PonderPalette.OUTPUT).attachKeyFrame();
        scene.idle(90);
        luzConfig(scene, util, s2, 0, t -> t.putBoolean("Parpadea", true));
        luces(scene, util, s2, VIA_LIBRE);
        scene.overlay().showText(90)
                .text("Use it for aspects that blink, like a flashing yellow or a flashing green")
                .pointAt(luces2).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void retardo(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("retardo", "Lights that stay on after the train");
        dosSemaforos(scene, util);
        BlockPos s1 = util.grid().at(1, 2, 10), s2 = util.grid().at(1, 2, 16);
        Vec3 luces2 = new Vec3(1.5, 3.6, 16.3);
        luzConfig(scene, util, s2, 1, t -> t.putInt("Retardo", 3));

        scene.overlay().showText(90)
                .text("In a light's options, 'Stays on after train' keeps it lit a few seconds after it should go out")
                .pointAt(luces2).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(60)
                .text("Here, the red light of Signal 2 stays on for 3 seconds")
                .pointAt(luces2).placeNearTarget().colored(PonderPalette.RED);
        scene.idle(70);

        ElementLink<WorldSectionElement> tren = scene.world().showIndependentSection(util.select().fromTo(2, 2, 0, 4, 3, 4), Direction.DOWN);
        scene.idle(15);
        BlockPos bogie = util.grid().at(3, 2, 2);
        mover(scene, tren, bogie, 7, 35);
        luces(scene, util, s1, VIA_OCUPADA);
        mover(scene, tren, bogie, 6, 30);
        luces(scene, util, s2, VIA_OCUPADA);
        mover(scene, tren, bogie, 5, 25);
        luces(scene, util, s1, ANUNCIO_PARADA);
        mover(scene, tren, bogie, 10, 50);
        scene.world().hideIndependentSection(tren, Direction.UP);
        luces(scene, util, s1, ANUNCIO_PARADA);
        scene.overlay().showText(60)
                .text("The train has left, but the red light stays on a little longer...")
                .pointAt(luces2).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(60);
        luces(scene, util, s2, VIA_LIBRE);
        luces(scene, util, s1, VIA_LIBRE);
        scene.overlay().showText(80)
                .text("...and then the signal clears. It is only visual: trains still follow the Create signal")
                .pointAt(luces2).placeNearTarget().colored(PonderPalette.GREEN);
        scene.idle(90);
        scene.markAsFinished();
    }

    /** Estructura desvio.nbt: via principal en x = 3, curva en S desde z = 9 a la via paralela x = 6; senal de cruce. */
    public static void desvioLibre(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("desvio_libre", "Occupied, branch free");
        scene.configureBasePlate(-4, 5, 15); // cuadrado de 15 centrado en la via (x = 3)
        scene.removeShadow(); // la sombra es del cuadrado entero, no de la estructura (7 de ancho)
        scene.scaleSceneView(0.6f);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3, 1, 5, 6, 1, 19), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 7, 1, 3, 7), Direction.DOWN);
        scene.idle(20);
        BlockPos s1 = util.grid().at(1, 2, 7);
        Vec3 luces1 = new Vec3(1.5, 3.6, 7.3);

        scene.overlay().showText(100)
                .text("When a signal is a cross signal before a junction, Create can show it in yellow")
                .pointAt(luces1).placeNearTarget().attachKeyFrame();
        scene.idle(110);

        // un tren se queda en la via principal, despues del desvio; la desviada sigue libre
        ElementLink<WorldSectionElement> tren = scene.world().showIndependentSection(util.select().fromTo(2, 2, 0, 4, 3, 4), Direction.DOWN);
        scene.idle(15);
        BlockPos bogie = util.grid().at(3, 2, 2);
        mover(scene, tren, bogie, 13, 60);
        luces(scene, util, s1, ANUNCIO_PARADA);
        scene.overlay().showText(100)
                .text("That yellow means one of the exits ahead is occupied, but another branch is free")
                .pointAt(new Vec3(3.5, 2.5, 15)).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(110);
        scene.overlay().showLine(PonderPalette.GREEN, new Vec3(3.5, 1.2, 9.5), new Vec3(6.5, 1.2, 18.5), 100);
        scene.overlay().showText(100)
                .text("Lights set to 'Occupied, branch free' turn on in that state")
                .pointAt(luces1).placeNearTarget().colored(PonderPalette.OUTPUT);
        scene.idle(110);
        scene.overlay().showText(100)
                .text("If no light uses it, the signal shows its Stop announcement lights instead")
                .pointAt(luces1).placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    /** Un semaforo en rojo con un tren esperando; palanca y cable al poste; la luz blanca fuerza via libre. */
    public static void redstone(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("redstone", "Redstone lights");
        scene.configureBasePlate(-4, 5, 15); // cuadrado de 15 centrado en la via (x = 3)
        scene.removeShadow(); // la sombra es del cuadrado entero, no de la estructura (7 de ancho)
        scene.scaleSceneView(0.6f);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3, 1, 5, 3, 1, 19), Direction.DOWN);
        scene.idle(10);
        BlockPos s1 = util.grid().at(1, 2, 10);
        Vec3 luces1 = new Vec3(1.5, 3.6, 10.3);
        // cuarta luz, blanca, en Redstone que fuerza via libre
        scene.world().modifyBlock(s1, st -> st.setValue(SemaforoBlock.LUCES, 4), false);
        scene.world().modifyBlockEntityNBT(util.select().position(s1), SemaforoBlockEntity.class, nbt -> {
            ListTag luces = nbt.getCompound("Config").getList("Luces", Tag.TAG_COMPOUND);
            CompoundTag blanca = new CompoundTag();
            blanca.putInt("Color", 0xF2F4FF);
            blanca.putString("Indicacion", "REDSTONE");
            blanca.putInt("Efecto", 1);
            luces.add(blanca);
        });
        luces(scene, util, s1, VIA_OCUPADA);
        scene.world().showSection(util.select().fromTo(1, 1, 10, 1, 3, 10), Direction.DOWN);
        scene.idle(15);

        ElementLink<WorldSectionElement> tren = scene.world().showIndependentSection(util.select().fromTo(2, 2, 0, 4, 3, 4), Direction.DOWN);
        scene.idle(15);
        BlockPos bogie = util.grid().at(3, 2, 2);
        mover(scene, tren, bogie, 5, 30); // se para justo antes del semaforo
        scene.overlay().showText(80)
                .text("Signal 1 shows Track occupied, and the train waits")
                .pointAt(luces1).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(90);

        // palanca y cable hasta el poste
        BlockPos palanca = util.grid().at(0, 1, 12);
        // cable dirigido: de la palanca (sur) hacia el poste (este)
        scene.world().setBlock(util.grid().at(0, 1, 10), Blocks.REDSTONE_WIRE.defaultBlockState()
                .setValue(RedStoneWireBlock.EAST, RedstoneSide.SIDE).setValue(RedStoneWireBlock.SOUTH, RedstoneSide.SIDE), false);
        scene.world().setBlock(util.grid().at(0, 1, 11), Blocks.REDSTONE_WIRE.defaultBlockState()
                .setValue(RedStoneWireBlock.NORTH, RedstoneSide.SIDE).setValue(RedStoneWireBlock.SOUTH, RedstoneSide.SIDE), false);
        scene.world().setBlock(palanca, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.NORTH), false);
        scene.world().showSection(util.select().fromTo(0, 1, 10, 0, 1, 12), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("Its white light is set to Redstone, with the effect 'Forces clear track'")
                .pointAt(luces1).placeNearTarget().attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(Vec3.atCenterOf(palanca).add(0, 0.2, 0), Pointing.DOWN, 40).rightClick();
        scene.idle(10);
        scene.world().modifyBlock(palanca, st -> st.setValue(LeverBlock.POWERED, true), false);
        for (int z = 10; z <= 11; z++)
            scene.world().modifyBlock(util.grid().at(0, 1, z), st -> st.setValue(RedStoneWireBlock.POWER, 15), false);
        luces(scene, util, s1, VIA_OCUPADA | 8); // sigue en rojo, y la blanca autoriza a pasar
        scene.overlay().showText(90)
                .text("With the lever on, the signal stays red but lights its white light: the train may pass")
                .pointAt(luces1).placeNearTarget().colored(PonderPalette.GREEN);
        scene.idle(50);
        mover(scene, tren, bogie, 12, 60);
        scene.world().hideIndependentSection(tren, Direction.UP);
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Only the lights are forced: trains still need the section ahead to be free")
                .pointAt(luces1).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(100)
                .text("In the light options, redstone can also force Track occupied, or do nothing at all (decorative)")
                .pointAt(luces1).placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void anuncioPrecaucion(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("anuncio_precaucion", "Caution announcement");
        scene.configureBasePlate(-4, 5, 15); // cuadrado de 15 centrado en la via (x = 3)
        scene.removeShadow(); // la sombra es del cuadrado entero, no de la estructura (7 de ancho)
        scene.scaleSceneView(0.6f);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3, 1, 5, 3, 1, 19), Direction.DOWN);
        scene.idle(10);
        BlockPos[] s = {util.grid().at(1, 2, 8), util.grid().at(1, 2, 12), util.grid().at(1, 2, 16)};
        Vec3[] l = new Vec3[3];
        for (int i = 0; i < 3; i++) {
            scene.world().showSection(util.select().fromTo(1, 1, s[i].getZ(), 1, 3, s[i].getZ()), Direction.DOWN);
            l[i] = new Vec3(1.5, 3.6, s[i].getZ() + 0.3);
            scene.idle(5);
        }
        scene.idle(15);

        scene.overlay().showLine(PonderPalette.OUTPUT, l[1], l[2], 80);
        scene.overlay().showText(80)
                .text("Signal 2 announces a stop at Signal 3...")
                .pointAt(l[1]).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.overlay().showLine(PonderPalette.GREEN, l[0], l[1], 90);
        scene.overlay().showText(90)
                .text("...and Signal 1's bottom light is set to Caution announcement, linked to Signal 2")
                .pointAt(l[0]).placeNearTarget();
        scene.idle(100);

        ElementLink<WorldSectionElement> tren = scene.world().showIndependentSection(util.select().fromTo(2, 2, 0, 4, 3, 4), Direction.DOWN);
        scene.idle(15);
        BlockPos bogie = util.grid().at(3, 2, 2);
        mover(scene, tren, bogie, 5, 25);
        luces(scene, util, s[0], VIA_OCUPADA);
        mover(scene, tren, bogie, 4, 20);
        luces(scene, util, s[1], VIA_OCUPADA);
        mover(scene, tren, bogie, 4, 20);
        luces(scene, util, s[2], VIA_OCUPADA);
        luces(scene, util, s[0], VIA_LIBRE);
        mover(scene, tren, bogie, 5, 25);
        luces(scene, util, s[1], ANUNCIO_PARADA);
        luces(scene, util, s[0], ANUNCIO_PARADA);
        scene.idle(10);

        scene.overlay().showText(70)
                .text("Signal 3 shows Track occupied, so Signal 2 shows Stop announcement...")
                .pointAt(l[1]).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(80);
        scene.overlay().showText(80)
                .text("...and Signal 1 shows Caution announcement")
                .pointAt(l[0]).placeNearTarget().colored(PonderPalette.OUTPUT);
        scene.idle(90);
        mover(scene, tren, bogie, 8, 40);
        scene.world().hideIndependentSection(tren, Direction.UP);
        for (BlockPos p : s)
            luces(scene, util, p, VIA_LIBRE);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("A red ! in the window warns if the linked signal can never show Stop announcement")
                .pointAt(l[0]).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(200)
                .text("It's the announcement of the announcement... an announcement\u00b2 :)")
                .pointAt(l[0]).placeNearTarget().colored(PonderPalette.BLUE);
        scene.idle(210);
        scene.markAsFinished();
    }

    private static void mover(CreateSceneBuilder scene, ElementLink<WorldSectionElement> tren, BlockPos bogie,
                              int bloques, int ticks) {
        scene.world().moveSection(tren, new Vec3(0, 0, bloques), ticks);
        scene.world().animateBogey(bogie, bloques, ticks);
        scene.idle(ticks);
    }

    /** Luces de la escena (verde, rojo, amarillo de arriba abajo): bit de la que va encendida. */
    private static final int VIA_LIBRE = 1, VIA_OCUPADA = 2, ANUNCIO_PARADA = 4;

    private static void luces(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos pos, int encendidas) {
        scene.world().modifyBlockEntityNBT(util.select().position(pos), SemaforoBlockEntity.class,
                nbt -> nbt.putInt("Encendidas", encendidas));
    }

    private EscenasPonder() {}
}
