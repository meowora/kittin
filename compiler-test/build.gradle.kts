import org.jetbrains.kotlin.gradle.plugin.CompilerPluginConfig
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm")
}

repositories {
    fun scopedMaven(url: String, vararg paths: String) = maven(url) { content { paths.forEach(::includeGroupAndSubgroups) } }

    scopedMaven("https://maven.fabricmc.net/", "net.fabricmc", "org.spongepowered")
    mavenCentral()
}

dependencies {
    implementation(project(":plugin-annotations"))
    implementation("net.fabricmc:sponge-mixin:0.17.0+mixin.0.8.7")

    kotlinCompilerPluginClasspath(project(":compiler-plugin"))
}

tasks.withType<KotlinCompile> {
    // "-P plugin:cat.mona.kittin:$name=$value"
    fun CompilerPluginConfig.option(name: String, value: Any) = apply {
        this.addPluginArgument("cat.mona.kittin", SubpluginOption(name, value.toString()))
    }
    pluginOptions.add(
        CompilerPluginConfig()
            .option("modId", "testmodid")
            .option("modPackage", "cat.mona.testmod")
            .option("mixinFile", "test.mixins.json")
    )
}
