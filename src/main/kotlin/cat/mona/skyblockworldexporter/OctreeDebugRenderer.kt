package cat.mona.skyblockworldexporter

import net.minecraft.core.BlockPos
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.util.ARGB
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import org.apache.commons.lang3.mutable.MutableInt
import tech.thatgravyboat.skyblockapi.api.events.render.RenderWorldEvent
import tech.thatgravyboat.skyblockapi.helpers.McPlayer
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

object OctreeDebugRenderer {

    fun render(octree: Octree) {
        octree.boxes.forEach {
            Gizmos.cuboid(it.toMinecraftAABB(), GizmoStyle.fill(0x22aabbff))
        }

        val nodesRendered = MutableInt()
        val playerPosition: BlockPos = McPlayer.self?.blockPosition() ?: BlockPos.ZERO
        val playerNode = octree.findLeaf(playerPosition)
        octree.visitNode { node, depth ->
            visit(node, nodesRendered, depth, playerNode, playerPosition)
        }
    }

    fun visit(node: Node, nodesRendered: MutableInt, depth: Int, playerNode: Leaf?, playerPosition: BlockPos, renderDistance: Int = 25) {
        val aabb: AABB = node.getBox().toMinecraftAABB()
        if (
            (min(
                abs(aabb.maxX - playerPosition.x),
                abs(aabb.minX - playerPosition.x),
            ) > renderDistance || min(
                abs(aabb.maxY - playerPosition.y),
                abs(aabb.minY - playerPosition.y),
            ) > renderDistance || min(
                abs(aabb.maxZ - playerPosition.z),
                abs(aabb.minZ - playerPosition.z),
            ) > renderDistance) && !aabb.contains(McPlayer.position!!)
        ) return
        val color = (aabb.xsize / 16.0).roundToInt()
        val colorValue = color + 5L
        Gizmos.cuboid(
            aabb,
            GizmoStyle.fill(
                ARGB.colorFromFloat(
                    if (node != playerNode) 0.4f else 1.0f,
                    getColorComponent(colorValue, 0.3f),
                    getColorComponent(colorValue, 0.8f),
                    getColorComponent(colorValue, 0.5f),
                )
            )
        )
    }

    private fun getColorComponent(value: Long, multiplier: Float): Float {
        return Mth.frac((multiplier * value.toFloat())) * 0.9f + 0.1f
    }

}