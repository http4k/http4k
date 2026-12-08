description = "http4k Fanbelt on MySQL: table DDL, document SQL and write locking"

plugins {
    id("org.http4k.default-license")
}

dependencies {
    api(project(":http4k-fanbelt"))
    api(libs.mysql.connector.j)

    testFixturesApi(libs.testcontainers.mysql)
    testFixturesApi(testFixtures(project(":http4k-fanbelt")))
}

// TODO move to www repo
//tasks.test {
//    inputs.file("../docs/reference.md").withPathSensitivity(PathSensitivity.RELATIVE)
//}
