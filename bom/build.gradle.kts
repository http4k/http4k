

description = "http4k Bill Of Materials (BOM)"

plugins {
    id("org.http4k.default-license")
}

val excluded = setOf("http4k-tools", "http4k-incubator-ai-client", "http4k-incubator-db", "http4k-storyboard")
dependencies {
    constraints {
        rootProject.subprojects
            .asSequence()
            .filter { it.name != project.name }
            .filter { shouldBePublished(it) }
            .filterNot { excluded.contains(it.name) }
            .sortedBy { it.name }
            .toList()
            .forEach { api(project(it.path)) }
    }
}

fun shouldBePublished(p: Project) = setOf(
    "example",
    "test-function",
    "integration-test",
).none { p.name.contains(it) }
