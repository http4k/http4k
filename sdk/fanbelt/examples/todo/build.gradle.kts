plugins {
    id("org.http4k.conventions")
}

dependencies {
    api(project(":http4k-fanbelt"))
    api(project(":http4k-template-handlebars"))
    api(project(":http4k-config"))
    api(project(":http4k-server-jetty"))
    api(project(":http4k-compression"))
    api(project(":http4k-fanbelt-jooq"))
    api(project(":http4k-fanbelt-postgres"))
    testFixturesApi(project(":http4k-fanbelt-testing"))
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(testFixtures(project(":http4k-core")))
}

tasks.register<JavaExec>("run") {
    group = "application"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "todo.MainKt"
}

tasks.register<JavaExec>("runSql") {
    group = "application"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "todo.SqlMainKt"
}
