package org.http4k.internal

import com.vanniktech.maven.publish.MavenPublishBaseExtension
import groovy.namespace.QName
import groovy.util.Node
import org.http4k.internal.ModuleLicense.*
import org.http4k.internal.cbom.CbomModule
import org.http4k.internal.cbom.CryptoTable
import org.http4k.internal.cbom.cbomJson
import org.http4k.internal.cbom.cbomProblems
import org.http4k.internal.cbom.cbomSchemaProblems
import org.http4k.internal.cbom.cryptoSitesIn

plugins {
    kotlin("jvm")
    `java-library`
    signing
    `maven-publish`
}

val license = project.extra["license"] as ModuleLicense

// Whole-repo signal for the publishing guards below. LICENSE-APACHE exists only on the commercial
// branches (ee, next, lts). Not derived from the module licence: pro modules keep Http4kCommercial
// on every branch.
val isCommercialBranch = rootProject.file("LICENSE-APACHE").exists()

val metadata = kotlin.runCatching {
    (project.extensions.getByName("metadata") as? ProjectMetadata.Extension)
}.getOrNull() ?: rootProject.extensions.getByType<ProjectMetadata.Extension>()

val mavenGroup = when (license) {
    Apache2, Http4kEE -> "org.http4k"
    Http4kCommercial -> "org.http4k.pro"
}

val mavenVersion = project.findProperty("releaseVersion")?.toString() ?: "LOCAL"

apply(plugin = "com.vanniktech.maven.publish")

// workaround so test fixture dependencies don't end up in the published POM
(components["java"] as? AdhocComponentWithVariants)?.apply {
    withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
    withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }
}

configure<MavenPublishBaseExtension> {
    configure<PublishingExtension> {
        repositories {
            maven {
                name = "http4kLts"
                url = rootProject.layout.buildDirectory.dir("lts-staging").get().asFile.toURI()
            }
        }

        val enableSigning = project.findProperty("sign") == "true"

        if (enableSigning) {
            apply(plugin = "signing")
            signing {
                val signingKey = project.findProperty("signingKey") as String?
                val signingPassword = project.findProperty("signingPassword") as String?
                useInMemoryPgpKeys(signingKey, signingPassword)
                sign(project.the<PublishingExtension>().publications)
            }

            project.afterEvaluate {
                tasks.withType<PublishToMavenRepository>().configureEach {
                    dependsOn(tasks.withType<Sign>())
                }
            }
        }

        publishToMavenCentral(automaticRelease = false)

        coordinates(mavenGroup, project.name, mavenVersion)

        pom {
            withXml {
                asNode().appendNode("name", project.name)
                asNode().appendNode("description", project.description)
                asNode().appendNode("url", "https://http4k.org")
                asNode().appendNode("developers").apply {
                    metadata.developers
                        .forEach { (name, email) ->
                            appendNode("developer").appendNode("name", name).parent()
                                .appendNode("email", email)
                        }
                }
                asNode().appendNode("scm")
                    .appendNode("url", "https://github.com/http4k/${rootProject.name}").parent()
                    .appendNode("connection", "scm:git:git@github.com:http4k/${rootProject.name}.git").parent()
                    .appendNode("developerConnection", "scm:git:git@github.com:http4k/${rootProject.name}.git")

                asNode().appendNode("licenses").appendNode("license").apply {
                    appendNode("name", license.commonName)
                    appendNode("url", license.url)
                    appendNode("distribution", license.distribution)
                    license.comments?.let { appendNode("comments", it) }
                }
            }

            // replace all runtime dependencies with provided
            withXml {
                asNode()
                    .childrenCalled("dependencies")
                    .flatMap { it.childrenCalled("dependency") }
                    .flatMap { it.childrenCalled("scope") }
                    .forEach { if (it.text() == "runtime") it.setValue("provided") }
            }
        }
    }

}

val releaseVersion = project.findProperty("releaseVersion")?.toString()
val isPrivateRelease = releaseVersion != null && (releaseVersion.endsWith("-ee") || releaseVersion.endsWith("-lts"))

// which suffix goes with which branch is enforced by bin/release_tag.sh
if (isCommercialBranch && releaseVersion != null && !isPrivateRelease) {
    throw GradleException("commercial branch release version must end in -ee or -lts, got $releaseVersion")
}

// the repository is only assigned after task creation, so check it when the task runs
tasks.withType<PublishToMavenRepository>().configureEach {
    doFirst {
        if (repository?.name == "mavenCentral" && (isCommercialBranch || isPrivateRelease)) {
            throw GradleException("Refusing to publish $releaseVersion to Maven Central: EE/LTS artefacts are private-repo only")
        }
    }
}

val cryptoTableFile = layout.projectDirectory.file("src/main/cbom/crypto.json").asFile
val mainSources = layout.projectDirectory.dir("src/main/kotlin").asFile
val cbomModule = CbomModule(mavenGroup, project.name, mavenVersion)

fun cryptoTable() = if (cryptoTableFile.exists()) CryptoTable.parse(cryptoTableFile.readText()) else CryptoTable.NONE

val checkCbom = tasks.register("checkCbom") {
    group = "verification"
    description = "Checks that the crypto algorithm catalogue knows every algorithm the main source names, and that src/main/cbom/crypto.json lists the ones picked at run time."
    inputs.files(cryptoTableFile, mainSources)
    doLast {
        val problems = cbomProblems(cryptoTable(), cryptoSitesIn(mainSources))
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n", "The crypto bill of materials is out of date:\n"))
    }
}

tasks.register("generateCbom") {
    description = "Writes the module's CycloneDX 1.7 crypto bill of materials."
    dependsOn(checkCbom)
    val cbomFile = layout.buildDirectory.file("reports/${project.name}-cbom.json")
    inputs.files(cryptoTableFile, mainSources)
    inputs.property("purl", cbomModule.purl)
    outputs.file(cbomFile)
    doLast {
        val json = cbomJson(cbomModule, cryptoTable(), cryptoSitesIn(mainSources))
        val problems = cbomSchemaProblems(json)
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n", "CBOM fails the CycloneDX 1.7 schema:\n"))
        cbomFile.get().asFile.writeText(json)
    }
}

tasks.named("check") { dependsOn(checkCbom) }

fun Node.childrenCalled(wanted: String) = children()
    .filterIsInstance<Node>()
    .filter {
        val name = it.name()
        (name is QName) && name.localPart == wanted
    }
