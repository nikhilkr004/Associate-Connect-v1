plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.google.gms.google.services)
    id("kotlin-parcelize")
}

android {
    namespace = "com.example.associateconnect"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.associateconnect"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Add these for size optimization
        multiDexEnabled = true
        resConfigs("en", "hi") // Keep only English and Hindi
    }

    buildTypes {
        release {
            isMinifyEnabled = true // ✅ Change to true
            isShrinkResources = true // ✅ Add this
            isCrunchPngs = true // ✅ Add this
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            isShrinkResources = false

        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        dataBinding = true
        viewBinding = true
    }


    // ✅ Add packaging options to exclude unnecessary files
    packaging {
        resources {
            excludes += setOf(
                "META-INF/*.version",
                "META-INF/proguard/*",
                "META-INF/*.kotlin_module",
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md"
            )
        }
    }
}

dependencies {
    // Android Core (Keep these)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)

    // Firebase (Optimized - remove duplicates)
    // Firebase Core
    implementation(platform("com.google.firebase:firebase-bom:32.7.0")) // ✅ Update to latest
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")
    // FCM Dependencies
    implementation ("com.google.firebase:firebase-messaging:23.2.")

    // ✅ Agora - Optimized for Video + Audio
    implementation("io.agora.rtc:full-sdk:4.6.0") {
        exclude(group = "com.squareup.okhttp3", module = "okhttp")
        exclude(group = "com.squareup.okio", module = "okio")
        exclude(group = "com.google.code.gson", module = "gson")
    }

    // ✅ MultiDex for older devices
    implementation("androidx.multidex:multidex:2.0.1")

    // ✅ WorkManager for background tasks (Keep this)
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // ✅ UI Libraries (Keep these but check if all are used)
    implementation("com.intuit.sdp:sdp-android:1.1.1")
    implementation("de.hdodenhof:circleimageview:3.1.0")
    implementation("com.google.android.flexbox:flexbox:3.0.0")
    implementation("com.github.qamarelsafadi:CurvedBottomNavigation:0.1.3")

    implementation("com.github.bumptech.glide:glide:5.0.4")
    // ✅ Lottie Animation (Keep if heavily used, else remove)
    implementation("com.airbnb.android:lottie:6.1.0")

    // ✅ GSON (Keep if needed for serialization)
    implementation("com.google.code.gson:gson:2.10.1") // ✅ Update to latest

    // Testing (Keep these)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // AndroidX Core (NOTIFICATION KE LIYE IMPORTANT)
    implementation ("androidx.core:core-ktx:1.12.0")

    // AndroidX WorkManager (Background tasks ke liye)
    implementation ("androidx.work:work-runtime-ktx:2.8.1")

}