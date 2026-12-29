package cat.mona.kittin.compiler.ir

import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol

//? if < 2.5.0
//val IrSimpleFunction.companionExtensionClass: IrClassSymbol? get() = null