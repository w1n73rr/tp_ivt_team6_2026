plugins { java }
repositories { mavenCentral() }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testImplementation("io.rest-assured:rest-assured:5.4.0")
    testImplementation("com.fasterxml.jackson.core:jackson-databind:2.17.3")
    testImplementation("org.apache.pdfbox:pdfbox:3.0.8")
    constraints { testImplementation("commons-logging:commons-logging:1.4.0") }
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.13.4")
}
tasks.test {
    useJUnitPlatform {
        when {
            project.hasProperty("generationApiLive") -> includeTags("generation-live")
            project.hasProperty("generationApi") -> {
                includeTags("generation-api")
                excludeTags("generation-live")
            }
            project.hasProperty("attemptPassing") -> includeTags("attempt-passing")
            project.hasProperty("attemptResult") -> includeTags("attempt-result")
            project.hasProperty("quizCrud") -> includeTags("quiz-crud")
            else -> excludeTags("quiz-crud", "generation-api", "attempt-result", "attempt-passing")
        }
    }
    outputs.upToDateWhen { false }
    testLogging { events("passed", "failed", "skipped") }
}
tasks.withType<JavaCompile> { options.encoding = "UTF-8" }
