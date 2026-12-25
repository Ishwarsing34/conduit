import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { kotlin("jvm") }

// Pure Kotlin: this module must never depend on Android, storage, network or billing code.
kotlin {
    explicitApi()
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:6.1.3")
}

tasks.test {
    useJUnitPlatform()
    // The PRD's worked examples are the tests, so a changed example must rerun them.
    val prd = rootProject.file("PRD.md")
    inputs.file(prd).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("prd", prd.path)
}
