plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.kodrix.wallpapers"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kodrix.wallpapers"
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
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}