plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.androidx.baselineprofile)
}

composeCompiler {
    val composeMetricsDir = layout.buildDirectory.dir("compose_metrics")
    metricsDestination = composeMetricsDir
    reportsDestination = composeMetricsDir
}

val releaseKeystorePath = providers.environmentVariable("GROSCHEN_KEYSTORE_PATH").orNull
val releaseStorePassword = providers.environmentVariable("GROSCHEN_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("GROSCHEN_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("GROSCHEN_KEY_PASSWORD").orNull

android {
    namespace = "com.azimulkabir.actua"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.cmasterzinart.groschen"
        minSdk = 28
        targetSdk = 37
        versionCode = 10
        versionName = "0.8.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            releaseKeystorePath?.let { storeFile = file(it) }
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    }

    // Keep dependency metadata out of release signing blocks.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildTypes {
        // Installs next to a release build instead of over it.
        debug {
            applicationIdSuffix = ".debug"
        }
        create("instrumented") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".test"
            matchingFallbacks += listOf("debug")
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = true
                keepRules {
                    files.add(file("proguard-rules.pro"))
                }
            }
        }
    }
    testBuildType = "instrumented"
    // AGP built-in Kotlin inherits this target, keeping Java and Kotlin bytecode aligned.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Ship only the locales Actua translates (see docs/LOCALIZATION.md); dependency-library
    // locales for other languages would otherwise appear in the system picker without app strings.
    androidResources {
        localeFilters += listOf("en", "en-rCA", "pt-rBR", "es", "fr", "de", "it", "ja", "ru", "zh-rCN")
    }
    bundle {
        language {
            enableSplit = false
        }
    }
    // Robolectric screenshots (GroschenScreenshots) need the merged resources on the JVM.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

// `-Pcapturas` records the JVM screenshots into docs/superpowers/captures; without it they only render.
tasks.withType<Test>().configureEach {
    systemProperty("roborazzi.test.record", providers.gradleProperty("capturas").isPresent.toString())
    systemProperty("groschen.captures.dir", rootProject.file("docs/superpowers/captures/revisao-design").absolutePath)
}

// The benchmark build is installed next to the real app, never over it: same application ID and signing
// would either fail to install or need an uninstall that deletes the real app's data. :macrobenchmark
// targets this ID (see its DemoBudgetJourneys.kt).
androidComponents {
    onVariants(selector().withBuildType("benchmarkRelease")) { variant ->
        variant.applicationId.set("io.github.cmasterzinart.groschen.benchmark")
    }
}

// Launcher shortcuts must name the package they open, which differs per build type (.debug, .test,
// .benchmark), and Android reads that attribute literally (no @string references). The build writes
// res/xml/shortcuts.xml from src/main/shortcuts/shortcuts.xml with each variant's final application ID.
abstract class GenerateShortcutsTask : DefaultTask() {
    @get:Input abstract val applicationId: Property<String>
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val template: RegularFileProperty
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val text = template.get().asFile.readText()
        check("\${applicationId}" in text) { "shortcuts.xml template has no \${applicationId} placeholder" }
        val out = outputDir.get().asFile.resolve("xml")
        out.deleteRecursively()
        out.mkdirs()
        out.resolve("shortcuts.xml").writeText(text.replace("\${applicationId}", applicationId.get()))
    }
}

androidComponents {
    onVariants { variant ->
        val generateShortcuts = tasks.register<GenerateShortcutsTask>("generateShortcuts${variant.name.replaceFirstChar { it.uppercase() }}") {
            applicationId.set(variant.applicationId)
            template.set(layout.projectDirectory.file("src/main/shortcuts/shortcuts.xml"))
        }
        variant.sources.res?.addGeneratedSourceDirectory(generateShortcuts, GenerateShortcutsTask::outputDir)
    }
}

baselineProfile {
    // Skip regenerating the profile on every build; run `:app:generateBaselineProfile`
    // manually (on a connected device/emulator) when app flows change meaningfully.
    automaticGenerationDuringBuild = false
}

dependencies {
    baselineProfile(project(":baselineprofile"))
    implementation(libs.androidx.profileinstaller)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.location.button.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime)
    implementation(libs.pdfbox.android)
    // WebDAV backups need PROPFIND, MKCOL and MOVE, which HttpURLConnection rejects.
    implementation(libs.okhttp)
    implementation(libs.re2j)
    // On-device receipt text recognition (bundled models for Latin, Chinese, Japanese, Korean and Devanagari
    // scripts; nothing is sent anywhere).
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.text.recognition.chinese)
    implementation(libs.mlkit.text.recognition.devanagari)
    implementation(libs.mlkit.text.recognition.japanese)
    implementation(libs.mlkit.text.recognition.korean)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    // Real org.json impl for JVM unit tests — the Android stub jar throws on use.
    testImplementation("org.json:json:20240303")
    // JVM screenshots of the main screens (test only; never in the app).
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.82.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.82.0")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.okhttp.mockwebserver)
    add("instrumentedImplementation", libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
