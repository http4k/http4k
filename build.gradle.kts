import java.time.Year

plugins {
    id("org.http4k.project-metadata")
    id("org.http4k.api-docs")
    id("org.http4k.conventions")
    id("org.http4k.internal.code-coverage")
    alias(libs.plugins.versions)
    alias(libs.plugins.versionCatalogUpdate)
    alias(libs.plugins.typeflows)
}

metadata {
    developers = mapOf(
        "David Denton" to "david@http4k.org",
        "Ivan Sanchez" to "ivan@http4k.org"
    )
}

tasks.named("quickTest") {
    dependsOn(subprojects.map { "${it.path}:quickTest" })
}

tasks.named("check") {
    dependsOn(gradle.includedBuild("gradle-plugins").task(":test"))
}

allprojects {
    tasks.register<DependencyReportTask>("allDeps")
}

dependencies {
    typeflowsApi(libs.http4k.standards)

    subprojects.forEach { subproject ->
        dokka(project(subproject.path))
    }
}

typeflows {
    typeflowsClass = "Http4kTypeflows"
}

dokka {
    moduleName.set("http4k")

    dokkaPublications.html {
        includes.from("README.md")

        pluginsConfiguration.html {
            moduleVersion.set(project.findProperty("releaseVersion")?.toString() ?: "LOCAL")
            footerMessage.set("(c) 2016-${Year.now().value} http4k Ltd")
            homepageLink.set("https://http4k.org")
            customAssets.from(
                file("${rootProject.projectDir}/gradle/gradle-plugins/src/main/resources/logo-icon.svg")
            )
            customStyleSheets.from(
                file("${rootProject.projectDir}/gradle/gradle-plugins/src/main/resources/dokka.css").takeIf { it.exists() }
            )
        }
    }

    basePublicationsDirectory.set(layout.buildDirectory.dir("docs/api"))
}

