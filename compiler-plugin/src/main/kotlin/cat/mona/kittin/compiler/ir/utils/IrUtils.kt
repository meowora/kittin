package cat.mona.kittin.compiler.ir.utils

import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrValueParameter

object IrUtils {

    val List<IrValueParameter>.extensionReceiver get() = this.find { it.kind == IrParameterKind.ExtensionReceiver }

}