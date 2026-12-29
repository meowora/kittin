import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    kotlin("jvm")
    id("org.jetbrains.intellij.platform")
    //id("org.jetbrains.changelog") version "2.5.0"
}

version = parent!!.version

tasks.jar {
    archiveBaseName = "kittin"
    archiveClassifier = project.name
}

dependencies {
    testImplementation("junit:junit:4.13.2")

    // IntelliJ Platform Gradle Plugin Dependencies Extension - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html
    intellijPlatform {
        intellijIdea("2026.2.5")

        bundledPlugin("org.jetbrains.kotlin")
        bundledPlugin("org.jetbrains.plugins.gradle")
        bundledModule("kotlin.gradle.gradle-java")
        bundledModule("intellij.kotlin.compilerPlugins.support.gradle")

        testFramework(TestFrameworkType.Platform)
    }
}