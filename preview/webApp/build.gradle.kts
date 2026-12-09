import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName.set("edels-sport")
        browser {
            commonWebpackConfig {
                outputFileName = "edels-sport.js"
            }
        }
        binaries.executable()
    }

    sourceSets.wasmJsMain.dependencies {
        implementation(project(":shared"))
        implementation(npm("@js-joda/timezone", "2.25.2"))
        implementation(npm("hls.js", "1.7.4"))
    }
}

// Cache the complete release, including hashed Wasm and shared artwork, after the first online visit.
tasks.matching { it.name == "wasmJsBrowserDistribution" }.configureEach {
    // A release must not carry the local folder path (see webpack.config.d/neutral-build-path.js).
    val localPath = rootDir.absolutePath
    doLast {
        val distribution = layout.buildDirectory.dir("dist/wasmJs/productionExecutable").get().asFile
        distribution.walkTopDown().filter { it.isFile && it.extension in setOf("js", "mjs", "html", "webmanifest") }.forEach {
            check(localPath !in it.readText()) { "${it.name} contains the local build path." }
        }
        val files = distribution.walkTopDown().filter { it.isFile }.map { it.relativeTo(distribution).invariantSeparatorsPath }
            .filter { it != "offline-assets.js" && it != "_headers" && it != "schedule.json" && !it.endsWith(".map") }
            .sorted().toList()
        val digest = MessageDigest.getInstance("SHA-256")
        files.forEach { path ->
            digest.update(path.toByteArray())
            digest.update(distribution.resolve(path).readBytes())
        }
        val version = digest.digest().take(8).joinToString("") { "%02x".format(it) }
        distribution.resolve("offline-assets.js").writeText(
            "self.edelsOfflineVersion = \"$version\";\nself.edelsOfflineFiles = ${groovy.json.JsonOutput.toJson(files)};\n",
        )
    }
}
