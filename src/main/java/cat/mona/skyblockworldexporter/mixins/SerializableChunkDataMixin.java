package cat.mona.skyblockworldexporter.mixins;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SerializableChunkData.class)
public class SerializableChunkDataMixin {

    @WrapMethod(method = "parse")
    private static SerializableChunkData wrap(LevelHeightAccessor levelHeight, PalettedContainerFactory containerFactory, CompoundTag chunkData, Operation<SerializableChunkData> original) {

        try {
            System.out.println("Parsing " + chunkData.getIntOr("xPos", 0) + " - " + chunkData.getIntOr("zPos", 0));
            return original.call(levelHeight, containerFactory, chunkData);
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }
}
