plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val baselineMain = rootProject.layout.projectDirectory.dir("../app/src/main")
val filterSources by tasks.registering(Sync::class) {
    from(baselineMain.dir("kotlin")) {
        include("**/SiteFilters.kt", "**/OriginalPlayer.kt", "com/luna/browser/data/filter/**")
    }
    into(layout.buildDirectory.dir("generated/baseline/kotlin"))
}
val baselineAssets by tasks.registering(Sync::class) {
    from(baselineMain.dir("assets")) {
        include("filters/**", "licenses/**", "read-schedule.js", "open-original-player.js", "clean-ep10-player.js")
    }
    into(layout.buildDirectory.dir("generated/baseline/assets"))
}
val baselineCrests by tasks.registering(Sync::class) {
    from(baselineMain.dir("res")) { include("drawable-nodpi/*.png", "drawable/edels_mark.xml") }
    into(layout.buildDirectory.dir("generated/baseline/res"))
}

android {
    namespace = "app.edelssport.preview"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.edelssport.preview"
        minSdk = 28
        targetSdk = 36
        versionCode = 4
        versionName = "0.2.2-preview"
    }

    buildTypes.named("release") {
        isMinifyEnabled = true
        signingConfig = signingConfigs.getByName("debug")
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets.named("main") {
        assets.srcDir(layout.buildDirectory.dir("generated/baseline/assets"))
        res.srcDir(layout.buildDirectory.dir("generated/baseline/res"))
    }
}

tasks.named("preBuild") {
    dependsOn(baselineAssets, baselineCrests)
}

kotlin {
    jvmToolchain(17)
    sourceSets.named("main") { kotlin.srcDir(filterSources) }
}

dependencies {
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.webkit:webkit:1.15.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.8.0")
    implementation("androidx.media3:media3-ui:1.8.0")
    implementation("org.jsoup:jsoup:1.21.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250107")
}
