package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.KittinConfig
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.name.FqName

fun interface KittinModuleProcessor {
    context(configuration: CompilerConfiguration)
    operator fun invoke(
        moduleFragment: IrModuleFragment,
        pluginContext: IrPluginContext,
        config: KittinConfig,
        collector: KittinCollector
    )
}

fun interface KittinCollector : (FqName) -> Unit {
    override operator fun invoke(kittinFile: FqName)
}