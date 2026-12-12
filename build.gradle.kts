import java.util.Properties

plugins {
    kotlin("jvm") version "2.1.20"
    kotlin("plugin.serialization") version "2.1.20"
    kotlin("plugin.compose") version "2.1.20"
    id("org.jetbrains.compose") version "1.9.0"
}

group = "link.mczihan.androidResourceDownload"
version = "2.3.10"

// ─── 构建期注入的配置（对齐安卓端 app/build.gradle.kts 的做法）──────────────
// 取值优先级：-P 参数 > local.properties > 默认占位符。
// local.properties 已被 .gitignore 忽略，真实服务器地址不会进入仓库。
val localProperties = Properties().apply {
    val localFile = file("local.properties")
    if (localFile.exists()) localFile.inputStream().use { load(it) }
}
val buildConf = { key: String, fallback: String ->
    listOfNotNull(providers.gradleProperty(key).orNull, localProperties.getProperty(key))
        .firstOrNull { it.isNotBlank() }
        ?.trim()
        ?: fallback
}

val apiBaseUrl = buildConf("apiBaseUrl", "https://api.example.invalid/")
    .let { if (it.endsWith("/")) it else "$it/" }
val demoMode = buildConf("demoMode", "false").toBoolean()
val debugBuild = buildConf("debug", "true").toBoolean()
val qqAppId = buildConf("qqAppId", "1905483457")
require(qqAppId.isNotEmpty() && qqAppId.all { it in '0'..'9' }) {
    "qqAppId must contain only ASCII digits"
}

repositories {
    mavenCentral()
    google()
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
}

// JavaFX 只以普通依赖形式参与编译，jlink 需要的是 jmod。
// 官方 Temurin 不自带 JavaFX jmod，这里在构建时按需生成到当前 JDK 的 jmods 目录。
val javafxJmodSource: Configuration by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0-alpha04")
    implementation(compose.materialIconsExtended)

    // Force skiko runtime to match skiko-awt version (fixes UnsatisfiedLinkError)
    implementation("org.jetbrains.skiko:skiko-awt-runtime-windows-x64:0.8.9")



    // Lifecycle (ViewModel)
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.8.0")
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.8.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    // Network
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")

    // XML parsing
    implementation("net.sf.kxml:kxml2:2.3.0")
    implementation("xmlpull:xmlpull:1.1.3.1")

    // JNA for Windows API (title bar dark mode)
    implementation("net.java.dev.jna:jna:5.14.0")
    implementation("net.java.dev.jna:jna-platform:5.14.0")

    // Material Color Utilities (HCT color science for theme seed colors)
    implementation("com.materialkolor:material-color-utilities:1.5.0")
    // JavaFX WebView for in-app GitHub OAuth login (captures deep-link navigation)
    implementation("org.openjfx:javafx-base:21.0.11:win")
    implementation("org.openjfx:javafx-graphics:21.0.11:win")
    implementation("org.openjfx:javafx-controls:21.0.11:win")
    implementation("org.openjfx:javafx-web:21.0.11:win")
    implementation("org.openjfx:javafx-media:21.0.11:win")
    implementation("org.openjfx:javafx-swing:21.0.11:win")

    javafxJmodSource("org.openjfx:javafx-base:21.0.11:win")
    javafxJmodSource("org.openjfx:javafx-graphics:21.0.11:win")
    javafxJmodSource("org.openjfx:javafx-controls:21.0.11:win")
    javafxJmodSource("org.openjfx:javafx-web:21.0.11:win")
    javafxJmodSource("org.openjfx:javafx-media:21.0.11:win")
    javafxJmodSource("org.openjfx:javafx-swing:21.0.11:win")
}

// 为 jlink 准备 JavaFX jmod：本地 JDK 已带则跳过，CI 的 Temurin 会自动生成。
val installJavaFxJmods = tasks.register("installJavaFxJmods") {
    val source = javafxJmodSource
    val javaHome = javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(17))
    }.map { it.metadata.installationPath.asFile }
    val isWindows = System.getProperty("os.name").lowercase().contains("win")
    inputs.files(source).withPropertyName("javafxJars")
    doLast {
        val home = javaHome.get()
        println("installJavaFxJmods: using JDK $home")
        val jmodTool = home.resolve("bin").resolve(if (isWindows) "jmod.exe" else "jmod")
        val jmodsDir = home.resolve("jmods")
        jmodsDir.mkdirs()
        source.files.sortedBy { it.name }.forEach { jar ->
            val module = Regex("^(javafx-[a-z]+)-").find(jar.name)?.groupValues?.get(1)
                ?: error("无法从文件名推断 JavaFX 模块名: ${jar.name}")
            val target = jmodsDir.resolve("$module.jmod")
            if (!target.exists()) {
                val process = ProcessBuilder(
                    jmodTool.absolutePath, "create", "--class-path", jar.absolutePath, target.absolutePath
                ).redirectErrorStream(true).start()
                val text = process.inputStream.bufferedReader().readText()
                val code = process.waitFor()
                if (code != 0) error("jmod create 失败（$module, exit $code）: $text")
            }
        }
    }
}

tasks.matching { it.name == "createRuntimeImage" }.configureEach {
    dependsOn(installJavaFxJmods)
}

compose.desktop {
    application {
        mainClass = "link.mczihan.androidResourceDownload.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi, org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe)
            packageName = "WindowsResourceDownload"
            packageVersion = "2.3.10"
            modules("jdk.httpserver", "javafx.base", "javafx.graphics", "javafx.controls", "javafx.web", "javafx.swing")
            windows {
                menu = true
                shortcut = true
                iconFile.set(project.file("app_icon.ico"))
            }
        }
    }
}

// ─── 生成 BuildConfig.kt（替代原先硬编码在源码里的服务器地址）───────────────
val generatedBuildConfigDir = layout.buildDirectory.dir("generated/buildconfig")

val generateBuildConfig = tasks.register("generateBuildConfig") {
    val outputDir = generatedBuildConfigDir
    val api = apiBaseUrl
    val demo = demoMode
    val debug = debugBuild
    val qq = qqAppId
    val versionName = project.version.toString()
    inputs.property("apiBaseUrl", api)
    inputs.property("demoMode", demo)
    inputs.property("debug", debug)
    inputs.property("qqAppId", qq)
    inputs.property("versionName", versionName)
    outputs.dir(outputDir)
    doLast {
        val quote = { value: String ->
            "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        }
        val packageDir = outputDir.get().asFile.resolve("link/mczihan/androidResourceDownload")
        packageDir.mkdirs()
        packageDir.resolve("BuildConfig.kt").writeText(
            buildString {
                appendLine("package link.mczihan.androidResourceDownload")
                appendLine()
                appendLine("/**")
                appendLine(" * 由 Gradle 在构建时生成，请勿手动编辑。")
                appendLine(" * 取值来自 -P 参数、local.properties 或默认占位符，真实地址不进入仓库。")
                appendLine(" */")
                appendLine("object BuildConfig {")
                appendLine("    const val API_BASE_URL: String = " + quote(api))
                appendLine("    const val DEMO_MODE: Boolean = " + demo)
                appendLine("    const val VERSION_NAME: String = " + quote(versionName))
                appendLine("    const val DEBUG: Boolean = " + debug)
                appendLine("    const val QQ_APP_ID: String = " + quote(qq))
                appendLine("    const val QQ_REDIRECT_URI: String = " + quote(api + "api/v1/auth/qq/callback"))
                appendLine("}")
            }
        )
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(17)
    sourceSets["main"].kotlin.srcDir(generateBuildConfig)
}
