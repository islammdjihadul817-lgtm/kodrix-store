plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.kodrix.qr"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kodrix.qr"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
    }
}

dependencies {
    implementation(libs.views.appcompat)
    implementation(libs.views.material)
    implementation(libs.views.constraintlayout)
    implementation(libs.views.activity)
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}