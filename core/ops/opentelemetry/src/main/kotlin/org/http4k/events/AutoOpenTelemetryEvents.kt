package org.http4k.events

import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.common.AttributesBuilder
import io.opentelemetry.api.logs.LoggerProvider
import io.opentelemetry.api.logs.Severity
import io.opentelemetry.api.trace.Span
import io.opentelemetry.context.Context
import org.http4k.format.AutoMarshallingJson
import org.http4k.format.JsonType

/**
 * Bridges http4k Events to OpenTelemetry. When there is an active span, events are emitted as
 * span events (visible inline on the span in OTel backends). Otherwise, falls back to log records.
 * An event that nothing would record, because its span isn't recording or logs go nowhere, is not marshalled.
 */
fun <NODE : Any> AutoOpenTelemetryEvents(
    json: AutoMarshallingJson<NODE>,
    openTelemetry: OpenTelemetry = GlobalOpenTelemetry.get()
): Events {
    val logger = openTelemetry.logsBridge.get("http4k")
    val logged = openTelemetry.logsBridge !== LoggerProvider.noop()

    return object : Events {
        override fun invoke(event: Event) {
            val unwrapped = when (event) {
                is MetadataEvent -> event.event
                else -> event
            }
            val span = Span.current()
            when {
                span.spanContext.isValid -> if (span.isRecording) span.addEvent(unwrapped.javaClass.simpleName, attributesOf(json, event, unwrapped))

                logged -> logger.logRecordBuilder()
                    .setContext(Context.current())
                    .setAllAttributes(attributesOf(json, event, unwrapped))
                    .setSeverity(if (unwrapped is Event.Companion.Error) Severity.ERROR else Severity.INFO)
                    .emit()
            }
        }
    }
}

private fun <NODE : Any> attributesOf(json: AutoMarshallingJson<NODE>, event: Event, unwrapped: Event): Attributes {
    val attrs = Attributes.builder()
    json.fields(json.asJsonObject(unwrapped)).forEach { (key, value) -> addTypedAttribute(json, attrs, key, value) }
    (event as? MetadataEvent)?.metadata?.forEach { (key, metaValue) -> attrs.put(AttributeKey.stringKey(key), metaValue.toString()) }
    return attrs.build()
}

private fun <NODE : Any> addTypedAttribute(
    json: AutoMarshallingJson<NODE>,
    attrs: AttributesBuilder,
    key: String,
    value: NODE
) {
    when (json.typeOf(value)) {
        JsonType.String -> attrs.put(AttributeKey.stringKey(key), json.text(value))
        JsonType.Integer -> attrs.put(AttributeKey.longKey(key), json.integer(value))
        JsonType.Number -> attrs.put(AttributeKey.doubleKey(key), json.decimal(value).toDouble())
        JsonType.Boolean -> attrs.put(AttributeKey.booleanKey(key), json.bool(value))
        JsonType.Null -> {}
        JsonType.Object -> json.fields(value).forEach { (k, v) -> addTypedAttribute(json, attrs, "$key.$k", v) }
        JsonType.Array -> attrs.put(AttributeKey.stringKey(key), json.compact(value))
    }
}
