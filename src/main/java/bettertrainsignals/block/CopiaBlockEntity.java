package bettertrainsignals.block;

import bettertrainsignals.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Lo que guardan los postes copycat: el bloque cuya textura copian (null = la textura de copycat de Create).
 * El cliente lo pasa al modelo (ModelData) y {@code ModeloCopia} cambia las texturas.
 */
public class CopiaBlockEntity extends BlockEntity {
    private BlockState material;
    /** Material de la mitad de arriba (medio poste doble). */
    private BlockState arriba;

    public CopiaBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.COPIA_BE.get(), pos, state);
    }

    protected CopiaBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> tipo, BlockPos pos, BlockState state) {
        super(tipo, pos, state);
    }

    public BlockState getMaterial() {
        return material;
    }

    public BlockState getMaterial(boolean deArriba) {
        return deArriba ? arriba : material;
    }

    public void setMaterial(BlockState nuevo) {
        setMaterial(false, nuevo);
    }

    public void setMaterial(boolean deArriba, BlockState nuevo) {
        if (deArriba)
            arriba = nuevo;
        else
            material = nuevo;
        setChanged();
        if (level != null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        if (material != null)
            tag.put("Material", NbtUtils.writeBlockState(material));
        if (arriba != null)
            tag.put("Arriba", NbtUtils.writeBlockState(arriba));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        BlockState antes = material, antesArriba = arriba;
        material = leer(tag, "Material");
        arriba = leer(tag, "Arriba");
        if (level != null && level.isClientSide && (antes != material || antesArriba != arriba)) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        }
    }

    private static BlockState leer(CompoundTag tag, String clave) {
        if (!tag.contains(clave))
            return null;
        BlockState s = NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(),
                tag.getCompound(clave));
        return s.isAir() ? null : s;
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registros) {
        return saveWithoutMetadata(registros);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt,
                             net.minecraft.core.HolderLookup.Provider registros) {
        loadAdditional(pkt.getTag(), registros);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(Materiales.PROPIEDAD, new Materiales(material, arriba)).build();
    }
}
