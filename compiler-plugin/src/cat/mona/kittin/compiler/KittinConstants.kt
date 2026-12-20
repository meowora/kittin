package cat.mona.kittin.compiler

import cat.mona.kittin.compiler.ir.AccessorType
import cat.mona.kittin.compiler.ir.MixinFieldMetadata
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.ir.IrAttribute
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.irFlag
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

object KittinConstants {

    operator fun ClassId.not() = this.asSingleFqName()
    operator fun String.unaryPlus() = FqName.fromSegments(this.split("."))
    operator fun String.not() = Name.identifier(this)
    operator fun FqName.plus(name: String) = this.child(!name)
    operator fun FqName.minus(name: String) = ClassId(this, !name)

    val kittinPackage = +"cat.mona.kittin"

    val kittinAccessor =  kittinPackage - "Accessor"

    val kittinAnnotation = kittinPackage - "Kittin"
    val kittinShadow = kittinPackage - "Shadow"

    val kittinDump = kittinPackage - "Dump"

    val mixinPackage = +"org.spongepowered.asm.mixin"

    val mixinGenPackage = mixinPackage + "gen"

    val mixinAnnotation = mixinPackage - "Mixin"
    val accessorAnnotation = mixinGenPackage - "Accessor"
    val invokerAnnotation = mixinGenPackage - "Invoker"

    var IrFunction.accessorType: AccessorType? by irAttribute(true)
    var IrFunction.accessorRemapped: Boolean? by irAttribute(true)
    var IrFunction.accessorFieldName: String? by irAttribute(true)

    var IrFunction.mixinFieldAccessor: IrProperty? by irAttribute(true)
    var IrFunction.mixinFieldFunction: Boolean? by irAttribute(true)

    var IrValueParameter.isOriginalDispatchParameter: Boolean by irFlag(true)
}

val KittinFirGenerated = FirDeclarationOrigin.Plugin(KittinGenerated)

data object KittinGenerated : GeneratedDeclarationKey(), IrDeclarationOrigin {
    override val name: String = "cat.mona.kittin.generated"
    override val isSynthetic: Boolean = false

    override fun toString(): String = "KITTIN_GENERATED"
}

data object KittinMixinGenerated : IrDeclarationOrigin {
    override val name: String = "cat.mona.kittin.mixin_generated"
    override val isSynthetic: Boolean = true

    override fun toString(): String = "KITTIN_MIXIN"
}
