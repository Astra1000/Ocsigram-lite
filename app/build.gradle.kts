import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "org.ocsigram.lite"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.ocsigram.lite"
        minSdk = 34
        targetSdk = 36
        versionCode = libs.versions.appVersionCode.get().toInt()
        versionName = libs.versions.appVersionName.get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    val releasePropertiesFile = rootProject.file("config/release.properties")
    if (releasePropertiesFile.exists()) {
        val releaseProperties = Properties().apply {
            releasePropertiesFile.inputStream().use(::load)
        }
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(releaseProperties.getProperty("storeFile"))
                storePassword = releaseProperties.getProperty("storePassword")
                keyAlias = releaseProperties.getProperty("keyAlias")
                keyPassword = releaseProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta"
            isDebuggable = true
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
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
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
