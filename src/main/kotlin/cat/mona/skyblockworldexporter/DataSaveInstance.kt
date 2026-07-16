package cat.mona.skyblockworldexporter

import com.mojang.serialization.Codec
import net.minecraft.core.Holder
import net.minecraft.core.SectionPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.LongArrayTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.world.level.Level
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.chunk.PalettedContainer
import net.minecraft.world.level.chunk.PalettedContainerFactory
import net.minecraft.world.level.chunk.PalettedContainerRO
import net.minecraft.world.level.chunk.storage.RegionFileStorage
import net.minecraft.world.level.chunk.storage.RegionStorageInfo
import net.minecraft.world.level.lighting.LevelLightEngine
import net.minecraft.world.level.material.Fluid
import net.minecraft.world.ticks.SavedTick
import tech.thatgravyboat.skyblockapi.api.location.LocationAPI
import tech.thatgravyboat.skyblockapi.helpers.McClient
import tech.thatgravyboat.skyblockapi.helpers.McLevel
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Future
import kotlin.uuid.Uuid


class DataSaveInstance(val uuid: Uuid) {

    private val openTasks = mutableListOf<Future<*>>()
    private var closing: Boolean = false

    private val BLOCK_TICKS_CODEC: Codec<List<SavedTick<Block>>>  = SavedTick.codec(BuiltInRegistries.BLOCK.byNameCodec()).listOf();
    private val FLUID_TICKS_CODEC: Codec<List<SavedTick<Fluid>>>  = SavedTick.codec(BuiltInRegistries.FLUID.byNameCodec()).listOf();

    var currentIsland: SkyblockIslandGroup? = null
        set(value) {
            if (field != value) {
                shutdown()
            }
            field = value
            storage = if (value != null) {
                RegionFileStorage(RegionStorageInfo("boobs", Level.OVERWORLD, ""), path.resolve(value.name.lowercase()), true)
            } else {
                null
            }
        }
    val path: Path = SkyBlockWorldExporter.path.resolve(uuid.toHexString().take(2)).resolve(uuid.toHexString())
    private var storage: RegionFileStorage? = null
        set(value) {
            field = value
            closing = false
        }

    enum class SkyblockIslandGroup(vararg val entries: String) {
        MAIN("hub", "farming_1", "foraging_1", "mining_1", "combat_1", "combat_3", "crimson_isle", "foraging_2", "foraging_3"),
        DEEP_CAVERNS("mining_2"),
        DWARVEN_MINES("mining_3"),
        KUUDRA("kuudra"),
        JERRYS_WORKSHOP("winter"),
        DARK_AUCTION("dark_auction"),
        THE_RIFT("rift"),
        LOTUS_ATOLL("lotus_atoll"),
        BACKWATER_BAYOU("fishing_1"),
        MINESHAFT("mineshaft"),
        CRYSTAL_HOLLOWS("crystal_hollows"),
        DUNGEON_HUB("dungeon_hub"),
        SAFARI("safari"),
    }


    fun updateIslandGroup() {
        this.currentIsland = SkyblockIslandGroup.entries.find { it.entries.contains(SkyBlockWorldExporter.rawIsland) }
    }

    fun saveNow() {
        this.storage?.flush()
    }

    fun shutdown() {
        closing = true
        CompletableFuture.runAsync {
            this.openTasks.forEach {
                while (!it.isDone) {} // awaits termination of all ongoing writes :3
            }
            this.storage?.close()
        }
    }

    private fun LevelChunk.writeChunk(lightEngine: LevelLightEngine): CompoundTag {
        val chunkPos = this.pos
        val tag: CompoundTag = NbtUtils.addCurrentDataVersion(CompoundTag())
        tag.putInt("xPos", chunkPos.x())
        tag.putInt("yPos", this.minSectionY)
        tag.putInt("zPos", chunkPos.z())
        tag.putLong("LastUpdate", System.currentTimeMillis())
        tag.putLong("InhabitedTime", this.inhabitedTime)
        tag.putString("Status", "minecraft:full")
        if (!this.upgradeData.isEmpty) {
            tag.put("UpgradeData", this.upgradeData.write())
        }


        val paletteFactory = PalettedContainerFactory.create(McClient.connection?.registryAccess()!!)
        val sectionTags: ListTag = ListTag()
        val blockStatesCodec: Codec<PalettedContainer<BlockState>>  = paletteFactory.blockStatesContainerCodec()
        val biomeCodec: Codec<PalettedContainerRO<Holder<Biome>>>  = paletteFactory.biomeContainerCodec()

        for((index, section) in this.sections.withIndex()) {
            val blockLight = lightEngine.getLayerListener(LightLayer.BLOCK).getDataLayerData(SectionPos.of(chunkPos, this.getSectionYFromSectionIndex(index)))?.copy()
            val skyLight = lightEngine.getLayerListener(LightLayer.SKY).getDataLayerData(SectionPos.of(chunkPos, this.getSectionYFromSectionIndex(index)))?.copy()
            val sectionTag: CompoundTag = CompoundTag()

            sectionTag.store("block_states", blockStatesCodec, section.states)
            sectionTag.store("biomes", biomeCodec, section.biomes)

            if (blockLight != null) {
                sectionTag.putByteArray("BlockLight", blockLight.getData())
            }

            if (skyLight != null) {
                sectionTag.putByteArray("SkyLight", skyLight.getData())
            }

            if (!sectionTag.isEmpty) {
                sectionTag.putByte("Y", this.getSectionYFromSectionIndex(index).toByte())
                sectionTags.add(sectionTag)
            }
        }

        tag.put("sections", sectionTags)



        val blockEntities = ListTag()

        for (blockPos in blockEntitiesPos) {
            getBlockEntityNbtForSaving(blockPos, level.registryAccess())?.let(blockEntities::add)
        }

        tag.put("block_entities", blockEntities)

        val ticks = this.getTicksForSerialization(this.inhabitedTime)
        tag.store("block_ticks", BLOCK_TICKS_CODEC, ticks.blocks())
        tag.store("block_ticks", FLUID_TICKS_CODEC, ticks.fluids())

        tag.put("PostProcessing", ListTag())
        val heightmapsTag = CompoundTag()
        this.heightmaps.forEach { (type, data) -> heightmapsTag.put(type.serializationKey, LongArrayTag(data.rawData)) }
        tag.put("Heightmaps", heightmapsTag)
        tag.put("structures", CompoundTag())
        return tag
    }

    fun tick() {
        if (!LocationAPI.isOnSkyBlock) return
        val level = McLevel.self ?: return
        updateIslandGroup()
        val storage = storage?: return
        val chunkRadius = level.chunkSource.storage.chunkRadius

        openTasks.removeAll(Future<*>::isDone)

        for (z in (level.chunkSource.storage.viewCenterZ - chunkRadius) .. (level.chunkSource.storage.viewCenterZ + chunkRadius)) {
            for (x in (level.chunkSource.storage.viewCenterX - chunkRadius)..(level.chunkSource.storage.viewCenterX + chunkRadius)) {
                val chunk = level.chunkSource.storage.chunks.get(level.chunkSource.storage.getIndex(x, z)) ?: continue
                if (chunk.isEmpty) continue // we must skip them, hyixel sometimes doesn't include information about other islands, so end and galatea would remvoe each other
                SkyBlockWorldExporter.executorService.submit {
                    storage.write(chunk.pos, chunk.writeChunk(level.lightEngine))
                }.apply {
                    openTasks.add(this)
                }
            }
        }
    }
}
