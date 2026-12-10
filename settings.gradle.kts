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

rootProject.name = "taskmanager"

// Moteur de règles : Kotlin pur, sans dépendance Android.
include(":core")

// `-PcoreOnly=true` permet de compiler et tester le moteur sans SDK Android.
if (providers.gradleProperty("coreOnly").orNull != "true") {
    include(":app")
}
