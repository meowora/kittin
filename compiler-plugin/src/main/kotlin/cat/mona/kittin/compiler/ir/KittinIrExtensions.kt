package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.KittinConfig
import cat.mona.kittin.compiler.utils.JsonArray
import cat.mona.kittin.compiler.utils.JsonObject
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.name.FqName
import java.nio.file.StandardOpenOption
import kotlin.io.path.createParentDirectories
import kotlin.io.path.writeText

class KittinIrExtensions(val configuration: CompilerConfiguration, val config: KittinConfig) : IrGenerationExtension {
    override fun generate(
        moduleFragment: IrModuleFragment,
        pluginContext: IrPluginContext,
    ): Unit = context(configuration) {

        val processors = listOf(
            registerAccessorExtensions,
            registerInvokerExtensions,
            registerInjectedPropertiesExtensions,
        )
        val mixins: MutableSet<FqName> = mutableSetOf()

        processors.forEach {
            it(moduleFragment, pluginContext, config) { name ->
                mixins.add(name)
            }
        }

        config.mixinFile.createParentDirectories()
        config.mixinFile.writeText(JsonObject {
            "required"(config.required)
            "minVersion"(config.minVersion)
            "package"(config.mixinPackage.toString())
            "compatibilityLevel"(config.compatibilityLevel)
            config.mixinExtrasVersion?.let {
                "mixinextras" {
                    "minVersion"(it)
                }
            }
            config.mixinPlugin?.let {
                "plugin"(it)
            }
            "injectors" {
                "defaultRequire"(config.injectorsRequired)
            }
            "overwrites" {
                "requireAnnotations"(true)
            }
            "mixins"(JsonArray(mixins.map {
                it.toString().removePrefix(config.mixinPackage.toString() + ".")
            }))
        }.print(), Charsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)

    }
}