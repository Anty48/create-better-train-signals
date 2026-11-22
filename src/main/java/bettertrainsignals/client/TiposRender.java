package bettertrainsignals.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Tipos de render de las luces encendidas. Los dos usan el shader del rayo del faro (sin sombreado ni luz del
 * mundo: el color sale tal cual, a brillo maximo).
 * <ul>
 * <li>CRISTAL: translucido que escribe profundidad. Si no la escribe, Ponder pinta los bloques despues y la placa
 * lo tapa (pasaba con beaconBeam).</li>
 * <li>BRILLO: el mismo cristal otra vez, sumando color (aditivo). Donde se juntan mas capas del cristal (el centro)
 * brilla mas, asi que parece que la luz sale de dentro.</li>
 * </ul>
 */
public final class TiposRender extends RenderType {

    public static final RenderType CRISTAL = create("bettertrainsignals_cristal", DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS, 256, false, true, CompositeState.builder()
                    .setShaderState(RENDERTYPE_BEACON_BEAM_SHADER)
                    .setTextureState(new TextureStateShard(InventoryMenu.BLOCK_ATLAS, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_DEPTH_WRITE)
                    .createCompositeState(false));

    public static final RenderType BRILLO = create("bettertrainsignals_brillo", DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS, 256, false, true, CompositeState.builder()
                    .setShaderState(RENDERTYPE_BEACON_BEAM_SHADER)
                    .setTextureState(new TextureStateShard(InventoryMenu.BLOCK_ATLAS, false, false))
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private TiposRender(String nombre, VertexFormat formato, VertexFormat.Mode modo, int tam, boolean afecta,
                        boolean ordenar, Runnable antes, Runnable despues) {
        super(nombre, formato, modo, tam, afecta, ordenar, antes, despues);
    }
}
