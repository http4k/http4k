package org.http4k.fanbelt.testing.playwright

import com.microsoft.playwright.Page
import com.microsoft.playwright.Response
import com.microsoft.playwright.TimeoutError
import dev.forkhandles.time.DeterministicScheduler
import org.http4k.config.Environment
import org.http4k.core.cookie.Cookie
import org.http4k.fanbelt.infrastructure.FanbeltSettings.FANBELT_STREAM_KEEPALIVE
import org.http4k.fanbelt.testing.Verdict
import org.http4k.fanbelt.testing.refusedBy
import org.http4k.fanbelt.testing.shown
import org.http4k.fanbelt.testing.shownAs
import org.http4k.playwright.Http4kBrowser
import org.http4k.playwright.HttpPage
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread
import com.microsoft.playwright.options.Cookie as PlaywrightCookie

fun Http4kBrowser.newPage(cookie: Cookie): HttpPage = newPage().apply {
    context().addCookies(listOf(PlaywrightCookie(cookie.name, cookie.value).setUrl(baseUri.toString())))
}

/**
 * Runs an action that posts, and returns once Datastar has applied its response to the page.
 */
fun Page.posting(action: () -> Unit): Response {
    evaluate(AWAIT_NEXT_FETCH)
    val response = waitForResponse(::isPost, action)
    response.finished()
    evaluate("() => window.fanbeltFetched")
    return response
}

fun Page.verdictAt(error: String, action: () -> Unit): Verdict {
    refusedBy(posting(action).status())?.let { return it }
    return shownAs(locator(error).allInnerTexts())
}

fun Page.navigates(error: String, to: String, action: () -> Unit): Verdict {
    val from = url()
    refusedBy(waitForResponse(::isPost, action).status())?.let { return it }
    return try {
        waitForURL({ it != from && it.endsWith(to) }, Page.WaitForURLOptions().setTimeout(1000.0))
        Verdict.Accepted
    } catch (_: TimeoutError) {
        Verdict.Rejected(shown(locator(error).allInnerTexts()))
    }
}

fun DeterministicScheduler.noticeClosedTabs() = repeat(3) {
    Thread.sleep(20)
    tick(FANBELT_STREAM_KEEPALIVE(Environment.EMPTY))
}

fun DeterministicScheduler.pumping(): AutoCloseable {
    val pumping = AtomicBoolean(true)
    val pump = thread(isDaemon = true, name = "deterministic-scheduler-pump") {
        while (pumping.get()) {
            runUntilIdle()
            LockSupport.parkNanos(MILLISECONDS.toNanos(1))
        }
    }
    return AutoCloseable {
        pumping.set(false)
        pump.join()
    }
}

// Datastar reports each fetch's end once its patches are applied; the page's stream started earlier, so it's ignored.
private const val AWAIT_NEXT_FETCH = """() => {
    const started = new Set()
    window.fanbeltFetched = new Promise((done, failed) => {
        const timeout = setTimeout(() => failed(new Error("no Datastar fetch finished within 5s")), 5000)
        const seen = e => {
            if (e.detail.type === "started") started.add(e.detail.el)
            else if (e.detail.type === "finished" && started.has(e.detail.el)) {
                document.removeEventListener("datastar-fetch", seen)
                clearTimeout(timeout)
                requestAnimationFrame(() => done())
            }
        }
        document.addEventListener("datastar-fetch", seen)
    })
}"""

private fun isPost(response: Response) = response.request().method() == "POST"
