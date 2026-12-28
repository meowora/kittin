package cat.mona.kittin.compiler.utils

import cat.mona.kittin.compiler.utils.Names.classId
import org.jetbrains.kotlin.fir.FirAnnotationContainer
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.hasAnnotation

object FirAnnotationUtils {

    context(session: FirSession)
    val FirAnnotationContainer.isAccessorOrInvoker get() = isAccessor || isInvoker

    context(session: FirSession)
    val FirAnnotationContainer.isAccessor get() = this.hasAnnotation(Names.Accessor.classId, session)

    context(session: FirSession)
    val FirAnnotationContainer.isInvoker get() = this.hasAnnotation(Names.Invoker.classId, session)

    context(session: FirSession)
    val FirAnnotationContainer.isInjectedProperty get() = this.hasAnnotation(Names.InjectedProperty.classId, session)

}