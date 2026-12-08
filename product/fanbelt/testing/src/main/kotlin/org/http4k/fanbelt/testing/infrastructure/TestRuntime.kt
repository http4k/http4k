package org.http4k.fanbelt.testing.infrastructure

import io.opentelemetry.api.OpenTelemetry
import org.http4k.core.HttpHandler
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_IMPLEMENTED
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.testing.RecordingEvents
import java.time.Clock
import java.util.Random

/**
 * A deterministic AppRuntime for tests: its time moves only when its [scheduler] moves it.
 */
class TestRuntime(
    override val scheduler: TestScheduler = TestScheduler(),
    override val events: RecordingEvents = RecordingEvents(),
    override val http: HttpHandler = { Response(NOT_IMPLEMENTED) },
    override val openTelemetry: OpenTelemetry = OpenTelemetry.noop(),
) : AppRuntime {
    override val clock: Clock = scheduler.clock
    override val random: Random = Random(0)

    override fun close() {}
}
