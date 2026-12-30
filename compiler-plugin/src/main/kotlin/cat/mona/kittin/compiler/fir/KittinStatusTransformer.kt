@file:Suppress("UnstableApiUsage")

package cat.mona.kittin.compiler.fir

import cat.mona.kittin.compiler.utils.FirAnnotationUtils.isAccessorOrInvoker
import cat.mona.kittin.compiler.utils.FirAnnotationUtils.isInjectedProperty
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirDeclaration
import org.jetbrains.kotlin.fir.declarations.FirDeclarationStatus
import org.jetbrains.kotlin.fir.declarations.FirProperty
import org.jetbrains.kotlin.fir.declarations.FirPropertyAccessor
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassId
import org.jetbrains.kotlin.fir.declarations.utils.hasBackingField
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirCollectionLiteral
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.expressions.FirLiteralExpression
import org.jetbrains.kotlin.fir.expressions.FirVarargArgumentsExpression
import org.jetbrains.kotlin.fir.expressions.arguments
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotation
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotationArgumentMapping
import org.jetbrains.kotlin.fir.expressions.builder.buildLiteralExpression
import org.jetbrains.kotlin.fir.expressions.builder.buildVarargArgumentsExpression
import org.jetbrains.kotlin.fir.extensions.FirStatusTransformerExtension
import org.jetbrains.kotlin.fir.extensions.transform
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.types.builder.buildResolvedTypeRef
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.types.ConstantValueKind

class KittinStatusTransformer(session: FirSession) : FirStatusTransformerExtension(session) {
    fun FirExpression.unwrapVarargValue(): List<FirExpression> {
        return when (this) {
            is FirVarargArgumentsExpression -> arguments
            is FirCollectionLiteral -> arguments
            else -> listOf()
        }
    }

    override fun needTransformStatus(declaration: FirDeclaration): Boolean = context(session) {
        declaration.isAccessorOrInvoker || declaration.isInjectedProperty
    }

    override fun transformStatus(
        status: FirDeclarationStatus,
        property: FirProperty,
        containingClass: FirClassLikeSymbol<*>?,
        isLocal: Boolean,
    ): FirDeclarationStatus {
        if (property.hasBackingField && context(session) { property.isInjectedProperty }) { // cursed code to suppress the backing field error
            property.replaceAnnotations(buildList {
                val previousSuppress = property.annotations.singleOrNull { it.toAnnotationClassId(session) == StandardClassIds.Annotations.Suppress }
                addAll(property.annotations.filterNot { it == previousSuppress })
                add(buildAnnotation {
                    this.source = source
                    this.useSiteTarget = useSiteTarget
                    annotationTypeRef = buildResolvedTypeRef { coneType = StandardClassIds.Annotations.Suppress.constructClassLikeType() }
                    argumentMapping = suppressMapping(buildSet {
                        previousSuppress?.suppressedNames()?.let(::addAll)
                        add("EXTENSION_PROPERTY_WITH_BACKING_FIELD")
                        add("INAPPLICABLE_LATEINIT_MODIFIER")
                    }, source)
                })
            })
        }

        return status.transform {
            isExternal = false
        }
    }

    override fun transformStatus(status: FirDeclarationStatus, propertyAccessor: FirPropertyAccessor, containingClass: FirClassLikeSymbol<*>?, containingProperty: FirProperty?, isLocal: Boolean): FirDeclarationStatus {
        throw RuntimeException()
        return super.transformStatus(status, propertyAccessor, containingClass, containingProperty, isLocal)
    }

    private fun FirAnnotation.suppressedNames(): List<String> =
        argumentMapping.mapping[StandardClassIds.Annotations.ParameterNames.suppressNames]?.unwrapVarargValue()?.mapNotNull {
            (it as? FirLiteralExpression)?.value as? String
        } ?: emptyList()

    private fun suppressMapping(names: Collection<String>, source: KtSourceElement?) = buildAnnotationArgumentMapping {
        mapping[StandardClassIds.Annotations.ParameterNames.suppressNames] = buildVarargArgumentsExpression {
            this.source = source
            coneElementTypeOrNull = StandardClassIds.String.constructClassLikeType()
            coneTypeOrNull = StandardClassIds.Array.constructClassLikeType(arrayOf(StandardClassIds.String.constructClassLikeType()))
            names.distinct().mapTo(arguments) { buildLiteralExpression(source, ConstantValueKind.String, it, setType = true) }
        }
    }
}