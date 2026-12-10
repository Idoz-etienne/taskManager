// L'Android Gradle Plugin est chargé via le classpath racine (même classloader que
// le plugin Kotlin), sauf en mode `-PcoreOnly=true` où il n'est pas nécessaire.
buildscript {
    if (gradle.startParameter.projectProperties["coreOnly"] != "true") {
        repositories {
            google()
            mavenCentral()
        }
        dependencies {
            classpath(libs.android.gradle.plugin)
        }
    }
}

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
