package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.KittinConfig
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment

fun interface KittinModuleProcessor {
    context(configuration: CompilerConfiguration)
    operator fun invoke(
        moduleFragment: IrModuleFragment,
        pluginContext: IrPluginContext,
        config: KittinConfig,
    )
}