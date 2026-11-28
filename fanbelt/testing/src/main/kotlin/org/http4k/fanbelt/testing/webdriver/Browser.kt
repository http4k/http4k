package org.http4k.fanbelt.testing.webdriver

import dev.forkhandles.time.DeterministicScheduler
import org.http4k.core.HttpHandler
import org.http4k.core.Request
import org.http4k.fanbelt.testing.Verdict
import org.http4k.fanbelt.testing.refusedBy
import org.http4k.fanbelt.testing.shownAs
import org.http4k.webdriver.datastar.DatastarPlugin
import org.http4k.webdriver.datastar.DatastarWebDriver
import org.openqa.selenium.By

fun HttpHandler.toFanBeltBrowser(
    scheduler: DeterministicScheduler,
    plugins: List<DatastarPlugin> = emptyList()
) = DatastarWebDriver(
    { request: Request -> this(request).also { scheduler.runUntilIdle() } }, scheduler.toClock(), plugins = plugins,
)

fun DatastarWebDriver.verdictAt(error: By): Verdict {
    actions().lastOrNull()?.status?.let { refusedBy(it.code) }?.let { return it }
    return shownAs(findElements(error).map { it.text })
}
