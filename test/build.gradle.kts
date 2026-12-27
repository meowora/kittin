import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm")
    id("net.fabricmc.fabric-loom") version "1.19-SNAPSHOT"
}

repositories {
    mavenLocal()
    mavenCentral()
}

kotlin.compilerOptions {
    freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
}

dependencies {
    minecraft("net.minecraft:minecraft:26.4")
    implementation(kotlin("stdlib"))

    implementation("net.fabricmc:fabric-loader:0.20.1")

    kotlinCompilerPluginClasspathMain(rootProject.project(":compiler-plugin:2.5.0"))
    implementation(rootProject.project(":bridge"))
}

tasks.compileKotlin {
    outputs.upToDateWhen { false }
}
