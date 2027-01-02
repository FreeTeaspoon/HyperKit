plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("maven-publish")
}

android {
    namespace = "dev.hyperkit.ui"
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

val miuixVersion = "0.9.5-rc06.2"

dependencies {
    api(project(":hyperos-ui-motion"))
    api("androidx.compose.foundation:foundation:1.13.0")
    api("top.yukonga.miuix.kmp:miuix-ui:$miuixVersion")
    api("top.yukonga.miuix.kmp:miuix-preference:$miuixVersion")
    api("top.yukonga.miuix.kmp:miuix-glass:$miuixVersion")
    api("top.yukonga.miuix.kmp:miuix-icons-symbol:$miuixVersion")
    api("top.yukonga.miuix.kmp:miuix-nav:$miuixVersion")
    api("top.yukonga.miuix.kmp:miuix-blur:$miuixVersion")
    api("top.yukonga.miuix.kmp:miuix-material:$miuixVersion")

    lintPublish(project(":hyperos-ui-lint")) {
        isTransitive = false
    }

    testImplementation("junit:junit:4.13.2")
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
