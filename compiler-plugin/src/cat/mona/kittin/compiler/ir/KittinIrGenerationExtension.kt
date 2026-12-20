package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.CompilerConfig
import cat.mona.kittin.compiler.KittinConstants
import cat.mona.kittin.compiler.KittinConstants.plus
import cat.mona.kittin.compiler.utils.JsonArray
import cat.mona.kittin.compiler.utils.json
import cat.mona.kittin.compiler.utils.report
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationBase
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.FqName
import kotlin.io.path.createParentDirectories
import kotlin.io.path.writeText

fun <T> MutableMap<IrType?, MutableSet<T>>.register(id: IrType?, meta: T) {
    this.getOrPut(id) { mutableSetOf() }.add(meta)
}

data class KittinGenerationContext(
    val accessors: AccessorCollector = mutableMapOf(),
    val mixins: MixinCollector = mutableMapOf(),
    val fields: MixinFields = mutableMapOf(),
    val mixinFieldAccessorMap: MutableMap<IrType, IrType> = mutableMapOf(),
    val mixinFileMappings: MutableMap<IrType, IrClass> = mutableMapOf(),
)

@Suppress("JavaDefaultMethodsNotOverriddenByDelegation")
data class KittinResult(
    override val mixins: MutableSet<String> = mutableSetOf(),
) : MixinProvider, MutableSet<String> by mixins

interface MixinProvider {
    val mixins: MutableSet<String>
}

class SimpleIrGenerationExtension(val modId: String, val rawModPackage: String, val compilerConfig: CompilerConfig) : IrGenerationExtension {
    val modPackage = FqName.fromSegments(rawModPackage.split("."))

    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        val generationCollector = KittinGenerationContext()

        AccessorGenerator.collect(generationCollector, moduleFragment, pluginContext)
        MixinGenerator.collect(generationCollector, moduleFragment, pluginContext)

        val irLookup = mutableMapOf<IrType, IrType>()

        MixinGenerator.createAccessorFiles(pluginContext, generationCollector, (modPackage + "kittin") + "accessors", moduleFragment, modId)
        MixinGenerator.createMixinFiles(pluginContext, generationCollector, (modPackage + "mixins"), moduleFragment, modId)
        val mixins = setOf(
            AccessorGenerator.createAccessorFiles(pluginContext, generationCollector, modPackage + "mixins", moduleFragment, irLookup, modId),
        ).flatMap {
            it.mixins
        }

        AccessorGenerator.transform(moduleFragment, pluginContext, irLookup)
        MixinGenerator.transform(moduleFragment, pluginContext, generationCollector.mixinFieldAccessorMap)

        val path = compilerConfig.path
        path.createParentDirectories()
        path.writeText(
            json {
                "required"(compilerConfig.required)
                "minVersion"(compilerConfig.minVersion)
                "package"("$rawModPackage.mixins")
                "compatibilityLevel"(compilerConfig.compatibilityLevel)
                compilerConfig.mixinExtrasVersion?.let {
                    "mixinextras" {
                        "minVersion"(it)
                    }
                }
                compilerConfig.mixinPlugin?.let {
                    "plugin"(it)
                }
                "injectors" {
                    "defaultRequire"(compilerConfig.injectorsRequired)
                }
                "overwrites" {
                    "requireAnnotations"(true)
                }
                "mixins"(JsonArray(mixins))
            }.dump(),
        )
    }
}
