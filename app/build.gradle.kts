import java.util.Properties

plugins {
    id("io.aravind9643.android-app") version "1.1.0"
    alias(core.plugins.kotlin.serialization)
    alias(core.plugins.ksp)
    alias(core.plugins.roborazzi)
}

coreApp {
    fileName = "TeleDrive"
    keyAlias = "teledrive"
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun secret(name: String): String =
    (localProps.getProperty(name) ?: System.getenv(name) ?: "").trim().replace("\"", "")

android {
    namespace = "io.aravind9643.teledrive"

    defaultConfig {
        applicationId = "io.aravind9643.teledrive"
        versionCode = 2
        versionName = "1.1.0"

        buildConfigField("int", "TELEGRAM_API_ID", (secret("TELEGRAM_API_ID").toIntOrNull() ?: 0).toString())
        buildConfigField("String", "TELEGRAM_API_HASH", "\"${secret("TELEGRAM_API_HASH")}\"")
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
        }
        release {
            // TDLib is reached through JNI and reflection, and TeleDrive has never shipped shrunk. Turn R8 on only
            // after the shrunk build has been tried on a phone (sign-in, upload, download, backup).
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.maxParallelForks = 3
                it.maxHeapSize = "2g"
            }
        }
    }
}
kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
            "kotlinx.coroutines.FlowPreview",
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(core.androidx.core.ktx)
    implementation(core.androidx.appcompat)
    implementation(core.androidx.core.splashscreen)
    implementation(core.androidx.activity.compose)
    implementation(core.androidx.lifecycle.runtime.compose)
    implementation(core.androidx.lifecycle.viewmodel.compose)
    implementation(core.androidx.lifecycle.process)

    implementation(platform(core.compose.bom))
    implementation(core.compose.ui)
    implementation(core.compose.ui.tooling.preview)
    implementation(core.compose.material3)
    implementation(core.compose.material3.adaptive.navigation.suite)
    implementation(core.compose.material.icons.extended)
    implementation(core.androidx.navigation.compose)
    implementation(core.core.ui)
    implementation(core.core.update)
    implementation(core.core.format)
    implementation(core.core.lock)
    debugImplementation(core.compose.ui.tooling)

    implementation(core.androidx.room.runtime)
    implementation(core.androidx.room.ktx)
    ksp(core.androidx.room.compiler)

    implementation(core.androidx.work.runtime)
    implementation(core.androidx.datastore.preferences)
    implementation(core.androidx.security.crypto)

    implementation(core.media3.exoplayer)
    implementation(core.media3.ui)
    implementation(core.coil.compose)
    implementation(core.coil.video)

    implementation(core.kotlinx.coroutines.android)
    implementation(core.kotlinx.serialization.json)
    implementation(libs.mlkit.document.scanner)
    implementation(libs.mlkit.text.recognition)
    implementation(core.zxing.core)
    implementation(libs.tdlib.core)

    testImplementation(core.junit)
    testImplementation(core.kotlinx.coroutines.test)
    testImplementation(core.robolectric)
    testImplementation(core.roborazzi)
    testImplementation(core.roborazzi.compose)
    testImplementation(core.androidx.test.core)
    testImplementation(platform(core.compose.bom))
    testImplementation(core.compose.ui.test.junit4)
    debugImplementation(core.compose.ui.test.manifest)
}

