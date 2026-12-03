package org.http4k.internal.cbom

fun cbomProblems(table: CryptoTable, sites: List<CryptoSite>): List<String> =
    unknown(sites) + unpicked(table, sites) + stale(table, sites) +
        unnamedProvider(table, sites) + staleProvider(table, sites) + mixedRunTimeProviders(sites)

private fun unknown(sites: List<CryptoSite>) = sites
    .filter { !it.picksAtRunTime && it.namedAlgorithm() == null }
    .map { "${it.where()} names ${it.algorithm}, which is not in the crypto algorithm catalogue" }

private fun unpicked(table: CryptoTable, sites: List<CryptoSite>) = sites
    .filter { it.picksAtRunTime && table.atRunTime.isEmpty() }
    .map { "${it.where()} picks its algorithm at run time, so src/main/cbom/crypto.json must list the algorithms it can pick under atRunTime" }

private fun stale(table: CryptoTable, sites: List<CryptoSite>) =
    if (table.atRunTime.isNotEmpty() && sites.none(CryptoSite::picksAtRunTime))
        listOf("src/main/cbom/crypto.json lists atRunTime algorithms, but no crypto call picks its algorithm at run time")
    else emptyList()

private fun unnamedProvider(table: CryptoTable, sites: List<CryptoSite>) = sites
    .filter { it.passesProvider && table.provider == null }
    .map { "${it.where()} passes a provider, so src/main/cbom/crypto.json must name it under provider" }

private fun staleProvider(table: CryptoTable, sites: List<CryptoSite>) =
    if (table.provider != null && sites.none(CryptoSite::passesProvider))
        listOf("src/main/cbom/crypto.json names a provider, but no crypto call passes one")
    else emptyList()

private fun mixedRunTimeProviders(sites: List<CryptoSite>) = sites
    .filter(CryptoSite::picksAtRunTime)
    .takeIf { runTime -> runTime.map(CryptoSite::passesProvider).distinct().size > 1 }
    ?.let { runTime ->
        listOf(
            "The run-time crypto calls mix the JDK and a passed provider, so the CBOM cannot tell which one provides the atRunTime algorithms: " +
                runTime.joinToString(", ") { it.where() }
        )
    }
    .orEmpty()

private fun CryptoSite.where() = "$file:$line $call"
