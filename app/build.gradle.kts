import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

// Where 360search runs, read from local.properties so the address and key stay out of the source.
val search360Url = localProperties.getProperty("SEARCH360_URL", "").trimEnd('/')
val search360Key = localProperties.getProperty("SEARCH360_KEY", "")

// Where announcements are registered. Empty means the app never registers for them.
val pushUrl = localProperties.getProperty("PUSH_URL", "").trimEnd('/')
val pushKey = localProperties.getProperty("PUSH_KEY", "")

// Firebase only configures itself when its file is present, so the app still builds and runs without it.
if (file("google-services.json").exists()) pluginManager.apply("com.google.gms.google-services")

android {
    namespace = "com.ceexplorer.browser"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ceexplorer.browser"
        minSdk = 23
        targetSdk = 36
        versionCode = 39
        versionName = "39.0.0"

        buildConfigField("String", "SEARCH360_URL", "\"\"")
        buildConfigField("String", "SEARCH360_KEY", "\"\"")
        buildConfigField("String", "PUSH_URL", "\"$pushUrl\"")
        buildConfigField("String", "PUSH_KEY", "\"$pushKey\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = localProperties.getProperty("RELEASE_STORE_FILE")
            if (storeFilePath != null) {
                storeFile = file(storeFilePath)
                storePassword = localProperties.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = localProperties.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = localProperties.getProperty("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "SEARCH360_URL", "\"$search360Url\"")
            buildConfigField("String", "SEARCH360_KEY", "\"$search360Key\"")
        }
        release {
            // Published builds only get 360search once it is on a real https server.
            if (search360Url.startsWith("https://")) {
                buildConfigField("String", "SEARCH360_URL", "\"$search360Url\"")
                buildConfigField("String", "SEARCH360_KEY", "\"$search360Key\"")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.lucide.icons.cmp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.webkit)
    implementation(libs.zxing.embedded)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.security.crypto)
    implementation(libs.kyant.backdrop)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}