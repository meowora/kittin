package cat.mona.kittin.compiler.fir

import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar

class KittinFirRegistrar : FirExtensionRegistrar() {
    override fun ExtensionRegistrarContext.configurePlugin() {
        +::TestGenerator
        +::KittinStatusTransformer
    }
}