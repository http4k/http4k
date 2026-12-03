package org.http4k.internal.cbom

import org.http4k.format.Moshi

data class CryptoTable(val atRunTime: List<CryptoAlgorithm>, val provider: String? = null) {
    companion object {
        val NONE = CryptoTable(emptyList())

        fun parse(json: String) = Moshi.asA<TableJson>(json).let {
            CryptoTable(it.atRunTime.map(CryptoAlgorithm::named), it.provider)
        }
    }
}

private data class TableJson(val atRunTime: List<String> = emptyList(), val provider: String? = null)
