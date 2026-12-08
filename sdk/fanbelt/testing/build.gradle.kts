description = "http4k Fanbelt testing: drive an app through an emulated or real browser"

plugins {
    id("org.http4k.default-license")
}

dependencies {
    api(project(":http4k-fanbelt"))
    api(libs.time4k)
    api(project(":http4k-testing-webdriver-datastar"))
    api(project(":http4k-testing-playwright"))
    api(project(":http4k-testing-tracerbullet"))
    api(libs.junit.jupiter.api)
    api(libs.hamkrest)

    testImplementation(project(":http4k-server-jetty"))
    testImplementation(project(":http4k-testing-approval"))
    testImplementation(testFixtures(project(":http4k-core")))
    testImplementation(testFixtures(project(":http4k-fanbelt")))
}
