plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    api(libs.serialization.json)
    testImplementation(libs.junit)
}
// Normal unit tests exclude the heavy whole-catalog proof; CI runs both.
tasks.test {
    maxHeapSize = "2g"
    filter { excludeTestsMatching("*Heavy*"); isFailOnNoMatchingTests = false }
    systemProperty("writeScores", providers.gradleProperty("writeScores").getOrElse("false"))
}
tasks.register<Test>("heavyTest") {
    description = "Whole-catalog render proof, 4-hour repeat test and other long audio tests."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    maxHeapSize = "4g"
    filter { includeTestsMatching("*Heavy*"); isFailOnNoMatchingTests = false }
    outputs.upToDateWhen { false }
    systemProperty("writeProof", providers.gradleProperty("writeProof").getOrElse("false"))
    testLogging { events("passed", "failed"); showStandardStreams = true }
}
// Developer CLI: ./gradlew -q :engine:cli --args="render ..."
tasks.register<JavaExec>("cli") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.storescore.engine.tools.CliKt")
    workingDir = rootDir
}
