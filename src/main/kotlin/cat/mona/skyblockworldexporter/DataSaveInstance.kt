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
import org.joml.Vector3i
import tech.thatgravyboat.skyblockapi.api.location.LocationAPI
import tech.thatgravyboat.skyblockapi.api.location.SkyBlockIsland
import tech.thatgravyboat.skyblockapi.helpers.McClient
import tech.thatgravyboat.skyblockapi.helpers.McLevel
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Future
import kotlin.uuid.Uuid


class DataSaveInstance(val uuid: Uuid) {

    private val openTasks = mutableListOf<Future<*>>()
    private var closing: Boolean = false

    private val BLOCK_TICKS_CODEC: Codec<List<SavedTick<Block>>> = SavedTick.codec(BuiltInRegistries.BLOCK.byNameCodec()).listOf();
    private val FLUID_TICKS_CODEC: Codec<List<SavedTick<Fluid>>> = SavedTick.codec(BuiltInRegistries.FLUID.byNameCodec()).listOf();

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
        MAIN("hub", "farming_1", "foraging_1", "mining_1", "mining_2", "combat_1", "combat_3", "crimson_isle", "foraging_2", "foraging_3"),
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

    enum class SkyblockIslandBounds(val island: SkyBlockIsland, vararg val boxes: BoundingBox) {
        MAIN(
            SkyBlockIsland.HUB,
            BoundingBox(Vector3i(-236, 0, -143), Vector3i(144, 255, 5)),
            BoundingBox(Vector3i(-253, 0, 1), Vector3i(209, 255, 204)),
            BoundingBox(Vector3i(-290, 0, 15), Vector3i(-253, 255, 146)),
            BoundingBox(Vector3i(-182, 0, -207), Vector3i(105, 255, -143))
        ),
        GOLD_MINES(
            SkyBlockIsland.GOLD_MINES,
            BoundingBox(Vector3i(-36, 0, -321), Vector3i(31, 255, -233)),
            BoundingBox(Vector3i(-99, 0, -291), Vector3i(-43, 255, -245)),
            BoundingBox(Vector3i(-94, 0, -364), Vector3i(-41, 255, -303)),
            BoundingBox(Vector3i(27, 0, -348), Vector3i(77, 255, -289)),
        ),
        DEEP_CAVERNS(
            SkyBlockIsland.DEEP_CAVERNS,
            BoundingBox(Vector3i(-112, 0, -552), Vector3i(50, 255, -378)),
        ),
        FARMING_ISLANDS(
            SkyBlockIsland.THE_BARN,
            BoundingBox(Vector3i(83, 0, -323), Vector3i(215, 255, -196)),
            BoundingBox(Vector3i(84, 0, -616), Vector3i(399, 255, -303)),
        ),
        THE_PARK(
            SkyBlockIsland.THE_PARK,
            BoundingBox(Vector3i(-334, 0, -84), Vector3i(-259, 255, 17)),
            BoundingBox(Vector3i(-382, 0, -22), Vector3i(-321, 255, 87)),
            BoundingBox(Vector3i(-466, 0, -23), Vector3i(-393, 255, 92)),
            BoundingBox(Vector3i(-414, 0, -112), Vector3i(-338, 255, -27)),
            BoundingBox(Vector3i(-498, 0, -127), Vector3i(-408, 255, -22)),
        ),
        GALATEA(
            SkyBlockIsland.GALATEA,
            BoundingBox(Vector3i(-775, 0, -98), Vector3i(-528, 255, 110)),
        ),
        TORRHUS(
            SkyBlockIsland.TORRHUS_CANYON,
            BoundingBox(Vector3i(-771, 0, 127), Vector3i(-499, 255, 310)),
        ),
        SPIDER(
            SkyBlockIsland.SPIDERS_DEN,
            BoundingBox(Vector3i(-423, 0, -369), Vector3i(-187, 255, -134)),
            BoundingBox(Vector3i(-187, 0, -369), Vector3i(-131, 255, -233)),
        ),
        END(
            SkyBlockIsland.THE_END,
            BoundingBox(Vector3i(-786, 0, -412), Vector3i(-451, 255, -132)),
        ),
        ISLES(
            SkyBlockIsland.CRIMSON_ISLE,
            BoundingBox(Vector3i(-693, 0, -687), Vector3i(-104, 255, -409)),
            BoundingBox(Vector3i(-753, 0, -1089), Vector3i(36, 255, -689)),
        )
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
                while (!it.isDone) {
                } // awaits termination of all ongoing writes :3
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
        val blockStatesCodec: Codec<PalettedContainer<BlockState>> = paletteFactory.blockStatesContainerCodec()
        val biomeCodec: Codec<PalettedContainerRO<Holder<Biome>>> = paletteFactory.biomeContainerCodec()

        for ((index, section) in this.sections.withIndex()) {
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
        val storage = storage ?: return
        val chunkRadius = level.chunkSource.storage.chunkRadius

        openTasks.removeAll(Future<*>::isDone)

        for (z in (level.chunkSource.storage.viewCenterZ - chunkRadius)..(level.chunkSource.storage.viewCenterZ + chunkRadius)) {
            for (x in (level.chunkSource.storage.viewCenterX - chunkRadius)..(level.chunkSource.storage.viewCenterX + chunkRadius)) {
                val chunk = level.chunkSource.storage.chunks.get(level.chunkSource.storage.getIndex(x, z)) ?: continue
                if (chunk.isEmpty) continue // we must skip them, hypixel sometimes doesn't include information about other islands, so end and galatea would remvoe each other
                if (SkyblockIslandBounds.entries.find { it.island == LocationAPI.island }?.boxes?.any { box ->
                    listOf(0 to 0, 0 to 15, 15 to 15, 15 to 0).any {
                        box.contains(chunk.pos.getBlockAt(it.first, 100, it.second))
                    }
                } == false) continue // The chunk doesn't belong to the island
                SkyBlockWorldExporter.executorService.submit {
                    storage.write(chunk.pos, chunk.writeChunk(level.lightEngine))
                }.apply {
                    openTasks.add(this)
                }
            }
        }
    }
}
