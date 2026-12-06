import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

plugins {
    id("com.android.application")
    id("kotlin-parcelize")
    alias(libs.plugins.compose.compiler)
}

// Coverage reports are opt-in, see the debug build type.
val coverageEnabled = providers.gradleProperty("coverage").isPresent

// The libchewing commit this build ships, which pins its dictionary data too. Installs compare
// it with what they last copied, so new dictionaries reach them without a version bump.
val chewingRevision: String = providers.exec {
    isIgnoreExitValue = true
    commandLine("git", "-C", "${rootDir}/app/src/main/cpp/libs/libchewing", "rev-parse", "HEAD")
}.standardOutput.asText.map { it.trim() }.getOrElse("").ifEmpty { "unknown" }

android {
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    namespace = "org.ghostsinthelab.apps.guilelessbopomofo"

    androidResources {
        generateLocaleConfig = true
    }

    defaultConfig {
        applicationId = "org.ghostsinthelab.apps.guilelessbopomofo"
        minSdk = 23
        targetSdk = 37
        versionCode = 231
        versionName = "5.3.3"

        buildConfigField("String", "CHEWING_REVISION", "\"$chewingRevision\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        externalNativeBuild {
            cmake {
                // Suppress warnings from libchewing (third-party submodule)
                cFlags("-Wno-unused-function", "-Wno-unused-but-set-variable")
            }
        }
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    buildTypes {
        release {
            // Enables code-related app optimization.
            isMinifyEnabled = true

            // Enables resource shrinking.
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"
            )
            ndk {
                debugSymbolLevel = "FULL"
            }
        }
        debug {
            isMinifyEnabled = false

            // Coverage reports, from createDebugUnitTestCoverageReport and
            // createDebugCoverageReport, only with -Pcoverage: it instruments the debug APK,
            // which is published with each release and should not carry JaCoCo.
            enableUnitTestCoverage = coverageEnabled
            enableAndroidTestCoverage = coverageEnabled
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.24.0+"
        }
    }

    testOptions {
        unitTests {
            // Robolectric needs the merged resources to render the settings screens on the JVM.
            isIncludeAndroidResources = true
            all {
                // Robolectric loads the app's classes in its own class loader, which JaCoCo
                // only counts with these; there is no JaCoCo without -Pcoverage.
                it.extensions.findByType(JacocoTaskExtension::class)?.apply {
                    isIncludeNoLocationClasses = true
                    excludes = listOf("jdk.internal.*")
                }
            }
        }
    }

    compileOptions {
        targetCompatibility = JavaVersion.VERSION_17
        sourceCompatibility = JavaVersion.VERSION_17
    }

    ndkVersion = "29.0.14206865"
    compileSdkMinor = 0
}

base {
    archivesName = "${android.defaultConfig.applicationId}_v${android.defaultConfig.versionName}"
}

// The APK task owns its whole output directory, so Gradle clears out older APKs, but the task
// writing the final App Bundle (sign<Variant>Bundle) owns only its one .aab. With the version
// in the file name, bundles of earlier versions would pile up, so remove them before a new one.
tasks.matching { it.name.matches(Regex("sign\\w+Bundle")) }.configureEach {
    val variant = name.removePrefix("sign").removeSuffix("Bundle").replaceFirstChar { it.lowercase() }
    val bundleDir = layout.buildDirectory.dir("outputs/bundle/$variant")
    doFirst {
        bundleDir.get().asFile.listFiles { file -> file.extension == "aab" }?.forEach { it.delete() }
    }
}

val chewingLibraryPath: String = "${rootDir}/app/src/main/cpp/libs/libchewing"
val chewingDataFiles = listOf(
    "static_dict.bin", "static_words.bin", "static_lm.bin", "swkb.dat", "symbols.dat"
)
// What libchewing 0.13 and earlier read, and the rare_dict.bin that 0.14 has since dropped. Git
// ignores them, so a checkout that built those still has them in the assets, and they would go
// into every APK unread.
val obsoleteChewingDataFiles = listOf("tsi.dat", "word.dat", "rare_dict.bin")
val chewingAssetsPath: String = "${rootDir}/app/src/main/assets"

// Running a missing program throws rather than failing with an exit value.
val rustupAvailable = runCatching {
    providers.exec {
        isIgnoreExitValue = true
        commandLine("rustup", "-V")
    }.result.get().exitValue == 0
}.getOrDefault(false)

tasks.register<Exec>("prepareChewing") {
    workingDir(chewingLibraryPath)
    // This is just for task 'buildChewingData', other definitions are in cpp/CMakeLists.txt
    commandLine(
        "cmake", "-B", "build/", "-DBUILD_INFO=false", "-DBUILD_TESTING=false", "-DWITH_SQLITE3=false", "-DCMAKE_BUILD_TYPE=Release"
    )
}

// libchewing-data's CMake rules rebuild the dictionaries when their sources change, but not when
// chewing-cli does, so after a libchewing update they could stay in the old format, which the new
// libchewing reads as empty. Whenever the libchewing commit changes, they are built afresh.
val chewingDataBuildPath = "$chewingLibraryPath/build/data"
val chewingDataRevisionStamp = "$chewingDataBuildPath/.chewing-revision"

tasks.register<Delete>("deleteStaleChewingData") {
    val stamp = file(chewingDataRevisionStamp)
    val revision = chewingRevision
    onlyIf { !stamp.exists() || stamp.readText() != revision }
    delete(fileTree(chewingDataBuildPath) { include("dict/*/*.bin", "dict/*/*.dat", "misc/*.dat") })
}

tasks.register<Exec>("buildChewingData") {
    dependsOn("prepareChewing", "deleteStaleChewingData")
    workingDir("$chewingLibraryPath/build")
    commandLine("make", "dict_chewing_v4", "misc")
    val stamp = file(chewingDataRevisionStamp)
    val revision = chewingRevision
    doLast { stamp.writeText(revision) }
}

tasks.register<Delete>("deleteObsoleteChewingDataFiles") {
    delete(obsoleteChewingDataFiles.map { "$chewingAssetsPath/$it" })
}

tasks.register<Copy>("copyChewingDataFiles") {
    dependsOn("buildChewingData", "deleteObsoleteChewingDataFiles")
    from("$chewingLibraryPath/build/data/dict/chewing_v4") {
        include("static_dict.bin")
        include("static_words.bin")
        include("static_lm.bin")
    }
    from("$chewingLibraryPath/build/data/misc") {
        include("swkb.dat")
        include("symbols.dat")
    }
    from("$chewingLibraryPath/data/dict/chewing") {
        include("word.csv")
    }
    into(chewingAssetsPath)
}

// The toolchain and targets app/rust-toolchain.toml pins. They are passed to rustup by name
// because a bare `rustup toolchain install` reads the file only from rustup 1.28 on, and
// Debian's rustup, which the F-Droid build server uses, is 1.27.
val rustToolchainFile = file("rust-toolchain.toml")
val rustToolchainChannel: String =
    Regex("""(?m)^\s*channel\s*=\s*"([^"]+)"""").find(rustToolchainFile.readText())?.groupValues?.get(1)
        ?: throw GradleException("No channel found in $rustToolchainFile")
val rustToolchainTargets: List<String> =
    Regex("""(?ms)^\s*targets\s*=\s*\[(.*?)]""").find(rustToolchainFile.readText())?.groupValues?.get(1)
        ?.let { list -> Regex(""""([^"]+)"""").findAll(list).map { it.groupValues[1] }.toList() }
        .orEmpty()

// Installs the pinned Rust toolchain with its Android targets; does nothing when they are
// already there. Installing rustup itself is left to the developer.
tasks.register<Exec>("installSpecifiedRustToolchain") {
    workingDir(projectDir)
    commandLine(
        listOf("rustup", "toolchain", "install", "--no-self-update", rustToolchainChannel) +
            rustToolchainTargets.flatMap { listOf("--target", it) }
    )
    doFirst {
        if (!rustupAvailable) {
            throw GradleException(
                "rustup is required to build libchewing but was not found on the PATH. " +
                    "Install it from https://rustup.rs/ and run the build again."
            )
        }
    }
}

tasks.preBuild {
    dependsOn(
        "installSpecifiedRustToolchain", "copyChewingDataFiles"
    )
}

tasks.register<Delete>("cleanChewingDataFiles") {
    delete((chewingDataFiles + obsoleteChewingDataFiles).map { "$chewingAssetsPath/$it" })
}

tasks.register<Exec>("execMakeClean") {
    onlyIf { file("$chewingLibraryPath/build/Makefile").exists() }
    workingDir("$chewingLibraryPath/build")
    commandLine("make", "clean")
    isIgnoreExitValue = true
}

tasks.register<Delete>("deleteChewingBuildDirectory") {
    onlyIf { file("$chewingLibraryPath/build/Makefile").exists() }
    delete("$chewingLibraryPath/build")
}

tasks.register<Delete>("deleteAppDotCxxDirectory") {
    delete("$rootDir/app/.cxx")
}

tasks.clean {
    dependsOn(
        "cleanChewingDataFiles", "execMakeClean", "deleteChewingBuildDirectory", "deleteAppDotCxxDirectory"
    )
}

tasks.register("bumpPatchVersion") {
    description = "Increment versionCode and versionName patch level"
    doLast {
        val buildFile = file("build.gradle.kts")
        var content = buildFile.readText()

        val versionCodeRegex = Regex("""versionCode\s*=\s*(\d+)""")
        val versionNameRegex = Regex("""versionName\s*=\s*"(\d+)\.(\d+)\.(\d+)"""")

        val codeMatch = versionCodeRegex.find(content)
            ?: throw GradleException("versionCode not found")
        val nameMatch = versionNameRegex.find(content)
            ?: throw GradleException("versionName not found")

        val oldCode = codeMatch.groupValues[1].toInt()
        val major = nameMatch.groupValues[1]
        val minor = nameMatch.groupValues[2]
        val oldPatch = nameMatch.groupValues[3].toInt()

        val newCode = oldCode + 1
        val newPatch = oldPatch + 1
        val newVersionName = "$major.$minor.$newPatch"

        content = content
            .replace(codeMatch.value, "versionCode = $newCode")
            .replace(nameMatch.value, """versionName = "$newVersionName"""")

        buildFile.writeText(content)
        println("Version bumped: $oldCode -> $newCode, ${nameMatch.groupValues[1]}.${nameMatch.groupValues[2]}.$oldPatch -> $newVersionName")
    }
}

dependencies {
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.core)
    androidTestImplementation(libs.androidx.rules)
    androidTestImplementation(libs.androidx.runner)
    androidTestImplementation(libs.androidx.uiautomator)
    androidTestImplementation(libs.ext.junit)
    debugImplementation(libs.compose.ui.test.manifest)
    debugImplementation(libs.leakcanary.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.core)
    // ui-test-junit4 brings Espresso 3.5, which Robolectric's newer SDKs break.
    testImplementation(libs.espresso.core)
    testImplementation(libs.ext.junit)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
