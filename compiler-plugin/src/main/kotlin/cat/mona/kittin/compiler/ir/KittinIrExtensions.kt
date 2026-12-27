package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.KittinConfig
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment

class KittinIrExtensions(val configuration: CompilerConfiguration) : IrGenerationExtension {
    override fun generate(
        moduleFragment: IrModuleFragment,
        pluginContext: IrPluginContext,
    ) = context(configuration) {
        val config = KittinConfig()

        val processors = listOf(
            registerAccessorExtensions,
            registerInvokerExtensions,
            registerInjectedPropertiesExtensions,
        )
        processors.forEach {
            it(moduleFragment, pluginContext, config)
        }
    }
}