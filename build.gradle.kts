import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.intellij.platform)
  alias(libs.plugins.ktlint)
}

group = "dev.ideatouchpad"
version = providers.gradleProperty("pluginVersion").getOrElse("0.1.0-SNAPSHOT")

val localIdeaPath =
  providers
    .gradleProperty("ideaLocalPath")
    .orElse(providers.environmentVariable("IDEA_LOCAL_PATH"))

repositories {
  mavenCentral()
  intellijPlatform {
    defaultRepositories()
  }
}

dependencies {
  intellijPlatform {
    val configuredLocalIdeaPath = localIdeaPath.orNull
    if (configuredLocalIdeaPath.isNullOrBlank()) {
      intellijIdea("2026.3.0.1")
    } else {
      local(configuredLocalIdeaPath)
    }
    testFramework(TestFrameworkType.Platform)
  }

  implementation(project(":core"))
  testImplementation(libs.junit.jupiter)
  testRuntimeOnly(libs.junit.platform.launcher)
}

intellijPlatform {
  pluginVerification {
    ides {
      localIdeaPath.orNull?.takeIf { it.isNotBlank() }?.let { local(file(it)) }
    }
  }
}

kotlin {
  jvmToolchain(25)
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_25)
    allWarningsAsErrors.set(true)
  }
}

tasks.test {
  useJUnitPlatform {
    includeEngines("junit-jupiter")
  }
}

tasks.register<Exec>("verifyNativeArtifacts") {
  group = "verification"
  description = "Verify the Windows x64 native DLL architecture and hash."
  commandLine(
    "powershell",
    "-NoProfile",
    "-ExecutionPolicy",
    "Bypass",
    "-File",
    file("scripts/verify-artifacts.ps1").absolutePath,
    "-RequireX64",
  )
}

tasks.register<Exec>("verifyReleaseArtifacts") {
  group = "verification"
  description = "Build the plugin ZIP and verify that native and Kotlin artifacts are present."
  dependsOn("buildPlugin", "verifyNativeArtifacts")
  val distributions = layout.buildDirectory.dir("distributions")
  doFirst {
    val zip =
      distributions
        .get()
        .asFile
        .listFiles()
        ?.filter { it.extension == "zip" }
        ?.maxByOrNull { it.lastModified() }
        ?: error("No plugin ZIP was produced under ${distributions.get().asFile}")
    commandLine(
      "powershell",
      "-NoProfile",
      "-ExecutionPolicy",
      "Bypass",
      "-File",
      file("scripts/verify-artifacts.ps1").absolutePath,
      "-RequireX64",
      "-PluginZip",
      zip.absolutePath,
    )
  }
}

ktlint {
  version.set("1.7.1")
}
