plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.lvyouassistant"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.lvyouassistant"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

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
}

dependencies {
    implementation(libs.activity)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.viewpager)
}
