import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    id("androidx.navigation.safeargs.kotlin")
}

android {
    namespace = "com.example.watchbook"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.watchbook"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val localProperties = Properties().apply()
        {
            val localPropertiesFile = rootProject.file("local.properties")
            if (localPropertiesFile.exists())
            {
                localPropertiesFile.inputStream().use {load(it)}
            }
        }
        buildConfigField("String", "TMDB_API_KEY", "\"${localProperties.getProperty("TMDB_API_KEY")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures{
        viewBinding = true
        buildConfig = true
    }



    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    //Later Added Things
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    // Retrofit
    implementation(libs.retrofit) // Check for the latest version
    implementation(libs.converter.gson) // Gson converter for Retrofit
    // OkHttp (Retrofit uses OkHttp for HTTP calls) - often good to include for logging interceptor
    implementation(libs.okhttp) // Check for the latest version
    implementation(libs.logging.interceptor) // For logging API requests/responses (optional but recommended for debugging)
    implementation(libs.coil)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    // Room database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.timber)

    implementation(libs.androidx.paging.runtime)
    
    // YouTube Player
    implementation(libs.core)
}