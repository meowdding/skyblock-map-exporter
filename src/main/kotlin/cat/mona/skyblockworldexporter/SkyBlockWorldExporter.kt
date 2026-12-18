package cat.mona.skyblockworldexporter

import com.mojang.brigadier.CommandDispatcher
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.loader.api.FabricLoader
import net.hypixel.data.type.GameType
import net.minecraft.commands.CommandBuildContext
import net.minecraft.network.chat.MutableComponent
import tech.thatgravyboat.skyblockapi.api.SkyBlockAPI
import tech.thatgravyboat.skyblockapi.api.events.base.Subscription
import tech.thatgravyboat.skyblockapi.api.events.base.predicates.TimePassed
import tech.thatgravyboat.skyblockapi.api.events.hypixel.ServerChangeEvent
import tech.thatgravyboat.skyblockapi.api.events.time.TickEvent
import tech.thatgravyboat.skyblockapi.utils.text.Text
import tech.thatgravyboat.skyblockapi.utils.text.Text.send
import java.util.concurrent.Executors
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

object SkyBlockWorldExporter {
    val PREFIX = Text.of("SkyCat → ", 0xa6da95)
    val path = FabricLoader.getInstance().gameDir.resolve("skycat")

    var instance: DataSaveInstance? = null
    val executorService = Executors.newSingleThreadExecutor()

    fun init() {
        ClientCommandRegistrationCallback.EVENT.register(::register)
        SkyBlockAPI.eventBus.register(this)
    }

    @Subscription
    @TimePassed("1s")
    context(_: TickEvent)
    fun tick() {
        instance?.tick()
    }

    var rawIsland: String? = null

    @Subscription
    fun onServerChange(event: ServerChangeEvent) {
        if (event.type == GameType.SKYBLOCK) {
            this.rawIsland = event.mode
            return
        }
        this.rawIsland = null
    }

    @OptIn(ExperimentalUuidApi::class)
    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>, commandContext: CommandBuildContext) = with(dispatcher) {

        "skycat" {
            "start" {
                executes {
                    instance = DataSaveInstance(Uuid.generateV4())
                    !"Started save instance!"
                }
            }
            "stop" {
                executes {
                    instance = null
                    !"Stopped save instance!"
                }
            }
            "editor" {
                executes {
                    BoundingBoxEditor.toggle()
                    !"meow"
                }
                "next" {
                    executes {
                        BoundingBoxEditor.next()
                        !"Next thingy :3"
                    }
                }
            }
        }

    }

    operator fun String.not() = this.sendWithPrefix()
    fun String.send(color: Int = -1, init: MutableComponent.() -> Unit = {}) = Text.of(this, color).apply(init).send()
    fun String.sendWithPrefix(color: Int = -1, init: MutableComponent.() -> Unit = {}) = Text.join(PREFIX, Text.of(this, color)).apply(init).send()
    operator fun MutableComponent.invoke(init: MutableComponent.() -> Unit = {}) = this.apply(init)
}