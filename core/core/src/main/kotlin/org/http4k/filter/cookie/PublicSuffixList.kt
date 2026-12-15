package org.http4k.filter.cookie

import java.io.Reader
import java.net.IDN

/**
 * The rules of a Public Suffix List file
 */
internal class PublicSuffixList(reader: Reader) : (String) -> Boolean {
    private val rules = reader.useLines { lines ->
        lines.map { it.trim().substringBefore(' ') }
            .filterNot { it.isEmpty() || it.startsWith("//") }
            .map { IDN.toASCII(it, IDN.ALLOW_UNASSIGNED).lowercase() }
            .toSet()
    }

    override fun invoke(domain: String) = "!$domain" !in rules &&
        (domain in rules || "*.${domain.substringAfter('.')}" in rules || !domain.contains("."))
}
