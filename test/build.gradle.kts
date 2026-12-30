@file:OptIn(ExperimentalTime::class)

import kotlin.time.ExperimentalTime

plugins {
    kotlin("jvm")
    id("net.fabricmc.fabric-loom") version "1.19-SNAPSHOT"
    id("cat.mona.kittin") version "1.0.0-beta.3+2.5.0"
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
    compilerOptions.freeCompilerArgs.add("-Xrender-internal-diagnostic-names")
}

loom.runs {
    named("client") {
        jvmArguments.add("-Dmixin.debug=true")
    }
}


kittin {
    modId = "kittin-test-mod"
    modPackage = "cat.mona.kittin.test"
}