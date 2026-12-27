package cat.mona.kittin.compiler.ir.utils

import cat.mona.kittin.compiler.utils.Names
import cat.mona.kittin.compiler.utils.Names.classId
import org.jetbrains.kotlin.backend.common.extensions.DeclarationFinder
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrVarargImpl
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.constructors

object IrUtils {

    val List<IrValueParameter>.extensionReceiver get() = this.find { it.kind == IrParameterKind.ExtensionReceiver }

    fun IrExpression.wrapInVararg(pluginContext: IrPluginContext) = IrVarargImpl(
        UNDEFINED_OFFSET,
        UNDEFINED_OFFSET,
        pluginContext.irBuiltIns.arrayClass.typeWith(listOf(this.type)),
        this.type,
        listOf(this)
    )

    fun IrClass.markPendingKotlinMetadataRemoval(declarationFinder: DeclarationFinder) {
        val symbol = declarationFinder.findClass(Names.KittinGenerated.classId)!!.constructors.single()
        this.annotations += IrAnnotationImpl(
            UNDEFINED_OFFSET,
            UNDEFINED_OFFSET,
            symbol.owner.returnType,
            symbol,
            0, 0
        )
    }
}