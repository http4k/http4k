plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
}

kotlin {
    jvmToolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

group = "org.http4k"
version = "0.0.0.0"

repositories {
    gradlePluginPortal()
    mavenCentral()
    mavenLocal()
}

dependencies {
    api(gradleApi())
    api(lib("http4k-standards"))
    api(lib("gradle-license-report"))
    api(lib("dokka-base"))
    api(lib("dokka-gradle-plugin"))
    api(lib("kotlin-gradle-plugin"))
    api(lib("ksp-gradle-plugin"))
    api(lib("gradle-maven-publish-plugin"))
    api(lib("spotless-gradle-plugin"))
    api(lib("cyclonedx-gradle-plugin"))
    api(lib("detekt-gradle-plugin"))

    testImplementation(platform(lib("junit-bom")))
    testImplementation(lib("junit-jupiter-api"))
    testImplementation(lib("hamkrest"))
    testRuntimeOnly(lib("junit-jupiter-engine"))
    testRuntimeOnly(lib("junit-platform-launcher"))
}

tasks.test {
    useJUnitPlatform()
}

fun lib(s: String) = the<VersionCatalogsExtension>()
    .find("libs")
    .flatMap { it.findLibrary(s) }
    .get()
