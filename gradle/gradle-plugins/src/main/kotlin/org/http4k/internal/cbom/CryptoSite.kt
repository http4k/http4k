package org.http4k.internal.cbom

import java.io.File

data class CryptoSite(
    val file: String,
    val line: Int,
    val call: String,
    val algorithm: String?,
    val passesProvider: Boolean = false
) {
    val picksAtRunTime = algorithm == null

    fun namedAlgorithm() = algorithm?.let(CryptoAlgorithm::withJdkName)
}

private val jcaFactories = listOf(
    "MessageDigest", "Mac", "Signature", "Cipher", "KeyPairGenerator", "KeyFactory", "KeyAgreement",
    "KEM", "SecretKeyFactory", "KeyGenerator", "SSLContext", "SecureRandom"
)

private val callStart = Regex(
    """\b(?:${jcaFactories.joinToString("|")})\.getInstance(?:Strong)?\(|\b(?:SecureRandom|SecretKeySpec|SslContextFactory\.(?:Server|Client))\("""
)

private val literal = Regex(""""([^"$\\]*)"""")

fun cryptoSitesIn(sourceRoot: File): List<CryptoSite> = sourceRoot.walkTopDown()
    .filter { it.isFile && it.extension in setOf("kt", "java") }
    .sortedBy { it.relativeTo(sourceRoot).invariantSeparatorsPath }
    .flatMap { cryptoSitesIn(it.relativeTo(sourceRoot).invariantSeparatorsPath, it.readText()) }
    .toList()

fun cryptoSitesIn(file: String, source: String): List<CryptoSite> = callStart.findAll(source)
    .map { start ->
        val call = normalised(source.substring(start.range.first, closingParenthesis(source, start.range.last) + 1))
        CryptoSite(
            file,
            lineOf(source, start.range.first),
            call,
            literal.find(call)?.groupValues?.get(1) ?: jdkDefaultIn(call),
            call.contains(".getInstance(") && hasSecondArgument(call, call.indexOf('(') + 1)
        )
    }
    .toList()

private fun jdkDefaultIn(call: String) = when {
    call.startsWith("SecureRandom(") || call.startsWith("SecureRandom.getInstanceStrong(") -> "SecureRandom"
    call.startsWith("SslContextFactory.") -> "TLS"
    else -> null
}

private tailrec fun hasSecondArgument(call: String, index: Int, depth: Int = 1, inString: Boolean = false): Boolean = when {
    index >= call.length || depth == 0 -> false
    inString -> hasSecondArgument(call, index + 1, depth, call[index] != '"' || call[index - 1] == '\\')
    call[index] == '"' -> hasSecondArgument(call, index + 1, depth, true)
    call[index] == '(' -> hasSecondArgument(call, index + 1, depth + 1)
    call[index] == ')' -> hasSecondArgument(call, index + 1, depth - 1)
    call[index] == ',' && depth == 1 -> true
    else -> hasSecondArgument(call, index + 1, depth)
}

private fun closingParenthesis(source: String, open: Int): Int {
    tailrec fun scan(index: Int, depth: Int, inString: Boolean): Int = when {
        index >= source.length -> source.length - 1
        inString -> scan(index + 1, depth, source[index] != '"' || source[index - 1] == '\\')
        source[index] == '"' -> scan(index + 1, depth, true)
        source[index] == '(' -> scan(index + 1, depth + 1, false)
        source[index] == ')' && depth == 1 -> index
        source[index] == ')' -> scan(index + 1, depth - 1, false)
        else -> scan(index + 1, depth, false)
    }
    return scan(open, 0, false)
}

private fun normalised(call: String) = call
    .replace(Regex("""\s+"""), " ")
    .replace(Regex("""\( """), "(")
    .replace(Regex(""",? \)"""), ")")

private fun lineOf(source: String, index: Int) = source.substring(0, index).count { it == '\n' } + 1
