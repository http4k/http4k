package org.http4k.metrics

import org.http4k.filter.SseTransactionLabeler

data class SseMetricsDefaults(
    val counterDescription: Pair<String, String>,
    val timerDescription: Pair<String, String>,
    val labeler: SseTransactionLabeler
) {
    companion object {
        private val notAlphaNumUnderscore = "[^a-zA-Z0-9_]".toRegex()
        private val urlTemplates = "\\{(.+):.+}".toRegex()

        private fun String.replaceRegexes() = replace(urlTemplates, "$1")

        val server = SseMetricsDefaults(
            "http.server.request.count" to "Total number of server requests",
            "http.server.request.latency" to "Timing of server requests"
        ) {
            it.copy(
                labels = mapOf(
                    "method" to it.request.method.toString(),
                    "status" to it.response.status.code.toString(),
                    "path" to it.routingGroup.replace('/', '_').replaceRegexes().replace('.', '_')
                        .replace(notAlphaNumUnderscore, "")
                )
            )
        }
    }
}
