import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun getGitReleaseNotes(): String {
    return try {
        val tagResult = providers.exec {
            commandLine("git", "describe", "--tags", "--abbrev=0")
            workingDir(rootProject.projectDir)
            isIgnoreExitValue = true
        }
        val lastTag = if (tagResult.result.get().exitValue == 0) {
            tagResult.standardOutput.asText.get().trim()
        } else ""

        val logArgs = if (lastTag.isNotEmpty()) {
            listOf("git", "log", "$lastTag..HEAD", "--pretty=format:- %s")
        } else {
            listOf("git", "log", "-n", "10", "--pretty=format:- %s")
        }

        val logResult = providers.exec {
            commandLine(logArgs)
            workingDir(rootProject.projectDir)
            isIgnoreExitValue = true
        }
        val notes = logResult.standardOutput.asText.get().trim()
        if (logResult.result.get().exitValue == 0 && notes.isNotEmpty()) notes else "Bug fixes and improvements."
    } catch (e: Exception) {
        "Bug fixes and improvements."
    }
}

fun escapeForJsonAndKotlin(text: String): String = text
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")

android {
    namespace = "com.local.recipebook"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.local.recipebook"
        minSdk = 26
        targetSdk = 37
        versionCode = 33
        versionName = "1.161 Shelburne Food Shelf"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val escapedNotes = escapeForJsonAndKotlin(getGitReleaseNotes())
        buildConfigField("String", "RELEASE_NOTES", "\"$escapedNotes\"")
    }

    signingConfigs {
        create("release") {
            val storeFilePath = localProps.getProperty("RELEASE_STORE_FILE")
            if (!storeFilePath.isNullOrBlank()) {
                storeFile = rootProject.file(storeFilePath)
                storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        create("beta") {
            initWith(getByName("release"))
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta"
            resValue("string", "app_name", "ouRecipes Beta")
            signingConfig = signingConfigs.getByName("release")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.compose.material:material-icons-extended")
    val media3Version = "1.11.1"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("com.google.android.gms:play-services-cast-framework:22.0.0")
    implementation("com.alphacephei:vosk-android:0.3.75")
    implementation("net.java.dev.jna:jna:5.17.0@aar")
}

tasks.register("generateVersionJson") {
    group = "release"
    description = "Writes version.json using build.gradle.kts and recent Git commits"

    val vCode = android.defaultConfig.versionCode ?: 1
    val vName = android.defaultConfig.versionName ?: "1.0"
    val escapedNotes = escapeForJsonAndKotlin(getGitReleaseNotes())
    val outputFile = rootProject.file("version.json")

    doLast {
        val json = """
            {
              "versionCode": $vCode,
              "versionName": "$vName",
              "apkUrl": "https://ourecipes.bluemoondesignvt.com/app-release.apk",
              "notes": "$escapedNotes",
              "orgName": "Shelburne Food Shelf",
              "orgUrl": "https://www.shelburnefoodshelf.org"
            }
        """.trimIndent()

        outputFile.writeText(json)
        println("Updated version.json for $vName (code $vCode)")
    }
}