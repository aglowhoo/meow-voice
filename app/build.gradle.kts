import java.util.Properties

// release版の署名。鍵とパスワードはプロジェクトの外（ホームの .meowvoice-signing）に置き、
// tools/make-release-key.ps1 で作る。ない間は署名なしのAPKになる
val releaseSigning = File(System.getProperty("user.home"), ".meowvoice-signing/signing.properties")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.meowvoice.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.meowvoice.app"
        minSdk = 33
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (releaseSigning.isFile) {
            create("release") {
                val p = Properties().apply { releaseSigning.inputStream().use(::load) }
                storeFile = File(releaseSigning.parentFile, p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // 開発版は別のアプリにして、署名の違う release 版とぶつからないようにする
            applicationIdSuffix = ".debug"
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") } // x86_64 はエミュレーター用
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            optimization {
                enable = true
                keepRules {
                    files.add(file("proguard-rules.pro"))
                }
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
