import org.jetbrains.kotlin.gradle.dsl.ExplicitApiMode

plugins {
    kotlin("jvm")
    `kittin-publishing`
}

kotlin {
    explicitApi = ExplicitApiMode.Strict
}

dependencies {
    implementation(kotlin("stdlib"))
}

group = "cat.mona"
version = parent!!.version

publishing {
    publications {
        create("kittin-bridge", MavenPublication::class.java) {
            from(components["java"])
            group = "cat.mona"
            artifactId = "kittin-bridge"
        }
    }
}