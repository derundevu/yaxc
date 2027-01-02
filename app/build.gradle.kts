import java.util.zip.ZipFile
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.google.ksp)
}

@CacheableTask
abstract class GenerateInstalledChangelogAssets : DefaultTask() {
    @get:Input
    abstract val versionCode: Property<Int>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val englishNotes: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val russianNotes: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val notes = listOf("en" to englishNotes.get().asFile, "ru" to russianNotes.get().asFile)
            .map { (language, source) ->
                language to source.readText(Charsets.UTF_8).also {
                    if (it.isBlank()) throw GradleException("Installed changelog is empty: $source")
                }
            }
        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        val currentNotes = output.resolve("changelog/${versionCode.get()}")
        currentNotes.mkdirs()
        notes.forEach { (language, content) ->
            currentNotes.resolve("$language.md").writeText(content, Charsets.UTF_8)
        }
    }
}

val appVersionCode = file("versionCode.txt").readText().trim().toInt()
val generateInstalledChangelogAssets by tasks.registering(GenerateInstalledChangelogAssets::class) {
    group = "build"
    description = "Bundles the current build's English and Russian release notes."
    versionCode.set(appVersionCode)
    englishNotes.set(rootProject.layout.projectDirectory.file("metadata/en-US/changelogs/$appVersionCode.txt"))
    russianNotes.set(rootProject.layout.projectDirectory.file("metadata/ru-RU/changelogs/$appVersionCode.txt"))
    outputDirectory.set(layout.buildDirectory.dir("generated/assets/installedChangelog"))
}

val abiTarget: String by project

val targetAbis = abiTarget.split(",").toTypedArray()

val verifyNativeArtifacts by tasks.registering {
    group = "verification"
    description = "Checks that the Go core and helper cover every requested Android ABI."
    val requiredAbis = targetAbis.toList()
    val coreAar = layout.projectDirectory.file("libs/XrayCore.aar").asFile
    val helperDirectory = layout.projectDirectory.dir("src/main/assets/xrayhelpers").asFile
    inputs.files(coreAar, requiredAbis.map { helperDirectory.resolve(it) })
    inputs.property("abiTarget", abiTarget)

    doLast {
        val missing = mutableListOf<String>()
        if (!coreAar.isFile) {
            missing += "libs/XrayCore.aar"
        } else {
            ZipFile(coreAar).use { archive ->
                requiredAbis.forEach { abi ->
                    val library = archive.getEntry("jni/$abi/libgojni.so")
                    if (library == null || library.size == 0L) {
                        missing += "XrayCore.aar: jni/$abi/libgojni.so"
                    }
                }
            }
        }
        requiredAbis.forEach { abi ->
            val helper = helperDirectory.resolve(abi)
            if (!helper.isFile || helper.length() == 0L) {
                missing += "src/main/assets/xrayhelpers/$abi"
            }
        }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "Native artifacts do not cover abiTarget=${requiredAbis.joinToString(",")}:\n" +
                    missing.joinToString("\n") { " - $it" } +
                    "\nRebuild matching native artifacts before packaging. For every ABI, run " +
                    "./buildXrayCore.sh all && ./buildXrayHelper.sh all; " +
                    "for a single ABI, use its native target from docs/DEVELOPMENT.md.",
            )
        }
    }
}

tasks.named("preBuild") {
    dependsOn(verifyNativeArtifacts)
}

android {
    namespace = "io.github.derundevu.yaxc"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.derundevu.yaxc"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = "2.1.0"
        manifestPlaceholders["appLabel"] = "@string/appName"
        testInstrumentationRunner = "io.github.derundevu.yaxc.testing.RegressionTestRunner"
    }

    buildFeatures {
        buildConfig = true
        compose = true
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric requires these JDK internals when running on Java 17+.
        unitTests.all {
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://repo.maven.apache.org/maven2",
            )
            it.jvmArgs(
                "--add-opens=java.base/java.lang=ALL-UNNAMED",
                "--add-opens=java.base/java.util=ALL-UNNAMED",
                "--add-opens=java.base/java.io=ALL-UNNAMED",
                "--add-opens=java.base/java.net=ALL-UNNAMED",
                "--add-opens=java.base/java.security=ALL-UNNAMED",
                "--add-opens=java.base/java.text=ALL-UNNAMED",
                "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
                "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
                "--add-opens=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
            )
        }
    }

    externalNativeBuild {
        ndkVersion = "28.2.13676358"
        ndkBuild {
            path = file("src/main/jni/Android.mk")
        }
    }

    splits {
        abi {
            isEnable = true
            isUniversalApk = targetAbis.size > 1
            reset()
            //noinspection ChromeOsAbiSupport
            include(*targetAbis)
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("KS_FILE_PATH")?.takeIf { it.isNotBlank() }
                ?: "${System.getProperty("user.home")}/.keys/yaxc.jks"
            storeFile = file(ksPath)
            storePassword = System.getenv("KS_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
        }
        create("preview") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".preview"
            matchingFallbacks += listOf("release", "debug")
            manifestPlaceholders["appLabel"] = "yaxc Preview"
        }
        create("regression") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".regression"
            matchingFallbacks += "debug"
        }
    }
    testBuildType = "regression"
}
androidComponents {
    beforeVariants { variant ->
        variant.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable =
            variant.buildType == "debug"
    }
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            generateInstalledChangelogAssets,
            GenerateInstalledChangelogAssets::outputDirectory,
        )
    }
}


kotlin {
    compilerOptions {
        languageVersion = org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_3
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)

    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar", "*.jar"))))
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.blacksquircle.ui.editorkit)
    implementation(libs.blacksquircle.ui.language.json)
    implementation(libs.google.material)
    implementation(libs.kyant.backdrop)
    implementation(libs.topjohnwu.libsu.core)
    implementation(libs.yuriy.budiyev.code.scanner)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(composeBom)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.graphics.path)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    "regressionImplementation"(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
