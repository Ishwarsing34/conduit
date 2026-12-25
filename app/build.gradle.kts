import com.android.build.api.artifact.SingleArtifact
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    kotlin("plugin.compose")
}

android {
    namespace = "conduit.app"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        // Placeholder. Google Play never lets this change after the first upload, so choose the app name first.
        applicationId = "dev.placeholder.conduitbending"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.2"
        // Shown in Settings as "Report a wrong result". Left empty, the button is hidden.
        buildConfigField("String", "SUPPORT_EMAIL", "\"\"")
    }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    lint { warningsAsErrors = false; abortOnError = true; error += "NewApi" }
    testOptions.unitTests.isIncludeAndroidResources = true
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17); allWarningsAsErrors.set(true) } }

dependencies {
    implementation(project(":core:bend-engine"))
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
tasks.withType<Test>().configureEach { maxHeapSize = "1g"; maxParallelForks = 1 }

/** PRD SEC-1, SEC-2 and SEC-7: fails the build if any library adds a permission or opens a component to other apps. */
abstract class CheckManifest : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val manifest: RegularFileProperty
    @get:OutputFile abstract val report: RegularFileProperty

    @TaskAction fun check() {
        val ns = "http://schemas.android.com/apk/res/android"
        val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(manifest.get().asFile)
        fun all(tag: String) = doc.getElementsByTagName(tag).let { l -> (0 until l.length).map { l.item(it) as org.w3c.dom.Element } }
        // AndroidX adds one app-private permission that only this app can hold.
        val permissions = all("*").filter { it.tagName.startsWith("uses-permission") }.map { it.getAttributeNS(ns, "name") }
            .filterNot { it.endsWith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION") }
        val exported = listOf("activity", "activity-alias", "service", "receiver", "provider").flatMap(::all)
            // Anything not plainly "false" counts as open, including references such as @bool/x.
            .filter { it.getAttributeNS(ns, "exported").ifEmpty { if (it.getElementsByTagName("intent-filter").length > 0) "true" else "false" } != "false" }.map { it.getAttributeNS(ns, "name") }
        if (permissions.isNotEmpty()) throw GradleException("Version 1 must not ask for permissions: $permissions")
        if (exported != listOf("conduit.app.MainActivity")) throw GradleException("Unexpected exported components: $exported")
        val app = all("application").single()
        if (app.getAttributeNS(ns, "debuggable").let { it.isNotEmpty() && it != "false" }) throw GradleException("Release must not be debuggable")
        if (app.getAttributeNS(ns, "dataExtractionRules") != "@xml/data_extraction_rules" || app.getAttributeNS(ns, "fullBackupContent") != "@xml/backup_rules") {
            throw GradleException("Backup rules are missing, so data could reach the cloud")
        }
        report.get().asFile.writeText("ok\n")
    }
}
androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val check = tasks.register<CheckManifest>("verifyReleasePrivacy") {
        manifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
        report.set(layout.buildDirectory.file("reports/manifest-check.txt"))
    }
    tasks.matching { it.name in setOf("check", "packageRelease", "packageReleaseBundle", "assembleRelease", "bundleRelease") }.configureEach { dependsOn(check) }
}
