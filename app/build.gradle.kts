import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.idoz.taskmanager"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.idoz.taskmanager"
        minSdk = 26
        targetSdk = 36
        versionCode = 50
        versionName = "1.16.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Clé de debug FIXE (0.13.5, T5) : chaque APK debug, de la CI comme d'Android Studio,
        // a la même signature, donc une nouvelle version s'installe par-dessus l'ancienne sans
        // perdre les données. Clé publique par choix (elle ne protège rien) ; la clé de release
        // signée (1.0.0) restera secrète.
        getByName("debug") {
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Clé de RELEASE (1.0.0, B11) : secrète, jamais dans le dépôt. La CI la reçoit des secrets
        // GitHub (HOKORI_*) et la décode dans HOKORI_KEYSTORE_FILE. Sans elle (build local, PR
        // sans secrets), l'APK release est construit non signé.
        System.getenv("HOKORI_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }?.let { path ->
            create("release") {
                storeFile = file(path)
                storePassword = System.getenv("HOKORI_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("HOKORI_KEY_ALIAS")
                keyPassword = System.getenv("HOKORI_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // 1.0.0 : l'APK debug (avec les Outils de test) devient une app à part, « Hokori-debug »,
            // installable à côté de la vraie, avec ses propres données.
            applicationIdSuffix = ".debug"
        }
        release {
            // R8 (K5) : code réduit et optimisé ; règles dans proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        // Tests unitaires Robolectric : ressources Android disponibles sur la JVM.
        unitTests.isIncludeAndroidResources = true
    }

    // Les schémas exportés servent au test de schéma / de migration instrumenté.
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Schémas Room exportés et versionnés : base des tests de migration des prochains incréments.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":core"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Tests unitaires (JVM, Robolectric)
    testImplementation(libs.junit)
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)

    // Tests système (émulateur / appareil)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.espresso.intents)
    androidTestImplementation(kotlin("test"))
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
