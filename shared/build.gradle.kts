plugins {
    kotlin("jvm")
    alias(libs.plugins.buildconfig)
    `kittin-publishing`
}

version = rootProject.version
group = "cat.mona"

dependencies {
    compileOnly(kotlin("stdlib"))
}

publishing {
    publications {
        create("kittin-shared", MavenPublication::class.java) {
            from(components["java"])
            group = "cat.mona"
            artifactId = "kittin-shared"
        }
    }
}

buildConfig {
    useKotlinOutput {
        internalVisibility = false
    }

    className = "SharedBuildConfig"
    packageName("cat.mona.kittin.shared")
    buildConfigField("String", "KOTLIN_PLUGIN_ID", "\"${rootProject.property("plugin_id")}\"")
    buildConfigField("String", "MAVEN_GROUP", "\"${rootProject.property("maven_group")}\"")
    buildConfigField("String", "COMPILER_ARTIFACT", "\"${rootProject.property("compiler_artifact")}\"")
    buildConfigField("String", "BRIDGE_ARTIFACT", "\"${rootProject.property("bridge_artifact")}\"")
    buildConfigField("String", "VERSION", "\"${rootProject.version}\"")
}