plugins { kotlin("jvm") }
repositories { mavenCentral() }
dependencies {
    implementation(project(":"))
    // Hosted Java/OpenCV binding; Android supplies org.opencv:opencv at runtime.
    compileOnly("org.openpnp:opencv:4.9.0-0")
    testImplementation("org.openpnp:opencv:4.9.0-0")
    testImplementation(kotlin("test-junit"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
}
kotlin { jvmToolchain(17) }
