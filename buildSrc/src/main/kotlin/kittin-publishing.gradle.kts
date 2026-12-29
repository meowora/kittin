import org.gradle.kotlin.dsl.`maven-publish`

plugins {
    `maven-publish`
}


publishing {
    repositories {
        val isSnapshot = listOf("-", "+").any { it in version.toString()}
        maven {
            name = buildString {
                append("kittin")
                if (isSnapshot) {
                    append("Snapshot")
                }
                append("Maven")
            }

            setUrl(buildString {
                append("https://maven.mona.cat/")
                if (project.parent?.name == "gradle-plugin") {
                    append("plugins")
                } else if (isSnapshot) {
                    append("snapshots")
                } else {
                    append("releases")
                }
            })

            authentication {
                credentials {
                    username = providers.gradleProperty("mona_maven_user").orNull
                    password = providers.gradleProperty("mona_maven_pass").orNull
                }
            }
        }
    }
}