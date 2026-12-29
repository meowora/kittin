package cat.mona.kittin.compiler

import cat.mona.kittin.shared.CompilerOptionNames
import cat.mona.kittin.shared.SharedBuildConfig
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import java.nio.file.Path
import kotlin.io.path.Path

const val MIN_MIXIN_VERSION = "0.8"
const val COMPATIBILITY_VERSION = "JAVA_21"
const val DEFAULT_INJECTORS = 1

@OptIn(ExperimentalCompilerApi::class)
class KittinCommandLineProcessor : CommandLineProcessor {

    private val modId = CliOption(
        CompilerOptionNames.MOD_ID,
        "The id of the mod",
        "The id used for prefixes in accessors.",
    )

    private val modPackage = CliOption(
        CompilerOptionNames.MOD_PACKAGE,
        "The root mod package",
        "The package that all generated classes will originate in.",
    )

    private val mixinFile = CliOption(
        CompilerOptionNames.MIXIN_FILE,
        "The absolute path",
        "The absolute path for the mixin.json file.",
    )


    private val required = CliOption(
        CompilerOptionNames.REQUIRED,
        "true/false (default is true)",
        "Whether the generated mixin config is required",
        false,
    )

    private val minVersion = CliOption(
        CompilerOptionNames.MIN_VERSION,
        "Minimum mixin version",
        "The minimum mixin version (defaults to $MIN_MIXIN_VERSION)",
        false,
    )

    private val compatibilityLevel = CliOption(
        CompilerOptionNames.COMPATIBILITY_LEVEL,
        "Compatibility level",
        "The compatibility version of the mixin system (defaults to $COMPATIBILITY_VERSION)",
        false,
    )

    private val mixinPlugin = CliOption(
        CompilerOptionNames.MIXIN_PLUGIN,
        "Mixin plugin fqName",
        "The mixin plugin to use for the config.",
        false,
    )

    private val mixinExtrasVersion = CliOption(
        CompilerOptionNames.MIXIN_EXTRAS_VERSION,
        "Minimum mixin extras version",
        "The minimum mixin extras version to use.",
        false,
    )

    private val injectorsRequired = CliOption(
        CompilerOptionNames.REQUIRED_INJECTORS,
        "Int",
        "The amount of required injectors (defaults to $DEFAULT_INJECTORS)",
        false,
    )

    override val pluginId: String get() = SharedBuildConfig.KOTLIN_PLUGIN_ID
    override val pluginOptions: Collection<CliOption> = listOf(modId, modPackage, mixinFile, required, minVersion, compatibilityLevel, mixinPlugin, mixinExtrasVersion, injectorsRequired,)

    companion object {
        val modId = CompilerConfigurationKey<String>("modId")
        val modPackage = CompilerConfigurationKey<String>("modPackage")
        val mixinFile = CompilerConfigurationKey<Path>("mixinFile")

        val required = CompilerConfigurationKey<Boolean>("required")
        val minVersion = CompilerConfigurationKey<String>("minVersion")
        val compatibilityLevel = CompilerConfigurationKey<String>("compatibilityLevel")
        val mixinPlugin = CompilerConfigurationKey<String>("mixinPlugin")
        val mixinExtrasVersion = CompilerConfigurationKey<String>("mixinExtrasVersion")
        val injectorsRequired = CompilerConfigurationKey<Int>("injectorsRequired")
    }

    override fun processOption(option: AbstractCliOption, value: String, configuration: CompilerConfiguration) {
        when (option) {
            modId -> configuration.put(KittinCommandLineProcessor.modId, value)
            modPackage -> configuration.put(KittinCommandLineProcessor.modPackage, value)
            mixinFile -> configuration.put(KittinCommandLineProcessor.mixinFile, Path(value))

            required -> configuration.put(KittinCommandLineProcessor.required, "true".equals(value, true))
            minVersion -> configuration.put(KittinCommandLineProcessor.minVersion, value)
            compatibilityLevel -> configuration.put(KittinCommandLineProcessor.compatibilityLevel, value)
            mixinPlugin -> configuration.put(KittinCommandLineProcessor.mixinPlugin, value)
            mixinExtrasVersion -> configuration.put(KittinCommandLineProcessor.mixinExtrasVersion, value)
            injectorsRequired -> configuration.put(KittinCommandLineProcessor.injectorsRequired, value.toInt())
        }
    }
}