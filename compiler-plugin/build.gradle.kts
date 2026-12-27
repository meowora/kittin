plugins {
    kotlin("jvm")
}

group = "cat.mona"
version = parent!!.version

val isIjBuild = project.name.contains("ij") || project.name.contains("-dev-")

repositories {
    mavenCentral()

    if (isIjBuild) {
        maven("https://packages.jetbrains.team/maven/p/ij/intellij-dependencies")
    }
}

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-compiler:${project.name}")
}

tasks.jar {
    archiveClassifier = project.name
    archiveBaseName = "kittin-compiler"
}