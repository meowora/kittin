import org.gradle.api.publish.internal.component.DefaultAdhocSoftwareComponent
import org.gradle.kotlin.dsl.support.serviceOf
import org.jetbrains.intellij.platform.gradle.utils.asPath
import kotlin.io.path.readLines

plugins {
    id("dev.kikugie.stonecutter")
    `kittin-publishing`
}

group = "cat.mona"
stonecutter active "2.5.0"
version = rootProject.version

val ijVersions = project.layout.projectDirectory.asPath.resolve("ij-compiler-versions.txt").readLines()

stonecutter {
    parameters {
        ijVersions.forEach {
            constants["i" + it.replace(".", "_")] = (node.project.name == it)
        }
        constants["intellij"] = (node.project.name in ijVersions)
    }
}

evaluationDependsOnChildren()

//<editor-fold desc="Publishing setup">
val componentFactory = project.serviceOf<SoftwareComponentFactory>()
val kittinComponent = componentFactory.adhoc("kittin")

stonecutter.versions.forEach { (project, _) ->
    val gradleFriendlyVersion = project.replace(".", "")
    val project = project(project)

    val java = project.components.getByName<DefaultAdhocSoftwareComponent>("java")
    java.usages.forEach { context ->
        val config = configurations.create(gradleFriendlyVersion + "_" + context.name) {
            isCanBeResolved = false
            isCanBeConsumed = true

            attributes.addAllLater(context.attributes)
            outgoing.artifacts.addAll(context.artifacts)
            dependencies.addAll( context.dependencies)
            dependencyConstraints.addAll(context.dependencyConstraints)

            outgoing.capability("cat.mona:kittin-${project.name}:${rootProject.version}")
            outgoing.capability("cat.mona:kittin:${rootProject.version}")
        }
        kittinComponent.addVariantsFromConfiguration(config) {
            mapToOptional()
        }
    }
}

publishing {
    publications {
        create("kittin-plugin", MavenPublication::class.java) {
            from(kittinComponent)
            group = "cat.mona"
            artifactId = "kittin-compiler"
        }
    }
}
//</editor-fold>

tasks.register("buildAll") {
    group = "build"
    description = "Builds all subprojects"


    stonecutter.versions.forEach { (project, _) ->
        val project = project(project)
        project.tasks.named("build").let {
            mustRunAfter(it)
            dependsOn(it)
        }
    }
}