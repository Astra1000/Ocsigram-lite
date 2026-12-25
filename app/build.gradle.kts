import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

if (file("google-services.json").exists()) {
    pluginManager.apply("com.google.gms.google-services")
} else {
    logger.warn("OcsiGram: analytics отключена — app/google-services.json не найден.")
}

android {
    namespace = "org.ocsigram.lite"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    val tdlibPropertiesFile = listOf(
        rootProject.file("config/tdlib.properties"),
        rootProject.file("config/tdlib.properties.example"),
    ).firstOrNull { it.exists() } ?: rootProject.file("config/tdlib.properties.example")
    val tdlibProperties = Properties().apply {
        tdlibPropertiesFile.inputStream().use(::load)
    }
    val tdlibApiId = tdlibProperties.getProperty("api_id", "0").toIntOrNull() ?: 0
    val tdlibApiHash = tdlibProperties.getProperty("api_hash", "").trim()
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")

    if (tdlibApiId == 0) {
        logger.warn("OcsiGram: api_id TDLib равен 0; авторизация TDLib не будет работать.")
    }

    defaultConfig {
        applicationId = "org.ocsigram.lite"
        minSdk = 34
        targetSdk = 36
        versionCode = libs.versions.appVersionCode.get().toInt()
        versionName = libs.versions.appVersionName.get()
        buildConfigField("int", "TDLIB_API_ID", tdlibApiId.toString())
        buildConfigField("String", "TDLIB_API_HASH", "\"$tdlibApiHash\"")
        buildConfigField("boolean", "ANALYTICS_DEFAULT_ENABLED", "true")

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    val releasePropertiesFile = rootProject.file("config/release.properties")
    if (releasePropertiesFile.exists()) {
        val releaseProperties = Properties().apply {
            releasePropertiesFile.inputStream().use(::load)
        }
        val storeFile = releaseProperties.getProperty("storeFile")?.trim().orEmpty()
        val storePassword = releaseProperties.getProperty("storePassword")?.trim().orEmpty()
        val keyAlias = releaseProperties.getProperty("keyAlias")?.trim().orEmpty()
        val keyPassword = releaseProperties.getProperty("keyPassword")?.trim().orEmpty()
        if (storeFile.isNotEmpty() && storePassword.isNotEmpty() &&
            keyAlias.isNotEmpty() && keyPassword.isNotEmpty()
        ) {
            signingConfigs {
                create("release") {
                    this.storeFile = rootProject.file(storeFile)
                    this.storePassword = storePassword
                    this.keyAlias = keyAlias
                    this.keyPassword = keyPassword
                }
            }
        } else {
            logger.warn(
                "OcsiGram: release-подпись пропущена — " +
                    "config/release.properties должен содержать storeFile, storePassword, keyAlias и keyPassword.",
            )
        }
    } else {
        logger.warn(
            "OcsiGram: release-подпись пропущена — config/release.properties не найден.",
        )
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta"
            resValue("string", "app_name", "OcsiGram Beta")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (signingConfigs.findByName("release") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.ui.tooling.preview)

    testImplementation(libs.junit)
}

tasks.register("verifyTdLibAbis") {
    val jniDir = file("src/main/jniLibs")
    doLast {
        listOf("arm64-v8a", "x86_64").forEach { abi ->
            val library = jniDir.resolve("$abi/libtdjni.so")
            if (!library.exists()) {
                logger.warn(
                    "OcsiGram: native TDLib library is missing for ABI '$abi'. " +
                        "Place app/src/main/jniLibs/$abi/libtdjni.so before releasing.",
                )
            }
        }
    }
}

tasks.matching { it.name.startsWith("pre") }.configureEach {
    dependsOn("verifyTdLibAbis")
}
