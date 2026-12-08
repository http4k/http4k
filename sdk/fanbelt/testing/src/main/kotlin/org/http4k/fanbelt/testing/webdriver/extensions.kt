package org.http4k.fanbelt.testing.webdriver

import org.http4k.core.HttpHandler
import org.http4k.core.then
import org.http4k.fanbelt.testing.Verdict
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.fanbelt.testing.infrastructure.WaitForBackgroundWork
import org.http4k.fanbelt.testing.refusedBy
import org.http4k.fanbelt.testing.shownAs
import org.http4k.webdriver.datastar.DatastarPlugin
import org.http4k.webdriver.datastar.DatastarWebDriver
import org.openqa.selenium.By

fun HttpHandler.asFanbeltWebDriver(
    scheduler: TestScheduler,
    plugins: List<DatastarPlugin> = emptyList()
) = DatastarWebDriver(WaitForBackgroundWork(scheduler).then(this), scheduler.clock, plugins = plugins)

fun DatastarWebDriver.verdictAt(error: By): Verdict {
    actions().lastOrNull()?.status?.let { refusedBy(it.code) }?.let { return it }
    return shownAs(findElements(error).map { it.text })
}
