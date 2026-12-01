package bettertrainsignals.block;

import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * Bloque cuya textura copia un copycat del mod (postes copycat y el mastil del semaforo copycat). Viaja en el
 * ModelData del bloque hasta {@code ModeloCopia}. Null = todavia sin material (textura de copycat de Create).
 * {@code arriba} es el de la mitad de arriba de un medio poste doble.
 */
public record Materiales(BlockState material, BlockState arriba) {
    public static final ModelProperty<Materiales> PROPIEDAD = new ModelProperty<>();

    /** Si la textura de ese bloque se puede copiar: bloques con modelo normal (no aire, no invisibles, no BE raros). */
    public static boolean copiable(BlockState estado) {
        return estado != null && !estado.isAir()
                && estado.getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL;
    }
}
