description = "http4k Fanbelt on Postgres: table DDL, write locking and a backplane transport"

plugins {
    id("org.http4k.default-license")
}

dependencies {
    api(project(":http4k-fanbelt"))
    api(libs.postgresql)

    testFixturesApi(libs.testcontainers.postgresql)
    testFixturesApi(testFixtures(project(":http4k-fanbelt")))

    testImplementation(testFixtures(project(":http4k-fanbelt")))
}

tasks.test {
    inputs.file("../docs/reference.md").withPathSensitivity(PathSensitivity.RELATIVE)
}
