plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("maven-publish")
}

android {
    namespace = "dev.hyperkit.mod"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

val miuixVersion = "0.9.5-rc08.1"

dependencies {
    api(project(":hyperos-ui-core"))
    api("top.yukonga.miuix.kmp:miuix-ui:$miuixVersion")
}

afterEvaluate {
    publishing {
        publications {
            create<MavenPublication>("release") {
                from(components["release"])
                groupId = project.group.toString()
                pom {
                    url.set("https://github.com/FreeTeaspoon/HyperKit")
                    licenses {
                        license {
                            name.set("Apache License, Version 2.0")
                            url.set("https://www.apache.org/licenses/LICENSE-2.0")
                        }
                    }
                }
                artifactId = project.name
                version = project.version.toString()
            }
        }
        repositories {
            maven {
                name = "localRelease"
                val channel = if ('-' in project.version.toString()) "build/preview" else "artifacts/release"
                url = rootProject.layout.projectDirectory.dir("$channel/maven").asFile.toURI()
            }
        }
    }
}
