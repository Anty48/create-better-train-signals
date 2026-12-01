package bettertrainsignals.block;

import bettertrainsignals.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Poste con placa: el texto de la placa (hasta {@link #MAX} simbolos) y, en la version copycat, el material del
 * poste (lo hereda de {@link CopiaBlockEntity}).
 */
public class PlacaBlockEntity extends CopiaBlockEntity {
    public static final int MAX = 6;
    private String texto = "";

    public PlacaBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PLACA_BE.get(), pos, state);
    }

    public String getTexto() {
        return texto;
    }

    public void setTexto(String nuevo) {
        texto = limpiar(nuevo);
        setChanged();
        if (level != null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    /** Como mucho MAX simbolos (cuenta caracteres de verdad, no unidades UTF-16) y sin saltos de linea. */
    public static String limpiar(String s) {
        if (s == null)
            return "";
        s = s.replace('\n', ' ').replace('\r', ' ');
        int n = s.codePointCount(0, s.length());
        return n <= MAX ? s : s.substring(0, s.offsetByCodePoints(0, MAX));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.putString("Texto", texto);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        texto = limpiar(tag.getString("Texto"));
    }
}
