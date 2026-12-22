plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

val releaseKeystore = System.getenv("STORESCORE_KEYSTORE_FILE")

android {
    namespace = "com.storescore.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.storescore.app"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("STORESCORE_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("STORESCORE_VERSION_NAME") ?: "0.1.0-dev"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Recorded instruments: stored as they are, so that the engine can map them into memory.
    androidResources { localeFilters += listOf("en", "iw"); noCompress += "ssp" }
    sourceSets { getByName("main").assets.srcDir("../sounds/packs") }
    signingConfigs {
        if (releaseKeystore != null) create("release") {
            storeFile = file(releaseKeystore)
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
        }
    }
    buildTypes {
        // Android runs debuggable apps several times slower. On the emulator the app has to run as it does on a customer's phone.
        debug { isDebuggable = !providers.gradleProperty("trialRelease").isPresent }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
                // For trying out the shrunk build on an emulator; never what is published.
                ?: signingConfigs.getByName("debug").takeIf { providers.gradleProperty("trialRelease").isPresent }
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxHeapSize = "3g" } } }
    lint { abortOnError = true; warningsAsErrors = false; disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi") }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":engine"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.preview)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.media3.session)
    implementation(libs.media3.common)
    implementation(libs.glance.appwidget)
    implementation(libs.work.runtime)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)
    debugImplementation(libs.compose.tooling)
    debugImplementation(libs.compose.test.manifest)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.compose.test.junit4)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.coroutines.test)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.uiautomator)
}

// Robolectric would download its Android runtime from inside the tests, with no retry or cache. Gradle fetches it instead.
val robolectricRuntime: Configuration by configurations.creating { isTransitive = false }
dependencies {
    // One per SDK level named in the tests: 35 (default) and 32.
    robolectricRuntime("org.robolectric:android-all-instrumented:15-robolectric-13954326-i7")
}
val robolectricRuntime32: Configuration by configurations.creating { isTransitive = false }
dependencies { robolectricRuntime32("org.robolectric:android-all-instrumented:12.1-robolectric-8229987-i7") }
val robolectricJars by tasks.registering(Sync::class) {
    from(robolectricRuntime, robolectricRuntime32)
    into(layout.buildDirectory.dir("robolectric"))
}
tasks.withType<Test>().configureEach {
    dependsOn(robolectricJars)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric").get().asFile.path)
}
