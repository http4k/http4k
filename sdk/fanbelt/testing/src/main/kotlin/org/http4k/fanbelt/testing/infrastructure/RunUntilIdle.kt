package org.http4k.fanbelt.testing.infrastructure

import org.http4k.core.Filter

/**
 * Runs the scheduler until idle after each request, so the work a request starts has finished before the caller looks.
 */
fun RunUntilIdle(scheduler: TestScheduler) = Filter { next -> { next(it).also { scheduler.runUntilIdle() } } }
