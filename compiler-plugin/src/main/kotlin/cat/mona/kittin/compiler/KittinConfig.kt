package cat.mona.kittin.compiler

import cat.mona.kittin.compiler.utils.Names.plus
import cat.mona.kittin.compiler.utils.Names.unaryPlus
import org.jetbrains.kotlin.name.FqName

class KittinConfig {
    val modId: String get() = "test"
    val projectBasePackage: FqName get() = +"cat.mona.test"
    val mixinPackage: FqName get() = projectBasePackage + "kittins"
    val generatedPackage: FqName get() = projectBasePackage + "kittin_generated"
}