package cat.mona.kittin.compiler.utils

import org.jetbrains.kotlin.analysis.utils.relfection.renderAsDataClassToString
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSymbolOwner
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.symbols.IrBindableSymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.util.IdSignature
import org.jetbrains.kotlin.ir.util.dump
import org.jetbrains.kotlin.ir.util.getOwnerIfBound
import org.jetbrains.kotlin.ir.util.render
import org.jetbrains.kotlin.name.FqName

fun Iterable<IrValueParameter>.without(vararg type: IrParameterKind) = this.filterNot { it.kind in type }
fun Iterable<IrValueParameter>.withoutDispatch() = this.without(IrParameterKind.DispatchReceiver)
fun Iterable<IrValueParameter>.withoutExtension() = this.without(IrParameterKind.ExtensionReceiver)

private fun Any?.asString(): String = when (this) {
    null -> "null"
    is String -> this
    is Number, is Boolean, is Char -> this.toString()
    is IrElement -> this.dump()
    is Iterable<*> -> this.toList().let {
        "(${it.size}) " + it.joinToString(prefix = "[", postfix = "]") { it.asString() }
    }
    is Pair<*, *> -> this.first.asString() + " -> " + this.second.asString()
    is Map<*, *> -> this.toList().asString()
    is IrType -> this.classFqName?.asString() ?: this.render()
    is FqName -> this.toString()
    is IrBindableSymbol<*, *> -> this.getOwnerIfBound().asString()
    else -> this.renderAsDataClassToString()
}

fun IrPluginContext.report(severity: CompilerMessageSeverity, message: Any) = this.messageCollector.report(severity, message.asString())
