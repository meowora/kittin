@file:Suppress("INVISIBLE_REFERENCE", "INFERRED_INVISIBLE_RETURN_TYPE_WARNING", "ERROR_SUPPRESSION")

package cat.mona.kittins.gradle

import cat.mona.kittin.BuildConfig
import cat.mona.kittin.shared.CompilerOptionNames
import cat.mona.kittin.shared.SharedBuildConfig
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.SourceSetContainer
import org.jetbrains.kotlin.gradle.InternalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.kotlinExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption
import org.jetbrains.kotlin.gradle.plugin.mpp.internal
import org.jetbrains.kotlin.gradle.tasks.AbstractKotlinCompile
import org.jetbrains.kotlin.gradle.tasks.CompilerPluginOptions
import org.jetbrains.kotlin.gradle.utils.targets
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.net.URI
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.time.Clock

@OptIn(InternalKotlinGradlePluginApi::class)
class KittinPlugin : Plugin<Project> {
    val KotlinCompilation<*>.normalName: String
        get() {
            return if (target.disambiguationClassifier != null) {
                target.disambiguationClassifier + name.replaceFirstChar { it.titlecase() }
            } else {
                name
            }
        }

    override fun apply(target: Project) {
        val isKittinDevEnv = target.rootProject.hasProperty("cat.mona.kittin.dev_env")
        if (isKittinDevEnv) {
            println("Loading kittin plugin in dev mode!")
        }

        if (!isKittinDevEnv) {
            target.repositories.maven {
                it.url = URI("https://maven.mona.cat/releases")
                it.name = "Kittin Maven"
                it.content { it.includeGroupAndSubgroups("cat.mona") }
            }
            target.repositories.maven {
                it.url = URI("https://maven.mona.cat/snapshots")
                it.name = "Kittin Maven (Snapshots)"
                it.content { it.includeGroupAndSubgroups("cat.mona") }
            }
        }

        val kittinExtension = target.extensions.create("kittin", KittinExtension::class.java)
        val sourceSets = target.extensions.getByType(SourceSetContainer::class.java)

        target.kotlinExtension.targets.flatMap { it.compilations }.forEach {
            val configurations = it.internal.configurations
            val pluginConfiguration = configurations.pluginConfiguration

            if (!isKittinDevEnv) {
                val compiler = target.dependencyFactory.create(SharedBuildConfig.MAVEN_GROUP, SharedBuildConfig.COMPILER_ARTIFACT, SharedBuildConfig.VERSION)
                compiler.capabilities {
                    it.requireCapability("cat.mona:kittin-${BuildConfig.KOTLIN_VERSION}:${SharedBuildConfig.VERSION}")
                }
                target.dependencies.add(pluginConfiguration.name, compiler)
                target.dependencies.add(pluginConfiguration.name, target.dependencyFactory.create(SharedBuildConfig.MAVEN_GROUP, SharedBuildConfig.BRIDGE_ARTIFACT, SharedBuildConfig.VERSION))
                target.dependencies.add(configurations.implementationConfiguration.name, target.dependencyFactory.create(SharedBuildConfig.MAVEN_GROUP, SharedBuildConfig.BRIDGE_ARTIFACT, SharedBuildConfig.VERSION))
            }

            val kittinGeneratedResources = it.project.layout.buildDirectory.dir("generated/kittin/${it.normalName}")
            it.defaultSourceSet.resources.srcDir(kittinGeneratedResources)

            val tasks = it.project.tasks
            tasks.named(sourceSets.named(it.defaultSourceSet.name).map { it.processResourcesTaskName }.get()).configure { task ->
                task.mustRunAfter(it.compileTaskProvider)
                task.dependsOn(it.compileTaskProvider)
            }

            it.compileTaskProvider.configure { task ->
                if (task is AbstractKotlinCompile<*>) {
                    val modId = kittinExtension.get(it, BaseKittinExtension::modId).unwrap("No modid was set!")
                    task.pluginOptions.add(
                        task.project.collectOptions(
                            it,
                            kittinExtension,
                            kittinGeneratedResources.get().asFile.toPath().resolve("$modId.${it.normalName}.mixins.json")
                        )
                    )

                    // this removes the class level @Metadata annotation, we can't do that in the kotlin plugin since it's required to be present for incremental compilation to work properly
                    task.doLast {
                        val started = Clock.System.now()
                        it.outputs.files.forEach {
                            it.walk().filter { it.extension == "class" }.forEach {
                                val classReader = ClassReader(it.readBytes())
                                val writer = ClassWriter(0)

                                var needsToStrip = false
                                classReader.accept(object : ClassVisitor(Opcodes.ASM9) {
                                    override fun visitAnnotation(descriptor: String?, visible: Boolean): AnnotationVisitor? {
                                        needsToStrip = needsToStrip || descriptor == "Lcat/mona/kittin/KittinGenerated;"
                                        return super.visitAnnotation(descriptor, visible)
                                    }
                                }, 0)

                                if (!needsToStrip) return@forEach
                                classReader.accept(object : ClassVisitor(Opcodes.ASM9, writer) {
                                    override fun visitAnnotation(descriptor: String?, visible: Boolean): AnnotationVisitor? {
                                        if (descriptor == "Lkotlin/Metadata;" || descriptor == "Lcat/mona/kittin/KittinGenerated;") {
                                            return null
                                        }
                                        return super.visitAnnotation(descriptor, visible)
                                    }
                                }, 0)

                                it.writeBytes(writer.toByteArray())
                            }
                        }
                        println("Kittin post processing took ${Clock.System.now() - started}")
                    }
                }
            }
        }
    }

    fun <T : Any> KittinExtension.get(compilation: KotlinCompilation<*>, extensionGetter: BaseKittinExtension.() -> Provider<T>): Provider<T> {
        val override = this.compilations.findByName(compilation.name)
        val defaultProvider = this.extensionGetter()
        return override?.extensionGetter()?.orElse(defaultProvider) ?: defaultProvider
    }

    fun <T : Any> Provider<T>.unwrap(message: String): T {
        if (this.isPresent) {
            return this.get()
        }
        error(message)
    }

    fun Project.collectOptions(compilation: KotlinCompilation<*>, extension: KittinExtension, mixinFile: Path): CompilerPluginOptions = CompilerPluginOptions().apply {


        this.addPluginArgument(
            SharedBuildConfig.KOTLIN_PLUGIN_ID,
            SubpluginOption(
                CompilerOptionNames.MOD_ID,
                extension.get(compilation, BaseKittinExtension::modId).unwrap("No modid was set!")
            )
        )

        this.addPluginArgument(
            SharedBuildConfig.KOTLIN_PLUGIN_ID,
            SubpluginOption(
                CompilerOptionNames.MOD_PACKAGE,
                extension.get(compilation, BaseKittinExtension::modPackage).unwrap("No modpackage was set!")
            )
        )

        this.addPluginArgument(
            SharedBuildConfig.KOTLIN_PLUGIN_ID,
            SubpluginOption(
                CompilerOptionNames.MIXIN_FILE,
                mixinFile.absolutePathString()
            )
        )
    }
}