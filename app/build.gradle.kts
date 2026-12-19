plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.roborazzi)
}

android {
  namespace = "com.bilhaqtech.win11launcher"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.bilhaqtech.win11launcher"
    minSdk = 24
    targetSdk = 36
    // versionCode = major * 10000 + minor * 100 + patch, so every release installs over the last
    versionCode = 10404
    versionName = "1.4.4"
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      // R8 + resource shrinking keep the release APK small
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Without an upload keystore (personal sideload builds) sign with the debug key instead
      val releaseKey = signingConfigs.getByName("release").storeFile
      signingConfig = signingConfigs.getByName(if (releaseKey?.exists() == true) "release" else "debugConfig")
    }
    debug {
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
    // The shell service Shizuku runs for the desktop (IShellService)
    aidl = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      // Show why a test failed in the CI log, not only in the HTML report
      all { test ->
        test.testLogging {
          events("failed")
          exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
          showCauses = true
          showStackTraces = true
        }
      }
    }
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.webkit)
  implementation(libs.play.services.auth)
  implementation(libs.kotlinx.coroutines.android)
  // SMB 2/3 client for network shares in File Explorer
  implementation(libs.smbj)
  // Shizuku: shell (ADB) level access without root, for force stop, freeform setup and more
  implementation(libs.shizuku.api)
  implementation(libs.shizuku.provider)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.junit)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
