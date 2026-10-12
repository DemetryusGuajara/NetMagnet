plugins {
  alias(libs.plugins.android.application)
}

android {
  namespace = "com.netmagnet.template"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.netmagnet.template"
    minSdk = 24
    targetSdk = 34
    versionCode = 1
    versionName = "1.0"
  }

  // This module is only used to produce the "template APK" that the generator
  // app patches at runtime (package name, label, icon, config) and re-signs.
  // Keep it dependency-free and small.
  buildTypes {
    release {
      isMinifyEnabled = false
    }
    debug {
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
}
