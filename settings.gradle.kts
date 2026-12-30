import org.jetbrains.intellij.platform.gradle.extensions.intellijPlatform
import kotlin.io.path.readLines

pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.mona.cat/plugins")
        maven("https://maven.fabricmc.net/")
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10"
    id("org.jetbrains.intellij.platform.settings") version "2.20.1"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        intellijPlatform {
            defaultRepositories()
        }
    }
}

rootProject.name = "kittin"

val ijVersions =  rootProject.projectDir.toPath().resolve("compiler-plugin/ij-compiler-versions.txt").readLines()

stonecutter.create(":compiler-plugin") {
    version("2.5.0")
    version("2.4.20")
    version("2.4.0")

    ijVersions.forEach {
        version(it, it.substringBefore("-"))
    }
}


stonecutter.create(":gradle-plugin") {
    version("2.5.0")
    version("2.4.20")
    version("2.4.0")
}

stonecutter.create(":intellij-plugin") {
    version("26.4")
}

include("bridge")
include("shared")
include("test")

buildscript {
    dependencies {
        classpath("org.ow2.asm:asm:9.10.1")
    }
}