import net.ltgt.gradle.errorprone.CheckSeverity
import net.ltgt.gradle.errorprone.errorprone

plugins {
    java
    pmd
    id("com.diffplug.spotless") version "8.11.0"
    id("net.ltgt.errorprone") version "5.2.0"
    id("com.github.spotbugs") version "6.1.7"
    id("info.solidsoft.pitest") version "1.19.0-rc.1"
}

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

sourceSets {
    main {
        java.setSrcDirs(listOf("src"))
    }
    test {
        java.setSrcDirs(listOf("test"))
    }
}

val jsLint by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    // ZERO implementation dependencies: src/ remains pure JDK 25 for JEP 458 source launch.
    errorprone("com.google.errorprone:error_prone_core:2.52.0")
    errorprone("com.uber.nullaway:nullaway:0.14.3")
    spotbugsPlugins("com.h3xstream.findsecbugs:findsecbugs-plugin:1.14.0")
    jsLint("com.google.javascript:closure-compiler:v20261123")

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.4.1")
    testImplementation("nu.validator:validator:20.7.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks.named<JavaCompile>("compileJava") {
    options.errorprone {
        check("NullAway", CheckSeverity.ERROR)
        option("NullAway:AnnotatedPackages", "app")
    }
}

tasks.named<JavaCompile>("compileTestJava") {
    options.errorprone.enabled = false
}

pmd {
    toolVersion = "7.13.0"
    isConsoleOutput = true
    ruleSetFiles = files("config/pmd/ruleset.xml")
    ruleSets = emptyList()
}

tasks.named("pmdTest") {
    enabled = false
}

spotbugs {
    toolVersion = "4.10.5"
    ignoreFailures = false
    effort = com.github.spotbugs.snom.Effort.DEFAULT
    reportLevel = com.github.spotbugs.snom.Confidence.MEDIUM
}

tasks.named("spotbugsTest") {
    enabled = false
}

pitest {
    pitestVersion.set("1.30.2")
    junit5PluginVersion.set("1.2.3")
    targetClasses.set(listOf("app.core.retry.*"))
    targetTests.set(listOf("app.core.retry.*"))
    mutationThreshold.set(80)
    threads.set(4)
    outputFormats.set(listOf("XML", "HTML"))
}

spotless {
    lineEndings = com.diffplug.spotless.LineEnding.UNIX
    java {
        target("src/**/*.java", "test/**/*.java")
        trimTrailingWhitespace()
        endWithNewline()
        removeUnusedImports()
    }
    format("web") {
        target("web/**/*.js", "web/**/*.css", "web/**/*.html")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

val webAssetsDir = layout.projectDirectory.dir("web")

val lintWebJs by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Ring 0/1: Static & Closure JSDoc type checking of vanilla ES6 modules (zero npm)."
    classpath = jsLint
    mainClass.set("com.google.javascript.jscomp.CommandLineRunner")
    val webDirFile = webAssetsDir.asFile
    val projectRootFile = layout.projectDirectory.asFile
    val jsInputs = objects.fileTree().from(webDirFile).matching { include("**/*.js") }
    inputs.files(jsInputs).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.upToDateWhen { true }
    workingDir = projectRootFile
    argumentProviders.add(CommandLineArgumentProvider {
        val inputsList = jsInputs.files
            .sortedBy { it.absolutePath }
            .map { projectRootFile.toPath().relativize(it.toPath()).toString().replace('\\', '/') }
        listOf(
            "--checks_only",
            "--language_in=ECMASCRIPT_NEXT",
            "--module_resolution=BROWSER",
            "--warning_level=VERBOSE",
            "--jscomp_error=checkVars",
            "--jscomp_error=checkTypes",
            "--jscomp_error=moduleLoad",
            "--jscomp_error=duplicate",
            "--jscomp_error=const",
        ) + inputsList.flatMap { listOf("--js", it) }
    })
}

val testSourceSet = sourceSets.test.get()

val unitTest by tasks.registering(Test::class) {
    group = "verification"
    description = "Ring 1: Parallel Level 1-2 unit, ArchUnit, contract, and TLA+ simulation tests."
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath
    useJUnitPlatform {
        excludeTags("integration", "e2e")
    }
    inputs.dir(webAssetsDir).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(layout.projectDirectory.file("GLOSSARY.md")).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "concurrent")
    systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
    testLogging {
        events("failed")
        showStandardStreams = false
    }
}

val verifyJep458 by tasks.registering(Exec::class) {
    group = "verification"
    description = "Ring 2: Smoke-launches src/app/cli/Main.java with an empty classpath (JEP 458)."
    val srcDir = layout.projectDirectory.dir("src")
    inputs.dir(srcDir).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.upToDateWhen { true }
    commandLine("java", "--source", "25", "src/app/cli/Main.java", "--smoke")
}

tasks.test {
    enabled = false
    dependsOn(unitTest)
}

val lint by tasks.registering {
    group = "verification"
    description = "Ring 1: Incremental Error Prone/NullAway, SpotBugs/FindSecBugs, PMD, Closure JS, Spotless."
    dependsOn(tasks.compileJava, tasks.compileTestJava, tasks.named("spotbugsMain"), tasks.named("pmdMain"), lintWebJs, tasks.named("spotlessCheck"))
}

val fastCheck by tasks.registering {
    group = "verification"
    description = "Ring 1: Fast inner-loop gate (lint + Level 1-2 unit/ArchUnit/contract tests)."
    dependsOn(lint, unitTest)
}

tasks.check {
    dependsOn(fastCheck, verifyJep458)
}
