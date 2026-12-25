plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// The release key and its passwords live outside git, in ~/.gradle/gradle.properties.
// A clone without them builds with the debug key.
val signingProps = listOf(
    "releaseStoreFile", "releaseStorePassword", "releaseKeyAlias", "releaseKeyPassword",
).associateWith { providers.gradleProperty(it).orNull }
val hasReleaseKey = signingProps.values.all { it != null }
if (!hasReleaseKey && signingProps.values.any { it != null }) {
    throw GradleException(
        "Release signing: set all of ${signingProps.keys} or none, " +
            "missing ${signingProps.filterValues { it == null }.keys}"
    )
}
fun signingProp(name: String) = signingProps.getValue(name)!!

android {
    namespace = "com.calorie.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.calorie.app"
        minSdk = 31
        targetSdk = 36
        versionCode = 11
        versionName = "1.1"
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = file(signingProp("releaseStoreFile"))
                storePassword = signingProp("releaseStorePassword")
                keyAlias = signingProp("releaseKeyAlias")
                keyPassword = signingProp("releaseKeyPassword")
            }
        }
    }

    buildTypes {
        debug {
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (hasReleaseKey) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Language list for the per-app language setting on Android 13+.
    androidResources {
        generateLocaleConfig = true
    }
    // The Anthropic SDK pulls in Jackson and Kotlin: the same metadata files in several jars.
    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*",
                "META-INF/*.kotlin_module", "META-INF/versions/9/previous-compilation-data.bin",
            )
        }
    }
}

kotlin {
    jvmToolchain(17)
}

gradle.taskGraph.whenReady {
    if (!hasReleaseKey && allTasks.any { it.name == "packageRelease" }) {
        logger.warn("Release signing properties are not set: the release APK is signed with the debug key")
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    // Retry queue for Claude requests: resends in the background once the service is back.
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    ksp("androidx.room:room-compiler:2.7.2")
    // Claude API (food recognition from photos and text).
    implementation("com.anthropic:anthropic-java:2.66.0")
    // Gemini over plain REST; the same OkHttp the Claude SDK already brings.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Claude Console pages in an in-app browser tab.
    implementation("androidx.browser:browser:1.8.0")
    // Google barcode scanner: ready-made UI, no camera permission.
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    // Walks and workouts from watches and apps other than Pulsar (compatibility mode).
    implementation("androidx.health.connect:connect-client:1.1.0")
    // Google services pull in an old Fragment, and activity results require 1.3+.
    implementation("androidx.fragment:fragment-ktx:1.8.6")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
