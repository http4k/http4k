/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.postbox.processing

import dev.forkhandles.time.FixedTimeSource
import java.time.Duration
import java.time.Instant
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.TimeUnit

class TestExecutionContext(private val timeSource: FixedTimeSource, private val maxTicks: Int = 10) : ExecutionContext {
    private var ticks = 0
    override fun stop(): Boolean = true

    override fun isRunning() = ticks < maxTicks

    override fun pause(duration: Duration) {
        ticks++
        timeSource.tick(duration)
        println("ts=${timeSource()}")
    }

    override fun start(runnable: Runnable) {
        DirectExecutor.execute(runnable)
    }

    override fun currentTime(): Instant = timeSource()

    companion object {
        object DirectExecutor : AbstractExecutorService() {
            override fun execute(command: Runnable) {
                command.run()
            }

            override fun shutdown() {}
            override fun shutdownNow(): MutableList<Runnable> = mutableListOf()
            override fun isShutdown(): Boolean = false
            override fun isTerminated(): Boolean = false
            override fun awaitTermination(timeout: Long, unit: TimeUnit): Boolean = true
        }
    }
}
