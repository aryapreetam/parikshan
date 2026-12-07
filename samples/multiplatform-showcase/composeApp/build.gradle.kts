@file:OptIn(ExperimentalWasmDsl::class)

import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.multiplatform)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.compose)
  alias(libs.plugins.android.library)
  id("io.github.aryapreetam.parikshan")
  id("io.github.aryapreetam.luta") version "0.0.2" apply false
}

if (providers.gradleProperty("enableLuta").orNull == "true") {
  apply(plugin = "io.github.aryapreetam.luta")
}

group = "sample.app"

kotlin {
  jvmToolchain(17)

  val cmpProfile = providers.gradleProperty("cmpProfile").orNull ?: "1.10"
  val androidCompileSdk = when (cmpProfile) {
    "1.10" -> 35
    "1.11" -> 36
    "1.12" -> 37
    else -> 35
  }

  androidLibrary {
    namespace = "sample.app.shared"
    if (cmpProfile == "1.13") {
      compileSdk {
        version = release(37) {
          minorApiLevel = 1
        }
      }
    } else {
      compileSdk = androidCompileSdk
    }
    minSdk = 26
    withHostTest {}
    androidResources {
      enable = true
    }
  }
  jvm()
  wasmJs {
    browser()
    binaries.executable()
  }
  listOf(
    iosArm64(),
    iosSimulatorArm64()
  ).plus(
    if (cmpProfile == "1.10") listOf(iosX64()) else emptyList()
  ).forEach {
    it.binaries.framework {
      baseName = "ComposeApp"
      isStatic = true
    }
  }


  sourceSets {
    commonMain.dependencies {
      implementation(compose.runtime)
      implementation(compose.ui)
      implementation(compose.foundation)
      implementation(compose.material3)
      implementation(compose.components.resources)
    }

    commonTest.dependencies {
      implementation(libs.kotlin.test)
      @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
      implementation(compose.uiTest)
    }

    androidMain.dependencies {
      implementation(libs.androidx.activityCompose)
    }

    jvmMain.dependencies {
      implementation(compose.desktop.currentOs)
    }

    wasmJsMain.dependencies {
    }

  }
}

compose.desktop {
  application {
    mainClass = "MainKt"

    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = findProperty("libArtifactId")?.toString()?.let { "sample-$it" } ?: "sample"
      packageVersion = "1.0.0"
    }
  }
}

tasks.withType<Test>().configureEach {
  filter.isFailOnNoMatchingTests = false
  if (name.endsWith("UnitTest")) {
    exclude("**/*UITest*")
  }
}

// iOS E2E orchestration is handled by the Parikshan Gradle plugin (e2eIosTest task).
// The plugin builds via xcodebuild, installs on the simulator, launches the app,
// waits for the in-app HTTP server, then runs JVM tests with parikshan.target=ios.
