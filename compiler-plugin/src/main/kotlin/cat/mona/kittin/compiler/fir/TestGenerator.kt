package cat.mona.kittin.compiler.fir

import cat.mona.kittin.compiler.utils.Names
import cat.mona.kittin.compiler.utils.Names.classId
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.descriptors.EffectiveVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.caches.FirCache
import org.jetbrains.kotlin.fir.caches.createCache
import org.jetbrains.kotlin.fir.caches.firCachesFactory
import org.jetbrains.kotlin.fir.caches.getValue
import org.jetbrains.kotlin.fir.containingClassForStaticMemberAttr
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirNamedFunction
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.declarations.builder.buildNamedFunction
import org.jetbrains.kotlin.fir.declarations.hasAnnotation
import org.jetbrains.kotlin.fir.declarations.impl.FirResolvedDeclarationStatusImpl
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.resolve.defaultType
import org.jetbrains.kotlin.fir.resolve.getContainingClass
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

data object Key : GeneratedDeclarationKey()

class TestGenerator(session: FirSession) : FirDeclarationGenerationExtension(session) {

    private val cache: FirCache<FirClassSymbol<*>, Map<Name, FirNamedFunction>?, Nothing?> =
        session.firCachesFactory.createCache(::create)

    override fun getCallableNamesForClass(classSymbol: FirClassSymbol<*>, context: MemberGenerationContext): Set<Name> {
        if (!classSymbol.hasAnnotation(Names.Test.classId, session)) return super.getCallableNamesForClass(
            classSymbol,
            context
        )
        return cache.getValue(classSymbol)?.keys ?: emptySet()
    }

    override fun generateFunctions(
        callableId: CallableId,
        context: MemberGenerationContext?,
    ): List<FirNamedFunctionSymbol> {
        val owner = context?.owner ?: return emptyList()
        val getter = cache.getValue(owner)?.get(callableId.callableName) ?: return emptyList()
        return listOf(getter.symbol)
    }

    fun create(symbol: FirClassSymbol<*>): Map<Name, FirNamedFunction>? = buildMap {
        val test = Name.identifier("test")
        this[test] = buildNamedFunction {
            moduleData = symbol.moduleData
            returnTypeRef = session.builtinTypes.unitType
            dispatchReceiverType = symbol.defaultType()
            name = test
            this.symbol = FirNamedFunctionSymbol(CallableId(symbol.classId, test))
            status = FirResolvedDeclarationStatusImpl(Visibilities.DEFAULT_VISIBILITY, Modality.FINAL, EffectiveVisibility.Public).apply {
            }
            origin = FirDeclarationOrigin.Plugin(Key)
            isLocal = false
            this.source = null
            resolvePhase = FirResolvePhase.BODY_RESOLVE
        }
    }

}