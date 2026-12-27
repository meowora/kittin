package cat.mona.kittin.compiler.utils

import org.jetbrains.kotlin.backend.jvm.ir.fileParent
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.lookupTracker
import org.jetbrains.kotlin.incremental.components.Position
import org.jetbrains.kotlin.incremental.components.ScopeKind
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.path

context(configuration: CompilerConfiguration)
fun IrFile.recordLookupUsage(referencedDeclaration: IrDeclarationWithName) {
    val lookupTracker = configuration.lookupTracker ?: return

    lookupTracker.record(
        filePath = path,
        position = Position.NO_POSITION,
        scopeFqName = referencedDeclaration.fileParent.packageFqName.asString(),
        scopeKind = ScopeKind.CLASSIFIER,
        name = referencedDeclaration.name.asString()
    )
}