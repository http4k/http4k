package org.http4k.fanbelt.testing.infrastructure

import org.http4k.core.Filter

/**
 * Holds each response until the work its request started in the background has run,
 * so the caller sees what a live server would have done by now.
 */
fun WaitForBackgroundWork(scheduler: TestScheduler) = Filter { next -> { next(it).also { scheduler.runUntilIdle() } } }
