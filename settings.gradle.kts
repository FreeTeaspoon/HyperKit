pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "HyperKit"
include(":hyperos-ui-motion")
include(":hyperos-ui-core")
include(":hyperos-ui-mod")
include(":hyperos-ui-lint")
include(":hyperos-ui-test")
include(":hyperos-ui-screens")
include(":demo")
