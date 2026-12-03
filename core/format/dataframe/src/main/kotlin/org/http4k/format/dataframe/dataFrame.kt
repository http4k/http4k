package org.http4k.format.dataframe

import org.http4k.core.Body
import org.http4k.core.HttpMessage
import org.http4k.lens.ContentNegotiation
import org.http4k.lens.binary
import org.jetbrains.kotlinx.dataframe.api.cast

/**
 * Construct Lens to extract DataFrame from the body of the message
 */
fun Body.Companion.dataFrame(
    format: DataFrameFormat,
    description: String? = null,
    contentNegotiation: ContentNegotiation = ContentNegotiation.None
) = binary(format.contentType, description, contentNegotiation).map(format)

/**
 * Read a DataFrame from the body of the message
 */
fun HttpMessage.dataFrame(options: DataFrameFormat) =
    Body.dataFrame(options).toLens()(this)

/**
 * Read a DataFrame from the body of the message as CSV and auto-cast it to the known schema
 */
inline fun <reified T> HttpMessage.dataFrameCsv(frame: CSV = CSV()) = dataFrame(frame).cast<T>()

/**
 * Read a DataFrame from the body of the message as JSON and auto-cast it to the known schema
 */
inline fun <reified T> HttpMessage.dataFrameJson(frame: JSON = JSON()) = dataFrame(frame).cast<T>()
