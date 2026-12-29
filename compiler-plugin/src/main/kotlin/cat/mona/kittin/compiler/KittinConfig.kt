package cat.mona.kittin.compiler

import cat.mona.kittin.compiler.utils.Names.plus
import org.jetbrains.kotlin.name.FqName
import java.nio.file.Path

class KittinConfig(
    val modId: String,
    modPackage: FqName,
    val mixinFile: Path,
    val required: Boolean,
    val minVersion: String,
    val compatibilityLevel: String,
    val mixinPlugin: String?,
    val mixinExtrasVersion: String?,
    val injectorsRequired: Int,
) {
    val projectBasePackage: FqName = modPackage
    val mixinPackage: FqName = modPackage + "kittins"
    val generatedPackage: FqName = modPackage + "kittin_generated"
}