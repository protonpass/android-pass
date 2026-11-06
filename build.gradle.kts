import com.adarshr.gradle.testlogger.TestLoggerExtension
import com.adarshr.gradle.testlogger.theme.ThemeType
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import com.android.build.gradle.BaseExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinBasePlugin
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/*
 * Copyright (c) 2022-2026 Proton Technologies AG
 * This file is part of Proton Technologies AG and Proton Mail.
 *
 * Proton Mail is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Mail is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Mail. If not, see <https://www.gnu.org/licenses/>.
 */

plugins {
    alias(libs.plugins.gradlePlugin.proton.detekt)
    alias(libs.plugins.gradlePlugin.dependency.analysis)
    alias(libs.plugins.gradlePlugin.doctor)
    alias(libs.plugins.gradlePlugin.fulladle)
    alias(libs.plugins.gradlePlugin.android.baselineprofile) apply false
    alias(libs.plugins.gradlePlugin.android.benchmark) apply false
    alias(libs.plugins.gradlePlugin.application) apply false
    alias(libs.plugins.gradlePlugin.compose.compiler) apply false
    alias(libs.plugins.gradlePlugin.dependency.guard) apply false
    alias(libs.plugins.gradlePlugin.library) apply false
    alias(libs.plugins.gradlePlugin.test) apply false
    alias(libs.plugins.gradlePlugin.ksp) apply false
    alias(libs.plugins.gradlePlugin.kotlin.jvm) apply false
    alias(libs.plugins.gradlePlugin.kotlin.serialization) apply false
    alias(libs.plugins.gradlePlugin.hilt) apply false
    alias(libs.plugins.gradlePlugin.paparazzi) apply false
    alias(libs.plugins.gradlePlugin.protobuf) apply false
    alias(libs.plugins.gradlePlugin.sentry) apply false
    alias(libs.plugins.gradlePlugin.test.logger) apply false
    id("proton.android.pass.module-gen")
}

val isCI = System.getenv().containsKey("CI")

// Pass Common AAR replacement setup
val passCommonAarPath = project.findProperty("passCommonAarPath")?.toString()
    ?: System.getenv("PASS_COMMON_AAR_PATH")
    ?: "libs/lib-release.aar"
val passCommonAar = File(rootProject.projectDir, passCommonAarPath)

// Skip AAR-replacement when composite build is active (settings-phase substitution wins)
val localPropertiesForBuild = java.util.Properties().apply {
    val f = rootProject.projectDir.resolve("local.properties")
    if (f.exists()) load(f.inputStream())
}
val isPassCommonLocalBuild = (
    localPropertiesForBuild.getProperty("pass.common.local.path")
        ?: System.getenv("PASS_COMMON_LOCAL_PATH")
    )?.let { File(it).isDirectory } == true

val versionCatalog = extensions.findByType<VersionCatalogsExtension>()?.named("libs")
val passCommon = versionCatalog?.findLibrary("pass-common")?.get()?.get()
val jna = versionCatalog?.findLibrary("jna")?.get()?.get()

fun Project.hasAndroidTestSources(): Boolean {
    val android = extensions.findByType(BaseExtension::class.java) ?: return false
    val declared = android.sourceSets.findByName("androidTest")?.java?.srcDirs.orEmpty()
    val conventional = file("src").listFiles().orEmpty()
        .filter { it.isDirectory && it.name.startsWith("androidTest") }
    return (declared + conventional).any { dir ->
        dir.walkTopDown().any { it.isFile && (it.extension == "kt" || it.extension == "java") }
    }
}

subprojects {
    apply {
        plugin("com.adarshr.test-logger")
    }

    pluginManager.withPlugin("com.android.library") {
        extensions.configure<LibraryAndroidComponentsExtension> {
            beforeVariants { variant ->
                if (!hasAndroidTestSources()) variant.enableAndroidTest = false
            }
        }
    }
    pluginManager.withPlugin("com.android.application") {
        extensions.configure<ApplicationAndroidComponentsExtension> {
            beforeVariants { variant ->
                if (!hasAndroidTestSources()) variant.enableAndroidTest = false
            }
        }
    }

    tasks.withType<Test> {
        maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).takeIf { it > 0 } ?: 1
    }

    configure<TestLoggerExtension> {
        theme = ThemeType.MOCHA_PARALLEL
    }

    // Pass Common AAR replacement
    afterEvaluate {
        if (isPassCommonLocalBuild) return@afterEvaluate  // composite build handles substitution
        configurations.configureEach {
            withDependencies {
                if (passCommon == null || jna == null) return@withDependencies

                val wasPassCommonRemoved = removeIf { dependency ->
                    dependency.group == passCommon.module.group &&
                            dependency.name == passCommon.module.name
                }

                if (!wasPassCommonRemoved) return@withDependencies

                if (passCommonAar.exists()) {
                    // Use local AAR with JNA dependency
                    add(project.dependencies.create(files(passCommonAar)))
                    add(project.dependencies.create("$jna@aar"))
                    logger.quiet("✅  Using local AAR: ${passCommonAar.name} (${passCommon.module})")
                } else {
                    // Fallback to remote dependency (default behavior, silent)
                    add(passCommon)
                }
            }
        }
    }

    // Paparazzi workaround
    plugins.withId("app.cash.paparazzi") {
        // Defer until afterEvaluate so that testImplementation is created by Android plugin.
        afterEvaluate {
            dependencies.constraints {
                add("testImplementation", "com.google.guava:guava") {
                    attributes {
                        attribute(
                            TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                            objects.named(
                                TargetJvmEnvironment::class.java,
                                TargetJvmEnvironment.STANDARD_JVM
                            )
                        )
                    }
                    because(
                        "LayoutLib and sdk-common depend on Guava's -jre published variant." +
                                "See https://github.com/cashapp/paparazzi/issues/906."
                    )
                }
            }
        }
    }
}

doctor {
    warnWhenNotUsingParallelGC.set(false)
    javaHome {
        ensureJavaHomeIsSet.set(!isCI)
        ensureJavaHomeMatches.set(!isCI)
    }
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}

for (project in subprojects) {
    project.tasks.withType<KotlinCompilationTask<*>> {
        compilerOptions {
            freeCompilerArgs.addAll(listOf(
                "-opt-in=kotlin.RequiresOptIn",
                // Enables experimental Time (Turbine).
                "-opt-in=kotlin.time.ExperimentalTime",
                "-Xannotation-default-target=param-property"
            ))
            val hasCoroutines = project.configurations.findByName("implementation")
                ?.dependencies
                ?.any { it.name.contains("kotlinx-coroutines-core") } == true
            val hasCoroutinesInTest = project.configurations.findByName("testImplementation")
                ?.dependencies
                ?.any { it.name.contains("kotlinx-coroutines-test") } == true
            if (hasCoroutines || hasCoroutinesInTest) {
                freeCompilerArgs.add("-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi")
            }
        }
    }
}

protonDetekt {
    threshold = 0
}

allprojects {
    // KAPT is unsupported: it blocks Gradle configuration cache and is slower than KSP.
    // All annotation processing (including Dagger Hilt) must use `com.google.devtools.ksp`.
    plugins.withId("org.jetbrains.kotlin.kapt") {
        throw GradleException(
            "Module '${project.path}' applies the kotlin-kapt plugin, which is forbidden in this " +
                "project. KAPT is incompatible with Gradle configuration cache and is slower than KSP. " +
                "Use `com.google.devtools.ksp` with `ksp(...)` dependencies instead."
        )
    }

    // Force JVM toolchain to 17 for all subprojects
    plugins.withType<KotlinBasePlugin> {
        extensions.configure<KotlinBaseExtension> {
            jvmToolchain(17)
        }
    }

    tasks.withType(KotlinCompilationTask::class.java).configureEach {
        compilerOptions {
            // Trigger this with:
            // ./gradlew assembleRelease -PenableMultiModuleComposeReports=true --rerun-tasks
            if (project.findProperty("enableMultiModuleComposeReports") == "true") {
                freeCompilerArgs.addAll(listOf(
                    "-P",
                    "plugin:androidx.compose.compiler.plugins.kotlin:reportsDestination=" + rootProject.layout.buildDirectory.get().asFile.absolutePath + "/compose_metrics/"
                ))
                freeCompilerArgs.addAll(listOf(
                    "-P",
                    "plugin:androidx.compose.compiler.plugins.kotlin:metricsDestination=" + rootProject.layout.buildDirectory.get().asFile.absolutePath + "/compose_metrics/"
                ))
            }
        }
    }
}

fladle {
    debugApk.set("$rootDir/app/build/outputs/apk/devBlack/debug/app-dev-black-debug.apk")
    instrumentationApk.set("$rootDir/app/build/outputs/apk/androidTest/devBlack/debug/app-dev-black-debug-androidTest.apk")
    serviceAccountCredentials.set(File("/tmp/service-account.json"))
    devices.set(
        listOf(
            mapOf("model" to "MediumPhone.arm", "version" to "\"33\""),
        )
    )
    useOrchestrator.set(true)
    flakyTestAttempts.set(1)
    testTimeout.set("15m")
    runTimeout.set("30m")
    recordVideo.set(false)
    providers.gradleProperty("flank.maxTestShards").orNull?.toIntOrNull()?.let { shards ->
        maxTestShards.set(shards)
    }
    configs {
        create("apiLevelSmoke") {
            debugApk.set("$rootDir/app/build/outputs/apk/devBlack/debug/app-dev-black-debug.apk")
            instrumentationApk.set("$rootDir/app/build/outputs/apk/androidTest/devBlack/debug/app-dev-black-debug-androidTest.apk")
            devices.set(
                listOf(
                    mapOf("model" to "MediumPhone.arm", "version" to "\"27\""),
                    mapOf("model" to "MediumPhone.arm", "version" to "\"30\""),
                    mapOf("model" to "MediumPhone.arm", "version" to "\"34\""),
                    mapOf("model" to "MediumPhone.arm", "version" to "\"36\""),
                )
            )
            testTargets.set(listOf("class proton.android.pass.uitest.smoke.AppLaunchSmokeTest"))
            useOrchestrator.set(true)
            flakyTestAttempts.set(1)
            testTimeout.set("5m")
            runTimeout.set("10m")
            recordVideo.set(false)
            maxTestShards.set(1)
        }
    }
    if (providers.gradleProperty("cucumber").orNull == "true") {
        val cucumberEnvironment = mutableMapOf("optionsAnnotationPackage" to "proton.android.pass.uitest.cucumber")
        // Flank runs the APKs without Gradle, so the instrumentation arguments of :app do not reach the specs
        providers.environmentVariable("PROTON_PASS_ENVIRONMENT").orNull
            ?.takeIf { it.isNotBlank() }
            ?.let { cucumberEnvironment["passSdkEnvironment"] = it }
        val isDryRun = providers.gradleProperty("flank.cucumberDryRun").orNull == "true"
        if (isDryRun) {
            cucumberEnvironment["dryRun"] = "true"
        } else {
            testTimeout.set("30m")
            runTimeout.set("35m")
        }
        // Shards group the scenarios by account so each one logs in as few users as possible. Test Lab rejects
        // spaces and parentheses in a value, so only the tag names are sent and PassCucumberTestRunner builds the expression
        // The timeouts are per shard, sized from the nightly durations. A failed shard is retried whole
        // (flakyTestAttempts), so runTimeout leaves room for the first attempt plus the retry
        fun shardOf(
            tags: String,
            shardTestTimeout: String,
            shardRunTimeout: String,
            features: List<String> = emptyList(),
            plusScenario: String? = null
        ) {
            cucumberEnvironment["userTags"] = tags
            if (features.isNotEmpty()) cucumberEnvironment["features"] = features.joinToString(",") { "features/$it" }
            plusScenario?.let { cucumberEnvironment["plusScenario"] = it }
            if (!isDryRun) {
                testTimeout.set(shardTestTimeout)
                runTimeout.set(shardRunTimeout)
            }
        }
        when (providers.gradleProperty("flank.cucumberShard").orNull) {
            // Items and pins are split in two so that each stays inside the run timeout. Both log in
            // as the same account, so they run one after the other
            "plus-a" -> shardOf(
                "user-plus",
                shardTestTimeout = "25m",
                shardRunTimeout = "40m",
                features = listOf(
                    "items/create-item.feature",
                    "items/delete-item.feature",
                    "items/edit-item.feature",
                    "items/view-item.feature",
                    "account"
                ),
                plusScenario = "plus"
            )
            "plus-pins" -> shardOf(
                "user-plus",
                shardTestTimeout = "22m",
                shardRunTimeout = "38m",
                features = listOf("items/pin-items"),
                plusScenario = "plus"
            )
            // features/passkeys is left out until its steps exist
            "plus-b" -> shardOf(
                "user-plus",
                shardTestTimeout = "12m",
                shardRunTimeout = "24m",
                features = listOf("vaults", "sharing", "cross-client", "folders"),
                plusScenario = "plus2"
            )
            "free" -> shardOf("user-free", shardTestTimeout = "18m", shardRunTimeout = "33m")
            "limits-signed-out" -> shardOf(
                "user-folderlimit,user-vaultlimit,user-aliaslimit,signed-out",
                shardTestTimeout = "8m",
                shardRunTimeout = "16m"
            )
            // Needs a Chromium and the test IME, which the other shards do not install. Without requireChromium the
            // scenarios are skipped, so the shard fails fast when the APK list is missing
            "autofill" -> {
                shardOf(
                    "user-plus",
                    shardTestTimeout = "12m",
                    shardRunTimeout = "24m",
                    features = listOf("autofill"),
                    plusScenario = "plus"
                )
                cucumberEnvironment["requireChromium"] = "true"
                val browserApks = providers.environmentVariable("PASS_TEST_BROWSER_APKS").orNull
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                check(browserApks.isNotEmpty()) {
                    "The autofill shard needs PASS_TEST_BROWSER_APKS: comma-separated gs:// URLs of the Chromium and test IME APKs"
                }
                additionalApks.set(browserApks)
            }
        }
        disableSharding.set(true)
        environmentVariables.set(cucumberEnvironment)
    }
}

val filterFlankConfig = tasks.register("filterFlankConfigForSelectiveTests") {
    val apksProp = providers.gradleProperty("selective.test.apks")
    onlyIf { apksProp.isPresent }
    dependsOn("writeConfigProps")
    doLast {
        val builtApks = apksProp.get().split(",").map { it.trim() }.toSet()
        val flankYml = layout.buildDirectory.file("fladle/flank.yml").get().asFile
        if (!flankYml.exists()) return@doLast
        val lines = flankYml.readLines().toMutableList()
        val mainTestIdx = lines.indexOfFirst { line ->
            val t = line.trim()
            t.startsWith("test: /") // not prefixed with '- ', so this is the gcloud test field
        }
        if (mainTestIdx != -1) {
            val mainApk = lines[mainTestIdx].trim().removePrefix("test: ")
            if (mainApk !in builtApks) {
                val replacement = lines
                    .mapNotNull { line ->
                        val t = line.trim()
                        if (t.startsWith("- test: /")) t.removePrefix("- test: ") else null
                    }
                    .firstOrNull { it in builtApks }
                if (replacement != null) {
                    lines[mainTestIdx] = lines[mainTestIdx].replace(mainApk, replacement)
                    lines.removeAll { it.trim() == "- test: $replacement" }
                    logger.lifecycle("Selective filter: swapped main test APK → $replacement")
                } else {
                    logger.warn("Selective filter: main test APK not built and no replacement available")
                }
            }
        }

        val filtered = lines
            .filter { line ->
                val t = line.trim()
                !t.startsWith("- test: /") || t.removePrefix("- test: ") in builtApks
            }
            .joinToString("\n")
        flankYml.writeText("$filtered\n")
        logger.lifecycle("Selective filter: kept ${builtApks.size} APKs in Flank config.")
    }
}

tasks.matching { it.name == "execFlank" }.configureEach {
    dependsOn(filterFlankConfig)
}

val filterApiLevelSmokeConfig = tasks.register("filterFlankConfigForApiLevelSmoke") {
    dependsOn("writeConfigPropsApiLevelSmoke")
    doLast {
        val flankYml = layout.buildDirectory.file("fladle/apilevelsmoke/flank.yml").get().asFile
        if (!flankYml.exists()) return@doLast
        val filtered = flankYml.readLines().filterNot { it.isBlank() || it.trim().startsWith("- test: /") || it.trim() == "additional-app-test-apks:" }
        flankYml.writeText(filtered.joinToString("\n") + "\n")
    }
}

tasks.matching { it.name == "execFlankApiLevelSmoke" }.configureEach {
    dependsOn(filterApiLevelSmokeConfig)
}

tasks.register("resolveDependencies") {
    notCompatibleWithConfigurationCache("Resolves runtime/compile configurations eagerly")
    doLast {
        // Warm the Gradle artifact cache so parallel CI jobs don't hit Maven cold.
        // Uses lenient artifact view: AGP creates configurations for every flavor × build-type
        // cross-product (including unused combos like alphaBlack, benchmarkRelease, androidTest
        // self-refs) that fail variant selection when resolved directly. Lenient mode downloads
        // what it can and silently skips the rest — real network failures still surface in
        // downstream jobs that actually need those artifacts.
        project.project(":app").configurations
            .filter { config ->
                config.isCanBeResolved && (
                    config.name.endsWith("RuntimeClasspath") ||
                    config.name.endsWith("CompileClasspath")
                )
            }
            .forEach { config ->
                config.incoming.artifactView { lenient(true) }.files.files
            }
    }
}
