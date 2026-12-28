package cat.mona.kittin.compiler.utils

import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin

interface StripMetadata

data object KittinMixinGenerated : IrDeclarationOrigin, StripMetadata {
    override val name: String = toString()
}
data object KittinMixinSynthetic : IrDeclarationOrigin, StripMetadata {
    override val name: String = toString()
    override val isSynthetic: Boolean = true
}