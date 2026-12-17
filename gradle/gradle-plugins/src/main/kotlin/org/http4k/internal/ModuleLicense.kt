package org.http4k.internal

import gradle.kotlin.dsl.accessors._f31bd92cf64f70338e03536567987a5f.sourceSets
import org.cyclonedx.Version
import org.cyclonedx.generators.BomGeneratorFactory
import org.cyclonedx.gradle.CyclonedxDirectTask
import org.cyclonedx.model.LicenseChoice
import org.cyclonedx.model.license.Expression
import org.cyclonedx.parsers.JsonParser
import org.gradle.api.Project
import org.gradle.api.tasks.bundling.Jar
import org.gradle.kotlin.dsl.named

enum class SpdxLicense(val id: String, val url: String) {
    Apache2("Apache-2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
    Http4kCommercial("LicenseRef-http4k-Commercial", "https://http4k.org/commercial-license")
}

enum class ModuleLicense(
    val commonName: String,
    val url: String,
    val licenseDir: String,
    val distribution: String,
    val spdx: List<SpdxLicense>,
    val comments: String? = null
) {
    Apache2(
        "Apache-2.0",
        "https://www.apache.org/licenses/LICENSE-2.0",
        ".",
        "repo",
        listOf(SpdxLicense.Apache2)
    ),
    Http4kCommercial(
        "http4k Commercial License",
        "https://http4k.org/commercial-license",
        "./pro",
        "manual",
        listOf(SpdxLicense.Http4kCommercial),
        "Use requires a valid http4k commercial subscription."
    ),
    Http4kEE(
        "http4k Commercial License",
        "https://http4k.org/commercial-license",
        ".",
        "manual",
        listOf(SpdxLicense.Http4kCommercial, SpdxLicense.Apache2),
        "Use requires a valid http4k Enterprise Edition subscription. Contains portions licensed under Apache-2.0 - see LICENSE-APACHE and NOTICE."
    );

    val spdxExpression get() = spdx.joinToString(" AND ") { it.id }

    val bundleLicense get() = spdx.joinToString(",") { "${it.id};link=\"${it.url}\"" }
}

private val LICENSE_FILES = listOf("LICENSE", "LICENSE-APACHE", "NOTICE")

fun Project.applyLicense(license: ModuleLicense) {
    tasks.named<Jar>("jar") {
        from(rootProject.file(license.licenseDir).absolutePath) {
            include(LICENSE_FILES)
        }
        manifest {
            attributes(mapOf("Bundle-License" to license.bundleLicense))
        }
    }

    // the plugin sets only the licence of the SBOM document, so the module's own licence is written in afterwards
    tasks.named<CyclonedxDirectTask>("cyclonedxDirectBom") {
        val sbom = jsonOutput
        doLast {
            val file = sbom.get().asFile
            val bom = JsonParser().parse(file)
            bom.metadata.component.licenses = LicenseChoice().apply { expression = Expression(license.spdxExpression) }
            file.writeText(BomGeneratorFactory.createJson(Version.fromVersionString(bom.specVersion), bom).toJsonString())
        }
    }

    tasks.named<Jar>("sourcesJar") {
        from(sourceSets.named("main").get().allSource)
        from(rootProject.file(license.licenseDir).absolutePath) {
            include(LICENSE_FILES)
        }
        archiveClassifier.set("sources")
    }
}
