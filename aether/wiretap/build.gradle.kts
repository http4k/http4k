description = "http4k Wiretap: See everything. Break anything."

plugins {
    id("org.http4k.pro")
}

dependencies {
    api(project(":http4k-core"))
    api(project(":http4k-ai-mcp-testing"))
    api(project(":http4k-api-openapi"))
    api(project(":http4k-format-moshi"))
    api(project(":http4k-ops-micrometer"))
    api(project(":http4k-ops-opentelemetry"))
    api(project(":http4k-realtime-core"))
    api(project(":http4k-template-freemarker"))
    api(project(":http4k-testing-chaos"))
    api(project(":http4k-web-datastar"))
    api(libs.jsoup)

    implementation(project(":http4k-ai-a2a-client"))
    implementation(project(":http4k-ai-a2a-sdk"))
    implementation(libs.junit.jupiter.api)

    testImplementation(project(":http4k-testing-approval"))
    testImplementation(project(":http4k-testing-hamkrest"))
    testImplementation(project(":http4k-server-jetty"))
    testImplementation(project(":http4k-server-helidon"))

    testImplementation(testFixtures(project(":http4k-core")))
    testImplementation(testFixtures(project(":http4k-ops-opentelemetry")))
}
