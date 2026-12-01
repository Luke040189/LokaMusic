plugins {

    id("com.android.application")

    id("org.jetbrains.kotlin.android")

}


android {

    namespace = "com.lokamusic.player"

    compileSdk = 34


    defaultConfig {

        applicationId = "com.lokamusic.player"

        minSdk = 24

        targetSdk = 34

        versionCode = 1

        versionName = "1.0.0"


        vectorDrawables {

            useSupportLibrary = true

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

        }

        debug {

            applicationIdSuffix = ".debug"

        }

    }


    compileOptions {

        sourceCompatibility = JavaVersion.VERSION_17

        targetCompatibility = JavaVersion.VERSION_17

        isCoreLibraryDesugaringEnabled = true

    }


    kotlinOptions {

        jvmTarget = "17"

    }


    buildFeatures {

        compose = true

    }


    composeOptions {

        kotlinCompilerExtensionVersion = "1.5.14"

    }


    packaging {

        resources {

            excludes += "/META-INF/{AL2.0,LGPL2.1}"

        }

    }

}


dependencies {

    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")

    implementation(composeBom)


    implementation("androidx.core:core-ktx:1.13.1")

    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")

    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")

    implementation("androidx.activity:activity-compose:1.9.0")


    implementation("androidx.compose.ui:ui")

    implementation("androidx.compose.ui:ui-graphics")

    implementation("androidx.compose.ui:ui-tooling-preview")

    implementation("androidx.compose.material3:material3")

    implementation("androidx.compose.material:material-icons-extended")


    // Media3 (ExoPlayer + MediaSessionService + FFmpeg multi-format lossless decoder)

    val media3Version = "1.3.1"

    implementation("androidx.media3:media3-exoplayer:$media3Version")

    implementation("androidx.media3:media3-extractor:$media3Version")

    implementation("androidx.media3:media3-session:$media3Version")

    implementation("androidx.media3:media3-common:$media3Version")

    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.3.1+2")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")


    // DocumentFile for SAF folder & .lrc lyrics picking

    implementation("androidx.documentfile:documentfile:1.0.1")


    // Album art loading

    implementation("io.coil-kt:coil-compose:2.6.0")


    // Coroutines & ListenableFuture bridge for MediaController

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    implementation("com.google.guava:guava:32.1.3-android")


    debugImplementation("androidx.compose.ui:ui-tooling")

