package cat.mona.kittins.gradle

import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input

abstract class BaseKittinExtension {

    @get:Input abstract val modId: Property<String>
    @get:Input abstract val modPackage: Property<String>

    @get:Input abstract val required: Property<Boolean>
    @get:Input abstract val minVersion: Property<String>
    @get:Input abstract val compatibilityLevel: Property<String>
    @get:Input abstract val mixinPlugin: Property<String>
    @get:Input abstract val mixinExtrasVersion: Property<String>
    @get:Input abstract val injectorsRequired: Property<Int>

}

abstract class KittinExtension : BaseKittinExtension() {

    @get:Input abstract val compilations: NamedDomainObjectContainer<BaseKittinExtension>

}