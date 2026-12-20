package cat.mona.kittin

/**
 * See [org.spongepowered.asm.mixin.gen.Accessor]
 */
@Target(AnnotationTarget.LOCAL_VARIABLE, AnnotationTarget.FUNCTION, AnnotationTarget.FIELD, AnnotationTarget.PROPERTY, AnnotationTarget.PROPERTY_GETTER, AnnotationTarget.PROPERTY_SETTER)
@Retention(AnnotationRetention.RUNTIME)
public annotation class Accessor(

    val value: String,


    val remap: Boolean = true

)
