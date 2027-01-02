/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.util

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.Types.newParameterizedType
import org.http4k.ai.mcp.stateless.protocol.messages.McpElicitation
import java.lang.reflect.Type

/**
 * Reads `inputResponses`, dropping any entry that is not an elicitation result instead of failing the request.
 */
internal object InputResponsesAdapter : JsonAdapter.Factory {
    private val inputResponses =
        newParameterizedType(Map::class.java, String::class.java, McpElicitation.Result::class.java)

    override fun create(type: Type, annotations: Set<Annotation>, moshi: Moshi) =
        if (Types.equals(type, inputResponses)) InputResponsesJsonAdapter(moshi).nullSafe() else null
}

internal class InputResponsesJsonAdapter(moshi: Moshi) : JsonAdapter<Map<String, McpElicitation.Result>>() {
    private val result = moshi.adapter(McpElicitation.Result::class.java)

    override fun fromJson(reader: JsonReader): Map<String, McpElicitation.Result> {
        val entries = mutableMapOf<String, McpElicitation.Result>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            resultOrNull(reader.readJsonValue())?.let { entries[key] = it }
        }
        reader.endObject()
        return entries
    }

    override fun toJson(writer: JsonWriter, value: Map<String, McpElicitation.Result>?) {
        writer.beginObject()
        value.orEmpty().forEach { (key, response) -> result.toJson(writer.name(key), response) }
        writer.endObject()
    }

    private fun resultOrNull(value: Any?) =
        try {
            result.fromJsonValue(value)
        } catch (_: JsonDataException) {
            null
        }
}
