import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val externalKeyProps = System.getenv("BRO_KEY_PROPERTIES_PATH")
    ?.takeIf { it.isNotBlank() }
    ?.let { file(it) }
    ?: file("${System.getProperty("user.home")}/.familia-bro-signing/navegador-bro/key.properties")
val keyPropertiesFile = listOf(externalKeyProps, rootProject.file("key.properties"))
    .firstOrNull { it.exists() }
val keyProperties = Properties().apply {
    if (keyPropertiesFile != null && keyPropertiesFile.exists()) {
        keyPropertiesFile.inputStream().use { load(it) }
    }
}
val releaseStorePath = keyProperties.getProperty("storeFile") ?: System.getenv("BRO_KEYSTORE_PATH")
val releaseStoreFile = releaseStorePath?.takeIf { it.isNotBlank() }?.let { raw ->
    val direct = file(raw)
    when {
        direct.isAbsolute && direct.exists() -> direct
        keyPropertiesFile != null -> File(keyPropertiesFile.parentFile, raw)
        else -> rootProject.file(raw)
    }
}
val releaseStorePassword = keyProperties.getProperty("storePassword") ?: System.getenv("BRO_KEYSTORE_PASSWORD")
val releaseKeyAlias = keyProperties.getProperty("keyAlias") ?: System.getenv("BRO_KEY_ALIAS")
val releaseKeyPassword = keyProperties.getProperty("keyPassword") ?: System.getenv("BRO_KEY_PASSWORD")
val hasReleaseKeystore = releaseStoreFile?.exists() == true &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "com.danymaxapps.navegadorbro"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.danymaxapps.navegadorbro"
        minSdk = 26
        targetSdk = 35
        versionCode = 49
        versionName = "2.6.0"
        vectorDrawables.useSupportLibrary = true
    }

    if (hasReleaseKeystore) {
        signingConfigs {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.5.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta2")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
}
