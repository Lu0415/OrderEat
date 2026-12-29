import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.skie)
}

/** iOS 沒有 BuildConfig，把 local.properties 的網址與 token 產生成 Kotlin 常數（在 build/ 底下，不進 git） */
abstract class GenerateBuildSecrets : DefaultTask() {
    @get:InputFiles
    abstract val localProperties: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val properties = Properties()
        localProperties.files.filter { it.exists() }.forEach { file -> file.inputStream().use(properties::load) }
        fun literal(key: String) = "\"" + properties.getProperty(key, "")
            .replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$") + "\""
        outputDirectory.file("BuildSecrets.kt").get().asFile.writeText(
            """
            package com.symmetry.ordereat

            internal object BuildSecrets {
                const val SCRIPT_URL = ${literal("ORDEREAT_SCRIPT_URL")}
                const val API_TOKEN = ${literal("ORDEREAT_TOKEN")}
            }
            """.trimIndent() + "\n",
        )
    }
}

val generateBuildSecrets = tasks.register<GenerateBuildSecrets>("generateBuildSecrets") {
    localProperties.from(rootProject.file("local.properties"))
    outputDirectory.set(layout.buildDirectory.dir("generated/buildSecrets"))
}

kotlin {
    android {
        namespace = "com.symmetry.ordereat.shared"
        compileSdk = 37
        minSdk = 29
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
        withHostTestBuilder {}
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
            binaryOption("bundleId", "com.symmetry.ordereat.shared")
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
            api(libs.androidx.lifecycle.viewmodel)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.datastore.preferences)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.okhttp)
            implementation(libs.okhttp.logging)
        }
        iosMain {
            kotlin.srcDir(generateBuildSecrets)
            dependencies {
                implementation(libs.ktor.client.darwin)
                implementation(libs.androidx.sqlite.bundled)
            }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

dependencies {
    listOf("kspAndroid", "kspIosArm64", "kspIosSimulatorArm64").forEach { add(it, libs.androidx.room.compiler) }
}
