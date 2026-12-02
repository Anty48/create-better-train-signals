package bettertrainsignals.ponder;

import java.util.List;

import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.resources.ResourceLocation;

/** Ventana de Ponder con una sola de las escenas del mod (todas cuelgan del mismo componente). */
public class PantallaPonder extends PonderUI {

    private PantallaPonder(List<PonderScene> escenas) {
        super(escenas);
    }

    /** Abre la escena con ese id (si no la encuentra, todas las del mod). */
    public static PonderUI de(ResourceLocation escena) {
        List<PonderScene> todas = PonderIndex.getSceneAccess().compile(PonderSemaforos.COMPONENTE);
        List<PonderScene> una = todas.stream().filter(s -> s.getId().getPath().equals(escena.getPath())).toList();
        return new PantallaPonder(una.isEmpty() ? todas : una);
    }
}
