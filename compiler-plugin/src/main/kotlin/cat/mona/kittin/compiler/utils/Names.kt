package cat.mona.kittin.compiler.utils

import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

object Names {

    operator fun FqName.plus(other: String) = this.child(Name.identifier(other))
    operator fun String.unaryPlus() = FqName.fromSegments(this.split("."))
    val FqName.classId get() = ClassId(this.parent(), this.shortName())

    val kittin = +"cat.mona.kittin"

    val Test = kittin + "Test"
    val Accessor = kittin + "Accessor"
    val Invoker = kittin + "Invoker"
    val InjectedProperty = kittin + "InjectedProperty"
    val KittinGenerated = kittin + "KittinGenerated"

    val mixins = +"org.spongepowered.asm.mixin"
    val mixinGen = mixins + "gen"

    val mixinAccessor = mixinGen + "Accessor"
    val mixinInvoker = mixinGen + "Invoker"
    val mixinAnnotation = mixins + "Mixin"
    val mixinFinal = mixins + "Final"

    val AssertionError = +"java.lang.AssertionError"

    val Suppress = +"kotlin.Suppress"
}