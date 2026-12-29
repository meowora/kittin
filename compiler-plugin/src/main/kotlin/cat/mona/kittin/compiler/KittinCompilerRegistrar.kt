package cat.mona.kittin.compiler

import cat.mona.kittin.compiler.fir.KittinFirRegistrar
import cat.mona.kittin.compiler.generation.StripJvmMetadata
import cat.mona.kittin.compiler.ir.KittinIrExtensions
import cat.mona.kittin.compiler.utils.Names.unaryPlus
import cat.mona.kittin.shared.SharedBuildConfig
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.jvm.extensions.ClassGeneratorExtension
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter

@OptIn(ExperimentalCompilerApi::class)
class KittinCompilerRegistrar : CompilerPluginRegistrar() {
    override val pluginId: String = SharedBuildConfig.KOTLIN_PLUGIN_ID
    override val supportsK2: Boolean = true

    override fun ExtensionStorage.registerExtensions(
        configuration: CompilerConfiguration,
    ) {

        FirExtensionRegistrarAdapter.registerExtension(KittinFirRegistrar())

        //in case no settings are provided we only run the fir part of the plugin, this is mainly for the intellij plugin
        //? if !intellij {
        val modId = configuration[KittinCommandLineProcessor.modId] ?: return
        val modPackage = configuration[KittinCommandLineProcessor.modPackage] ?: return
        val mixinJson = configuration[KittinCommandLineProcessor.mixinFile] ?: return

        val config = KittinConfig(
            modId,
            +modPackage,
            mixinJson,
            configuration[KittinCommandLineProcessor.required] ?: false,
            configuration[KittinCommandLineProcessor.minVersion] ?: MIN_MIXIN_VERSION,
            configuration[KittinCommandLineProcessor.compatibilityLevel] ?: COMPATIBILITY_VERSION,
            configuration[KittinCommandLineProcessor.mixinPlugin],
            configuration[KittinCommandLineProcessor.mixinExtrasVersion],
            configuration[KittinCommandLineProcessor.injectorsRequired] ?: DEFAULT_INJECTORS,
        )
        IrGenerationExtension.registerExtension(KittinIrExtensions(configuration, config))
        ClassGeneratorExtension.registerExtension(StripJvmMetadata(config))
        //? }
    }
}