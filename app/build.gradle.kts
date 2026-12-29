plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.ufeel.heartrate"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ufeel.heartrate"
        minSdk = 30
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    useLibrary("wear-sdk")
}

dependencies {
    implementation(libs.activity)
    implementation(libs.core.splashscreen)
    implementation(libs.health.services)
    implementation(libs.guava)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
