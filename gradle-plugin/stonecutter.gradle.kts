stonecutter active "2.5.0"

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