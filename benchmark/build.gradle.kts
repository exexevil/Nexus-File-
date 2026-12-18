plugins {
  alias(libs.plugins.android.test)
}

android {
  namespace = "com.example.benchmark"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    minSdk = 28
    targetSdk = 37
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }

  targetProjectPath = ":app"
  experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
  implementation(libs.androidx.benchmark.macro.junit4)
  implementation(libs.androidx.junit)
  implementation(libs.androidx.runner)
  implementation(libs.androidx.uiautomator)
}
