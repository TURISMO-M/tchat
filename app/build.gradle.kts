import java.io.File
import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val debugKeystoreB64 =
    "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" +
        "2nHKM0vpbAICCAA="

val localDebugKeystore = file("tchat-debug.p12")
val resolvedDebugKeystore: File = if (localDebugKeystore.exists()) {
    localDebugKeystore
} else {
    layout.buildDirectory.file("generated-keystore/tchat-debug.p12").get().asFile.apply {
        parentFile.mkdirs()
        if (!exists()) {
            writeBytes(Base64.getDecoder().decode(debugKeystoreB64))
        }
    }
}

android {
    namespace = "com.turismo.tchat"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.retatox.rtoolz"
        minSdk = 24
        targetSdk = 35
        versionCode = 135
        versionName = "1.35.0"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = resolvedDebugKeystore
            storeType = "PKCS12"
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
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.google.zxing:core:3.5.3")

    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.android.gms:play-services-auth:21.3.0")
}
