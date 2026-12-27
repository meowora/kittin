@file:Suppress("UnstableApiUsage")

package cat.mona.kittin.compiler.fir

import cat.mona.kittin.compiler.utils.FirAnnotationUtils.isAccessor
import cat.mona.kittin.compiler.utils.Names
import cat.mona.kittin.compiler.utils.Names.classId
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.config.FirSuppressedDiagnosticsCheckers
import org.jetbrains.kotlin.fir.copy
import org.jetbrains.kotlin.fir.copyWithNewDefaults
import org.jetbrains.kotlin.fir.declarations.FirDeclaration
import org.jetbrains.kotlin.fir.declarations.FirDeclarationStatus
import org.jetbrains.kotlin.fir.declarations.FirProperty
import org.jetbrains.kotlin.fir.declarations.hasAnnotation
import org.jetbrains.kotlin.fir.extensions.FirStatusTransformerExtension
import org.jetbrains.kotlin.fir.extensions.transform
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol

class TestTransformer(session: FirSession) : FirStatusTransformerExtension(session) {
    override fun needTransformStatus(declaration: FirDeclaration): Boolean = context(session) { declaration.isAccessor }

    override fun transformStatus(
        status: FirDeclarationStatus,
        property: FirProperty,
        containingClass: FirClassLikeSymbol<*>?,
        isLocal: Boolean
    ): FirDeclarationStatus {
        return status.transform {
            isExternal = false
        }
    }
}