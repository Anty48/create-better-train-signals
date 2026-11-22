package bettertrainsignals.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import bettertrainsignals.block.SemaforoBlockEntity;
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
 * Escena del anuncio de parada (estructura en assets/bettertrainsignals/ponder/anuncio_parada.nbt, la genera
 * tools/generar_recursos.py): dos semaforos en una via recta, el 1 anuncia la parada del 2, y pasa un tren
 * hacia el sur, con los semaforos mirando a la camara.
 */
public final class EscenasPonder {

    public static void anuncioParada(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("anuncio_parada", "Announcing a stop");
        scene.configureBasePlate(0, 5, 15);
        scene.scaleSceneView(0.65f);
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
