plugins {
    kotlin("jvm")
    alias(libs.plugins.buildconfig)
    alias(libs.plugins.gradle.plugin)
    `kittin-publishing`
}

group = "cat.mona.kittin"
version = rootProject.version.toString() + "+${stonecutter.current.version}"

dependencies {
    compileOnly(kotlin("gradle-plugin-api", stonecutter.current.version))
    compileOnly(kotlin("gradle-plugin", stonecutter.current.version))
    implementation(project(":shared"))
    implementation("org.ow2.asm:asm:9.10.1")
}

sourceSets

buildConfig {
    useKotlinOutput {
        internalVisibility = true
    }

    packageName(group.toString())
    buildConfigField("String", "KOTLIN_VERSION", "\"${stonecutter.current.version}\"")
}

gradlePlugin {
    plugins {
        create("kittin") {
            id = "cat.mona.kittin"
            displayName = "Kittin"
            description = "Allows to create mixins with kotlin"
            implementationClass = "cat.mona.kittins.gradle.KittinPlugin"
        }
    }
}