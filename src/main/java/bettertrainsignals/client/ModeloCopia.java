package bettertrainsignals.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import bettertrainsignals.block.Materiales;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Modelo de los copycats del mod (como los de Create, pero cambiando texturas en lugar de recortar el otro modelo):
 * cada cara con una de las texturas de la lista se pinta con la textura de ese lado del bloque material, con la
 * misma UV relativa. Sin material, esas caras llevan {@code siVacio} (la textura de copycat de Create). Lo demas
 * (en el semaforo copycat: la placa, las viseras...) se queda como esta.
 */
public class ModeloCopia extends BakedModelWrapper<BakedModel> {
    /** Textura de cada lado de cada bloque material (se vacia al recargar recursos). */
    private static final Map<BlockState, TextureAtlasSprite[]> CACHE = new ConcurrentHashMap<>();

    private final Set<ResourceLocation> cambiables;
    private final ResourceLocation siVacio;

    public ModeloCopia(BakedModel original, Set<ResourceLocation> cambiables, ResourceLocation siVacio) {
        super(original);
        this.cambiables = cambiables;
        this.siVacio = siVacio;
    }

    public static void vaciarCache() {
        CACHE.clear();
        TINTES.clear();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType tipo) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, tipo);
        Materiales m = data.get(Materiales.PROPIEDAD);
        BlockState abajo = m == null ? null : m.material(), arriba = m == null ? null : m.arriba();
        boolean doble = state != null && bettertrainsignals.block.MedioPosteBlock.doble(state);
        boolean diagonal = state != null && bettertrainsignals.block.Diagonal.es(state);
        if (abajo == null && arriba == null && siVacio == null)
            return quads;
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad q : quads) {
            if (!cambiables.contains(q.getSprite().contents().name())) {
                out.add(q);
                continue;
            }
            // medio poste doble: las caras de la mitad de arriba llevan su propio material
            BlockState material = doble && yMinima(q) >= 0.5f - 1e-3f ? arriba : abajo;
            if (material == null && siVacio == null) {
                out.add(q);
                continue;
            }
            float[][] p = posiciones(q, diagonal);
            Direction lado = direccion(p, q.getDirection());
            TextureAtlasSprite nueva = material != null ? sprite(material, lado)
                    : Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(siVacio);
            // el tinte del material (hojas, cesped...) va desplazado: ClientSetup lo pide a los colores del material
            int tinte = material != null ? tinte(material, lado) : -1;
            out.add(cambiar(q, p, lado, nueva, tinte < 0 ? -1 : TINTE_MATERIAL + tinte));
        }
        return out;
    }

    private static float yMinima(BakedQuad q) {
        int[] v = q.getVertices();
        int paso = v.length / 4;
        float y = Float.MAX_VALUE;
        for (int i = 0; i < 4; i++)
            y = Math.min(y, Float.intBitsToFloat(v[i * paso + 1]));
        return y;
    }

    /**
     * El mismo quad con la textura nueva, con la UV sacada de la posicion de cada vertice en el bloque (como los
     * copycats de Create): el material sale a escala 1:1 y alineado entre piezas, sea cual sea la UV original.
     */
    /** Los tintes del material se piden como TINTE_MATERIAL + su tinte (el 0 es el color del semaforo). */
    public static final int TINTE_MATERIAL = 100;
    private static final Map<BlockState, int[]> TINTES = new ConcurrentHashMap<>();

    private static int tinte(BlockState material, Direction lado) {
        return TINTES.computeIfAbsent(material, m -> {
            BakedModel modelo = Minecraft.getInstance().getBlockRenderer().getBlockModel(m);
            int[] res = new int[6];
            RandomSource azar = RandomSource.create(42);
            for (Direction d : Direction.values()) {
                List<BakedQuad> qs = modelo.getQuads(m, d, azar, ModelData.EMPTY, null);
                res[d.ordinal()] = qs.isEmpty() ? -1 : qs.get(0).getTintIndex();
            }
            return res;
        })[lado.ordinal()];
    }

    /**
     * Posiciones de los 4 vertices. En diagonal el modelo esta girado 45 grados (ver tools/generar_recursos.py):
     * se deshace el giro, asi las caras vuelven a mirar a una direccion recta y la textura no sale estirada.
     */
    private static float[][] posiciones(BakedQuad q, boolean diagonal) {
        int[] v = q.getVertices();
        int paso = v.length / 4;
        float[][] p = new float[4][3];
        float c = (float) Math.cos(Math.PI / 4), s = (float) Math.sin(Math.PI / 4);
        for (int i = 0; i < 4; i++) {
            int o = i * paso;
            float x = Float.intBitsToFloat(v[o]), y = Float.intBitsToFloat(v[o + 1]), z = Float.intBitsToFloat(v[o + 2]);
            if (diagonal) { // giro de +45 grados en Y (el modelo lleva -45) alrededor del centro del bloque
                float dx = x - 0.5f, dz = z - 0.5f;
                x = 0.5f + dx * c + dz * s;
                z = 0.5f - dx * s + dz * c;
            }
            p[i] = new float[] {x, y, z};
        }
        return p;
    }

    /** Direccion de la cara segun su normal (la de las posiciones ya sin girar). */
    private static Direction direccion(float[][] p, Direction siNo) {
        float ax = p[1][0] - p[0][0], ay = p[1][1] - p[0][1], az = p[1][2] - p[0][2];
        float bx = p[2][0] - p[0][0], by = p[2][1] - p[0][1], bz = p[2][2] - p[0][2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        if (nx * nx + ny * ny + nz * nz < 1e-12f)
            return siNo;
        return Direction.getNearest(nx, ny, nz);
    }

    private static BakedQuad cambiar(BakedQuad q, float[][] p, Direction d, TextureAtlasSprite nueva, int tinte) {
        int[] v = q.getVertices().clone();
        int paso = v.length / 4;
        float[][] uv = new float[4][2];
        float minU = Float.MAX_VALUE, minV = Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            float x = p[i][0], y = p[i][1], z = p[i][2];
            float[] c = switch (d) {
                case UP -> new float[] {x, z};
                case DOWN -> new float[] {x, 1 - z};
                case NORTH -> new float[] {1 - x, 1 - y};
                case SOUTH -> new float[] {x, 1 - y};
                case WEST -> new float[] {z, 1 - y};
                case EAST -> new float[] {1 - z, 1 - y};
            };
            uv[i] = c;
            minU = Math.min(minU, c[0]);
            minV = Math.min(minV, c[1]);
        }
        // piezas que pasan de un bloque (el mastil sube por encima): se llevan al primer bloque de textura
        // margen: hay piezas que se pasan una centesima del bloque (y = 16.01) y no deben saltar al bloque de al lado
        float baseU = (float) Math.floor(minU + 0.02f), baseV = (float) Math.floor(minV + 0.02f);
        for (int i = 0; i < 4; i++) {
            int o = i * paso;
            float u = Math.max(0, Math.min(1, uv[i][0] - baseU)), w = Math.max(0, Math.min(1, uv[i][1] - baseV));
            v[o + 4] = Float.floatToRawIntBits(nueva.getU(u)); // en 1.21 getU/getV van de 0 a 1 (en 1.20 era 0..16)
            v[o + 5] = Float.floatToRawIntBits(nueva.getV(w));
        }
        return new BakedQuad(v, tinte, q.getDirection(), nueva, q.isShade(), q.hasAmbientOcclusion());
    }

    private static TextureAtlasSprite sprite(BlockState material, Direction lado) {
        return CACHE.computeIfAbsent(material, ModeloCopia::leer)[lado.ordinal()];
    }

    private static TextureAtlasSprite[] leer(BlockState material) {
        BakedModel modelo = Minecraft.getInstance().getBlockRenderer().getBlockModel(material);
        RandomSource azar = RandomSource.create(42);
        TextureAtlasSprite[] res = new TextureAtlasSprite[6];
        for (Direction d : Direction.values()) {
            List<BakedQuad> qs = modelo.getQuads(material, d, azar, ModelData.EMPTY, null);
            if (qs.isEmpty())
                for (BakedQuad q : modelo.getQuads(material, null, azar, ModelData.EMPTY, null))
                    if (q.getDirection() == d) {
                        qs = List.of(q);
                        break;
                    }
            res[d.ordinal()] = qs.isEmpty() ? modelo.getParticleIcon(ModelData.EMPTY) : qs.get(0).getSprite();
        }
        return res;
    }
}
