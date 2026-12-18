package cat.mona.skyblockworldexporter

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents
import net.fabricmc.fabric.api.event.player.AttackBlockCallback
import net.fabricmc.fabric.api.event.player.BlockEvents
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.util.ARGB
import net.minecraft.world.InteractionResult
import org.joml.Vector3i
import tech.thatgravyboat.skyblockapi.helpers.McPlayer

object BoundingBoxEditor {
    var isEnabled = false
    var boxes: MutableList<BoundingBox> = mutableListOf()

    init {
        BlockEvents.USE_ITEM_ON.register { _, _, _, pos, _, _, _ ->
            if (boxes.isEmpty()) return@register InteractionResult.PASS
            val box = boxes.last()
            box.min.min(Vector3i(pos.x, 0, pos.z))
            box.max.max(Vector3i(pos.x, 255, pos.z))

            InteractionResult.PASS
        }
        ClientTickEvents.START_CLIENT_TICK.register {
            tick()
        }
    }

    fun tick() {
        boxes.forEach {
            val isLast = boxes.last() == it
            Gizmos.cuboid(it.toMinecraftAABB(), GizmoStyle.fill(if (isLast) ARGB.opaque(0xffaaff) else ARGB.color(100, 0xffaaff))).persistForMillis(50)
        }
    }

    fun toggle() {
        if (isEnabled) {
            println(buildString {
                boxes.forEach {
                    append("BoundingBox(Vector3i(")
                    append(it.min.x).append(", ")
                    append(it.min.y).append(", ")
                    append(it.min.z).append("), Vector3i(")
                    append(it.max.x).append(", ")
                    append(it.max.y).append(", ")
                    append(it.max.z).appendLine(")),")
                }
            })
            boxes.clear()
            this.isEnabled = false
            return
        }

        next()
        this.isEnabled = true
    }

    fun next() {
        val player = McPlayer.position!!
        boxes.add(BoundingBox(Vector3i(player.x.toInt(), 0, player.z.toInt())))
    }


}