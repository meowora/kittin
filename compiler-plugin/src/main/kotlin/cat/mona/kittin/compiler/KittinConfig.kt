package cat.mona.kittin.compiler

import cat.mona.kittin.compiler.utils.Names.unaryPlus
import org.jetbrains.kotlin.name.FqName

class KittinConfig {
    val modId: String get() = "test"
    val mixinPackage: FqName get() = +"cat.mona.test"
}