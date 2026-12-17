import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.retrofix)
}

android {
    compileSdk = 37
    namespace = "uk.nktnet.webviewkiosk"

    defaultConfig {
        applicationId = "br.com.viktus.telas.kiosk" // Viktus Telas fork: own package, so it never collides with the F-Droid build
        minSdk = 21
        targetSdk = 37
        versionCode = 144
        versionName = "0.26.19-viktus.12"
        buildConfigField("int", "MIN_SDK_VERSION", "$minSdk")
    }

    // Viktus Telas: two distributions of the same app.
    //  kiosk = the APK on the stores' TVs (br.com.viktus.telas.kiosk), unchanged, updates itself via window.ViktusTelas.
    //  store = the Google Play build (br.com.viktus.telas): Play updates it, so no self-update and none of the
    //          permissions the Telas player does not use (src/store/AndroidManifest.xml removes them).
    flavorDimensions += "dist"
    productFlavors {
        create("kiosk") {
            dimension = "dist"
            isDefault = true
            buildConfigField("boolean", "SELF_UPDATE", "true")
        }
        create("store") {
            dimension = "dist"
            applicationId = "br.com.viktus.telas"
            versionNameSuffix = "-loja"
            versionCode = 145 // own sequence: each Play upload needs a higher code, independent of the stick APK
            minSdk = 24 // Play Automatic Protection requires 24+; Telas sticks and TVs are Android 9+
            buildConfigField("int", "MIN_SDK_VERSION", "24")
            buildConfigField("boolean", "SELF_UPDATE", "false")
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    dependenciesInfo {
        // https://gitlab.com/fdroid/fdroiddata/-/issues/3330
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        // https://izzyondroid.org/docs/reproducibleBuilds/DebugFailedRBs/#native-library-stripping
        jniLibs.keepDebugSymbols.add("**/*.so")

        resources {
            excludes += listOf(
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties"
            )
        }
    }

    signingConfigs {
        create("release") {
            val keystore = file("keystore.jks")
            if (keystore.exists()) {
                storeFile = keystore
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
        // Play upload key (Play App Signing holds the app key). Lives in the vault, never in the repo:
        // UPLOAD_STORE_FILE / UPLOAD_STORE_PASSWORD / UPLOAD_KEY_ALIAS / UPLOAD_KEY_PASSWORD.
        create("upload") {
            System.getenv("UPLOAD_STORE_FILE")?.let { path ->
                storeFile = file(path)
                storePassword = System.getenv("UPLOAD_STORE_PASSWORD")
                keyAlias = System.getenv("UPLOAD_KEY_ALIAS")
                keyPassword = System.getenv("UPLOAD_KEY_PASSWORD")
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
            if (file("keystore.jks").exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

androidComponents {
    // The store build is signed with the Play upload key, never with the stick keystore.
    onVariants(selector().withFlavor("dist" to "store").withBuildType("release")) { variant ->
        // Always the upload config: without UPLOAD_* the build fails instead of falling back to app/keystore.jks.
        variant.signingConfig.setConfig(android.signingConfigs.getByName("upload"))
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.hivemq.mqtt.client)
    implementation(platform(libs.hivemq.mqtt.client.websocket))
    implementation(libs.connector)
    retrofix(libs.android.retrostreams)
    retrofix(libs.android.retrofuture)
    implementation(libs.dhizuku.api)
    implementation(libs.hiddenapibypass)
    implementation(libs.reorderable)
    debugImplementation(libs.androidx.ui.tooling)
}
