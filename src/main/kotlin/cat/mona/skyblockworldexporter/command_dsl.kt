package cat.mona.skyblockworldexporter

import com.mojang.brigadier.Command
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.tree.CommandNode
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource

@DslMarker
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.ANNOTATION_CLASS,
    AnnotationTarget.TYPE_PARAMETER,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.FIELD,
    AnnotationTarget.LOCAL_VARIABLE,
    AnnotationTarget.VALUE_PARAMETER,
    AnnotationTarget.CONSTRUCTOR,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.PROPERTY_SETTER,
    AnnotationTarget.TYPE,
    AnnotationTarget.FILE,
    AnnotationTarget.TYPEALIAS,
)
annotation class CommandDsl


@CommandDsl
interface CommandBuilder {
    fun then(builder: CommandBuilder)

    operator fun String.invoke(literalCommandBuilder: LiteralCommandBuilder.() -> Unit) = then(LiteralCommandBuilder(this).apply(literalCommandBuilder))


    fun build(): CommandNode<FabricClientCommandSource>
}

context(dispatcher: CommandDispatcher<FabricClientCommandSource>)
operator fun String.invoke(literalCommandBuilder: LiteralCommandBuilder.() -> Unit) = dispatcher.root.addChild(LiteralCommandBuilder(this).apply(literalCommandBuilder).build())

context(dispatcher: CommandDispatcher<FabricClientCommandSource>)
inline operator fun <reified Type> String.invoke(
    type: ArgumentType<Type>, literalCommandBuilder:
    RequiredArgumentCommandBuilder<Type>.() -> Unit
) = dispatcher.root.addChild(RequiredArgumentCommandBuilder(this, type, Type::class.java).apply(literalCommandBuilder).build())

@CommandDsl
class LiteralCommandBuilder(val name: String) : CommandBuilder {
    private val children = mutableListOf<CommandBuilder>()
    private var runs: Command<FabricClientCommandSource>? = null

    fun executes(executor: CommandContext<FabricClientCommandSource>.() -> Unit) {
        this.runs = { it.executor(); 1 }
    }

    override fun then(builder: CommandBuilder) {
        children.add(builder)
    }

    override fun build(): CommandNode<FabricClientCommandSource> = LiteralArgumentBuilder.literal<FabricClientCommandSource>(name).apply {
        if (runs != null) this.executes(runs)
        children.forEach { then(it.build()) }
    }.build()

    inline operator fun <reified Type> String.invoke(
        type: ArgumentType<Type>, literalCommandBuilder:
        RequiredArgumentCommandBuilder<Type>.() -> Unit
    ) = then(RequiredArgumentCommandBuilder(this, type, Type::class.java).apply(literalCommandBuilder))
}

@CommandDsl
class RequiredArgumentCommandBuilder<Type>(val name: String, val type: ArgumentType<Type>, val java: Class<Type>) : CommandBuilder {
    private val children = mutableListOf<CommandBuilder>()
    private var runs: Command<FabricClientCommandSource>? = null

    fun executes(executor: CommandContext<FabricClientCommandSource>.(Type) -> Unit) {
        this.runs = { it.executor(it.getArgument(name, java)); 1 }
    }

    override fun then(builder: CommandBuilder) {
        children.add(builder)
    }

    override fun build(): CommandNode<FabricClientCommandSource> = RequiredArgumentBuilder.argument<FabricClientCommandSource, Type>(name, type).apply {
        if (runs != null) this.executes(runs)
        children.forEach { then(it.build()) }
    }.build()


    inline operator fun <reified Type> String.invoke(
        type: ArgumentType<Type>, literalCommandBuilder:
        RequiredArgumentCommandBuilder<Type>.() -> Unit
    ) = then(RequiredArgumentCommandBuilder(this, type, Type::class.java).apply(literalCommandBuilder))
}
