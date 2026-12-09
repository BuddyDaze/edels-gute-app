import java.time.Duration
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation("org.jsoup:jsoup:1.21.1")
    implementation("org.json:json:20250107")
    implementation("org.jetbrains.compose.components:components-resources:1.10.3")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
}

// Design snapshot: renders the TV home like the FigCraft frame 10070 for compare_design.
// Its own source set, so nothing of it ships with the app.
val snapshot = sourceSets.create("snapshot")
dependencies {
    "snapshotImplementation"(project(":shared"))
    "snapshotImplementation"(compose.desktop.currentOs)
    "snapshotImplementation"("org.jetbrains.compose.components:components-resources:1.10.3")
}
val designSnapshot by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Renders the TV home as FigCraft frame 10070 to build/design-snapshot/tv-home-10070.png."
    val out = layout.buildDirectory.dir("design-snapshot")
    classpath = snapshot.runtimeClasspath
    mainClass.set("app.edelssport.desktop.snapshot.DesignSnapshotKt")
    // A render that hangs must fail the check, not block the build for hours.
    timeout.set(Duration.ofMinutes(5))
    argumentProviders.add(CommandLineArgumentProvider { listOf(out.get().asFile.absolutePath) })
    outputs.dir(out)
    outputs.upToDateWhen { false }
}

val showcaseSnapshot by tasks.registering(JavaExec::class) {
    group = "documentation"
    description = "Renders the README screenshots from an invented plan to build/showcase."
    val out = layout.buildDirectory.dir("showcase")
    classpath = snapshot.runtimeClasspath
    mainClass.set("app.edelssport.desktop.snapshot.showcase.ShowcaseSnapshotKt")
    timeout.set(Duration.ofMinutes(5))
    argumentProviders.add(CommandLineArgumentProvider { listOf(out.get().asFile.absolutePath) })
    outputs.dir(out)
    outputs.upToDateWhen { false }
}

val supportedMacVersion = "13.0"
val appleArchitecture = if (System.getProperty("os.arch") in listOf("arm64", "aarch64")) "arm64" else "x86_64"
val appleSources = rootProject.layout.projectDirectory.file("apple/AppleWeb.swift")
val appleMain = layout.projectDirectory.file("src/main/swift/main.swift")
val appleResources = layout.buildDirectory.dir("appleResources")
val appleExecutable = appleResources.map { it.file("macos/edels-apple") }
val contentRules = appleResources.map { it.file("macos/content-rules.json") }
val buildContentRules by tasks.registering(Exec::class) {
    val converter = rootProject.layout.projectDirectory.file("tools/abp-to-webkit.py")
    val lists = rootProject.layout.projectDirectory.dir("../app/src/main/assets/filters")
    inputs.file(converter)
    inputs.dir(lists)
    outputs.file(contentRules)
    doFirst {
        contentRules.get().asFile.parentFile.mkdirs()
        commandLine("python3", converter.asFile, contentRules.get().asFile)
    }
}
val buildAppleHost by tasks.registering(Exec::class) {
    dependsOn(buildContentRules)
    inputs.files(appleSources, appleMain)
    inputs.property("target", "$appleArchitecture-apple-macos$supportedMacVersion")
    outputs.file(appleExecutable)
    onlyIf { System.getProperty("os.name").startsWith("Mac") }
    doFirst {
        val executable = appleExecutable.get().asFile
        executable.parentFile.mkdirs()
        commandLine(
            "xcrun", "swiftc", "-O", "-parse-as-library", "-target", "$appleArchitecture-apple-macos$supportedMacVersion",
            appleSources.asFile, appleMain.asFile, "-o", executable,
        )
    }
}

tasks.processResources {
    from(rootProject.file("../app/src/main/assets")) {
        include("open-original-player.js", "clean-ep10-player.js")
    }
}

tasks.withType<JavaExec>().configureEach {
    if (name == "run") {
        dependsOn(buildAppleHost)
        systemProperty("edels.apple.host", appleExecutable.get().asFile.absolutePath)
    }
}

val macPackageName = "Edels Gute App"

tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(buildAppleHost) }

// The app resources lose the executable bit on the way into the app image. Without it every player and the chat fail
// ("Wiedergabe derzeit nicht verfügbar"), so both images, the plain one and the ProGuard one of the DMG, set it again.
val appImageDirs = mapOf("createDistributable" to "main", "createReleaseDistributable" to "main-release")
tasks.matching { it.name in appImageDirs }.configureEach {
    val imageDir = appImageDirs.getValue(name)
    if (System.getProperty("os.name").startsWith("Mac")) {
        inputs.files(appleExecutable, contentRules)
    }
    doLast {
        if (System.getProperty("os.name").startsWith("Mac")) {
            val helper = layout.buildDirectory.file(
                "compose/binaries/$imageDir/app/$macPackageName.app/Contents/app/resources/edels-apple",
            ).get().asFile
            check(helper.isFile && helper.setExecutable(true, false)) { "The native Mac host must be executable." }
        }
    }
}

// The release DMG with the guided install window (drag arrow and the Gatekeeper steps of the first launch).
// It replaces jpackage's plain window; see dmg/make-dmg.sh. Finder must be allowed to be controlled.
val packageGuidedDmg by tasks.registering(Exec::class) {
    group = "compose desktop"
    description = "Builds build/guided-dmg/Edels-Gute-App-Mac.dmg with the guided install window."
    dependsOn("createReleaseDistributable")
    val app = layout.buildDirectory.file("compose/binaries/main-release/app/$macPackageName.app")
    val out = layout.buildDirectory.file("guided-dmg/Edels-Gute-App-Mac.dmg")
    inputs.dir(project.file("dmg"))
    outputs.file(out)
    commandLine("sh", project.file("dmg/make-dmg.sh").absolutePath, app.get().asFile.absolutePath, out.get().asFile.absolutePath)
}

compose.desktop {
    application {
        mainClass = "app.edelssport.desktop.MainKt"
        buildTypes.release.proguard {
            // Shrinks the shipped jars to what the app reaches; names stay readable for crash reports.
            isEnabled.set(true)
            obfuscate.set(false)
            optimize.set(false)
            configurationFiles.from(project.file("proguard-rules.pro"))
        }
        nativeDistributions {
            appResourcesRootDir.set(appleResources)
            targetFormats(TargetFormat.Dmg)
            modules("java.net.http", "jdk.crypto.ec", "java.naming")
            packageName = macPackageName
            packageVersion = "1.0.11"
            macOS {
                bundleID = "app.edelssport.desktop"
                iconFile.set(project.file("icons/EdelsGuteApp.icns"))
                minimumSystemVersion = supportedMacVersion
            }
        }
    }
}
