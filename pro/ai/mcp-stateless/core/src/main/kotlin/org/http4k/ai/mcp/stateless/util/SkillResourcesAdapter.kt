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
import com.squareup.moshi.Types.getRawType
import com.squareup.moshi.Types.newParameterizedType
import org.http4k.ai.mcp.stateless.model.SkillFile
import org.http4k.ai.mcp.stateless.model.SkillResources
import org.http4k.ai.mcp.stateless.model.SkillResources.Dynamic
import org.http4k.ai.mcp.stateless.model.SkillResources.Files
import java.lang.reflect.Type

internal object SkillResourcesAdapter : JsonAdapter.Factory {
    override fun create(type: Type, annotations: Set<Annotation>, moshi: Moshi) =
        if (SkillResources::class.java.isAssignableFrom(getRawType(type))) SkillResourcesJsonAdapter(moshi) else null
}

internal class SkillResourcesJsonAdapter(moshi: Moshi) : JsonAdapter<SkillResources>() {
    private val files =
        moshi.adapter<List<SkillFile>>(newParameterizedType(List::class.java, SkillFile::class.java))

    override fun fromJson(reader: JsonReader): SkillResources = when (reader.peek()) {
        JsonReader.Token.STRING -> dynamic(reader.nextString())
        else -> Files(files.fromJson(reader) ?: emptyList())
    }

    override fun toJson(writer: JsonWriter, value: SkillResources?) {
        when (value) {
            Dynamic -> writer.value(DYNAMIC)
            is Files -> files.toJson(writer, value.files)
            null -> writer.nullValue()
        }
    }

    private fun dynamic(value: String) =
        if (value == DYNAMIC) Dynamic else throw JsonDataException("unknown skill resources '$value'")
}

private const val DYNAMIC = "dynamic"
