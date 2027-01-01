import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Written by scripts/create-release-key.sh and never committed.
val keystoreFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystoreFile.exists()) keystoreFile.reader().use(::load)
}
val missingKeystoreProperties =
    listOf("storeFile", "keyAlias", "password").filter { keystoreProperties.getProperty(it).isNullOrBlank() }

android {
    namespace = "com.nil.behisebe"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nil.behisebe"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "3.0.0"
    }

    signingConfigs {
        if (missingKeystoreProperties.isEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("password")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("password")
            }
        }
    }

    buildTypes {
        debug {
            // Installs next to the release app, with data of its own. The name is in src/debug/res.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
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

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

// Without this, Gradle would quietly produce an unsigned APK that no phone accepts.
val checkReleaseSigning by tasks.registering {
    val problem = when {
        !keystoreFile.exists() -> "keystore.properties is missing."
        missingKeystoreProperties.isNotEmpty() ->
            "keystore.properties has no value for ${missingKeystoreProperties.joinToString()}."
        else -> null
    }
    doLast {
        if (problem != null) {
            throw GradleException(
                "Cannot sign the release build: $problem " +
                    "See \"Release builds\" in README.md. Debug builds do not need it."
            )
        }
    }
}
tasks.configureEach {
    when (name) {
        "packageRelease", "packageReleaseBundle" -> dependsOn(checkReleaseSigning)
        // Report the problem before the slowest step rather than after it.
        "minifyReleaseWithR8" -> mustRunAfter(checkReleaseSigning)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
