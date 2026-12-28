package cat.mona.kittin.compiler

import cat.mona.kittin.compiler.fir.KittinFirRegistrar
import cat.mona.kittin.compiler.generation.StripJvmMetadata
import cat.mona.kittin.compiler.ir.KittinIrExtensions
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.jvm.extensions.ClassGeneratorExtension
import org.jetbrains.kotlin.cli.pipeline.PerformanceNotifications
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter

@OptIn(ExperimentalCompilerApi::class)
class KittinCompilerRegistrar : CompilerPluginRegistrar() {
    override val pluginId: String = "cat.mona.kittin"
    override val supportsK2: Boolean = true

    override fun ExtensionStorage.registerExtensions(
        configuration: CompilerConfiguration,
    ) {
        val config = KittinConfig()

        FirExtensionRegistrarAdapter.registerExtension(KittinFirRegistrar())
        IrGenerationExtension.registerExtension(KittinIrExtensions(configuration, config))
        ClassGeneratorExtension.registerExtension(StripJvmMetadata(config))
    }
}