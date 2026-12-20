package cat.mona.kittin

import kotlin.reflect.KClass

@Suppress("NOTHING_TO_INLINE")
public inline fun kittinGenerated(): Nothing = throw NotImplementedError("Kittin plugin didn't run!")

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
public annotation class Kittin(
    val value: KClass<*>,

    val priority: Int = 1000,

    val remap: Boolean = true,
)

@Target(AnnotationTarget.LOCAL_VARIABLE, AnnotationTarget.FUNCTION, AnnotationTarget.FIELD, AnnotationTarget.PROPERTY, AnnotationTarget.PROPERTY_GETTER, AnnotationTarget.PROPERTY_SETTER)
@Retention(AnnotationRetention.RUNTIME)
public annotation class Shadow(
    val value: String,
)

public annotation class Dump
