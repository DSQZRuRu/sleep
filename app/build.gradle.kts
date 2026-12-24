import java.time.Duration

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Image Android utilisée par Robolectric pour les captures d'écran, résolue par Gradle (pas de téléchargement au test).
val robolectricJars: Configuration by configurations.creating
val copyRobolectricJars by tasks.registering(Copy::class) {
    from(robolectricJars)
    into(layout.buildDirectory.dir("robolectric-jars"))
}

android {
    namespace = "com.somnia"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.somnia"
        minSdk = 26
        targetSdk = 35
        // En CI, le numéro de build GitHub Actions sert de versionCode : il ne fait que croître,
        // ce qui permet à l'app de détecter et d'installer les nouvelles versions.
        val ciBuild = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = ciBuild
        versionName = "0.2.$ciBuild"
        buildConfigField("String", "GITHUB_REPO", "\"DSQZRuRu/sleep\"")
    }

    // Clé de debug fixe, versionnée : chaque APK de CI a la même signature,
    // donc une nouvelle version s'installe par-dessus l'ancienne.
    // (Clé publique de debug uniquement, à ne jamais utiliser pour une publication.)
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Captures d'écran (Robolectric) seulement sur demande : ./gradlew testDebugUnitTest -Pscreens
                if (project.hasProperty("screens")) {
                    it.dependsOn(copyRobolectricJars)
                    it.systemProperty("robolectric.offline", "true")
                    it.systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric-jars").get().asFile.absolutePath)
                    it.systemProperty("roborazzi.test.record", "true")
                    it.timeout.set(Duration.ofMinutes(6))
                    it.testLogging { events("started", "passed", "failed", "skipped") }
                    it.maxHeapSize = "3g"
                } else {
                    it.exclude("**/screens/**", "**/flows/**")
                }
            }
        }
    }
    lint {
        // Seulement ce qui fait planter ou taire l'app sur un vrai téléphone (surtout les Android plus anciens).
        checkOnly += setOf(
            "NewApi", "MissingPermission", "WrongConstant", "UnspecifiedImmutableFlag", "ForegroundServiceType",
            "ScheduleExactAlarm", "NotificationPermission", "UnspecifiedRegisterReceiverFlag", "ResourceType", "Recycle",
            "MissingSuperCall", "Range", "WrongThread", "StringFormatInvalid", "StringFormatMatches",
            "CoroutineCreationDuringComposition", "UnrememberedMutableState", "FlowOperatorInvokedInComposition",
        )
        textReport = true
        textOutput = file("build/reports/lint.txt")
        checkReleaseBuilds = false
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.health.connect)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    robolectricJars("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7") { isTransitive = false }
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
