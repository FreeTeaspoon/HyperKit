plugins {
    id("com.android.library") version "9.5.1" apply false
    id("com.android.application") version "9.5.1" apply false
    id("com.android.lint") version "9.5.1" apply false
    id("org.jetbrains.kotlin.jvm") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}

allprojects {
    group = "dev.hyperkit"
    version = "2.3.0-rc.1"
}

// A source archive should be independent of empty package directories left by local refactors.
subprojects {
    tasks.withType<Jar>().configureEach {
        if (name == "sourceReleaseJar") includeEmptyDirs = false
    }
}
