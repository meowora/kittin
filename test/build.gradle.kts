@file:OptIn(ExperimentalTime::class)

import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.lang.instrument.Instrumentation
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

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

loom.runs {
    named("client") {
        jvmArguments.add("-Dmixin.debug.export=true")
    }
}

tasks.compileKotlin {
    doLast {
        val started = Clock.System.now()
        outputs.files.forEach {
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
                        if (descriptor == "Lkotlin/Metadata;" ||descriptor == "Lcat/mona/kittin/KittinGenerated;" ) {
                            return null
                        }
                        return super.visitAnnotation(descriptor, visible)
                    }
                }, 0)

                it.writeBytes(writer.toByteArray())
            }
        }
        println("Took ${Clock.System.now() - started}")
    }
}