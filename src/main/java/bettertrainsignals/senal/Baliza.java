package bettertrainsignals.senal;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Marca de la via: lo que se pinta sobre la via enlazada. CREATE (por defecto) es la placa de siempre de Create;
 * NORMAL es una baliza (tipo ASFA) con rampas de madera o de casing de Create que se escogen en la ventana;
 * PEQUENA es una baliza toda de metal. Cualquiera se puede correr hasta 3 px a cada lado.
 * La lista de materiales tiene que coincidir con la de tools/generar_recursos.py (un modelo por material).
 */
public final class Baliza {

    public enum Tipo {
        CREATE, NORMAL, PEQUENA;

        public Component nombre() {
            return Component.translatable("bettertrainsignals.baliza." + name().toLowerCase(java.util.Locale.ROOT));
        }

        public static Tipo porNombre(String nombre, Tipo defecto) {
            for (Tipo t : values())
                if (t.name().equals(nombre))
                    return t;
            return defecto;
        }
    }

    /** Bloques cuya textura pueden llevar las rampas de la baliza normal (y cuyo item sale en la ventana). */
    public static final List<ResourceLocation> MATERIALES = List.of(
            mc("oak_planks"), mc("spruce_planks"), mc("birch_planks"), mc("jungle_planks"), mc("acacia_planks"),
            mc("dark_oak_planks"), mc("mangrove_planks"), mc("cherry_planks"), mc("bamboo_planks"),
            mc("crimson_planks"), mc("warped_planks"),
            ResourceLocation.fromNamespaceAndPath("create", "andesite_casing"), ResourceLocation.fromNamespaceAndPath("create", "brass_casing"));

    public static final ResourceLocation MATERIAL_DEFECTO = MATERIALES.get(0);

    /** Metales de la baliza pequena (mismo orden que METALES de tools/generar_recursos.py). */
    public static final List<ResourceLocation> METALES = List.of(
            ResourceLocation.fromNamespaceAndPath("create", "industrial_iron_block"), ResourceLocation.fromNamespaceAndPath("create", "weathered_iron_block"),
            mc("iron_block"), mc("copper_block"), mc("oxidized_copper"),
            ResourceLocation.fromNamespaceAndPath("create", "zinc_block"), ResourceLocation.fromNamespaceAndPath("create", "brass_block"));

    public static final ResourceLocation METAL_DEFECTO = METALES.get(0);

    /** Lo que se puede escoger para ese tipo (rampas de la normal o metal de la pequena); vacio si nada. */
    public static List<ResourceLocation> opciones(Tipo tipo) {
        return tipo == Tipo.NORMAL ? MATERIALES : tipo == Tipo.PEQUENA ? METALES : List.of();
    }

    /** Ajuste lateral maximo (px) hacia cada lado. */
    public static final int MAX_LATERAL = 3;

    private static ResourceLocation mc(String nombre) {
        return ResourceLocation.fromNamespaceAndPath("minecraft", nombre);
    }

    private Baliza() {}
}
