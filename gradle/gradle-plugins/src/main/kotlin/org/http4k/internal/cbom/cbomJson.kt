package org.http4k.internal.cbom

import org.cyclonedx.Version.VERSION_17
import org.cyclonedx.generators.BomGeneratorFactory
import org.cyclonedx.model.Bom
import org.cyclonedx.model.BomReference
import org.cyclonedx.model.Component
import org.cyclonedx.model.Dependency
import org.cyclonedx.model.Metadata
import org.cyclonedx.model.component.crypto.AlgorithmProperties
import org.cyclonedx.model.component.crypto.CryptoProperties
import org.cyclonedx.model.component.crypto.ProtocolProperties
import org.cyclonedx.model.component.crypto.enums.AssetType.ALGORITHM
import org.cyclonedx.model.component.crypto.enums.AssetType.PROTOCOL
import org.cyclonedx.parsers.JsonParser
import java.util.UUID

data class CbomModule(val group: String, val name: String, val version: String) {
    val purl = "pkg:maven/$group/$name@$version"
}

private const val JDK = "jdk"

fun cbomJson(module: CbomModule, table: CryptoTable, sites: List<CryptoSite>): String =
    BomGeneratorFactory.createJson(VERSION_17, cbom(module, table, sites)).toJsonString()

fun cbomSchemaProblems(json: String): List<String> =
    JsonParser().validate(json, VERSION_17).map { it.message.orEmpty() }

private fun cbom(module: CbomModule, table: CryptoTable, sites: List<CryptoSite>) = Bom().apply {
    serialNumber = "urn:uuid:${UUID.nameUUIDFromBytes(module.purl.toByteArray())}"
    version = 1
    metadata = Metadata().apply {
        timestamp = null
        component = module.toComponent()
    }
    val providers = providersOf(table, sites)
    val algorithms = CryptoAlgorithm.entries.filter { algorithm -> providers.any { algorithm in it.algorithms } }
    components = providers.map { it.component } + algorithms.map { it.toComponent() }
    dependencies = listOf(
        Dependency(module.purl).apply {
            dependencies = (providers.map { it.component.bomRef } + algorithms.map { it.bomRef }).map(::Dependency)
        }
    ) + providers.map { provider ->
        Dependency(provider.component.bomRef).apply { provides = provider.algorithms.map { BomReference(it.bomRef) } }
    }
}

private data class CryptoProvider(val component: Component, val algorithms: List<CryptoAlgorithm>)

private fun providersOf(table: CryptoTable, sites: List<CryptoSite>) = listOfNotNull(
    CryptoProvider(jdk(), algorithmsUsedBy(table, sites.filterNot(CryptoSite::passesProvider))),
    table.provider?.let { CryptoProvider(library(it), algorithmsUsedBy(table, sites.filter(CryptoSite::passesProvider))) }
).filter { it.algorithms.isNotEmpty() }

private fun algorithmsUsedBy(table: CryptoTable, sites: List<CryptoSite>) = CryptoAlgorithm.entries.filter { algorithm ->
    sites.any { it.namedAlgorithm() == algorithm } || (algorithm in table.atRunTime && sites.any(CryptoSite::picksAtRunTime))
}

private fun library(packageUrl: String) = Component().apply {
    val (libraryGroup, libraryName) = packageUrl.removePrefix("pkg:maven/").substringBefore("@").split("/")
    type = Component.Type.LIBRARY
    bomRef = packageUrl
    isExternal = true
    group = libraryGroup
    name = libraryName
    purl = packageUrl
}

private fun CbomModule.toComponent() = Component().apply {
    type = Component.Type.LIBRARY
    bomRef = this@toComponent.purl
    group = this@toComponent.group
    name = this@toComponent.name
    version = this@toComponent.version
    purl = this@toComponent.purl
}

private fun jdk() = Component().apply {
    type = Component.Type.PLATFORM
    bomRef = JDK
    name = "Java SE platform (JCA/JSSE providers)"
    description = "The JDK at run time. Its configured security providers implement every algorithm that this module names."
    isExternal = true
}

private fun CryptoAlgorithm.toComponent() = Component().apply {
    type = Component.Type.CRYPTOGRAPHIC_ASSET
    bomRef = this@toComponent.bomRef
    name = cbomName
    cryptoProperties = when (val kind = kind) {
        is Algorithm -> CryptoProperties().apply {
            assetType = ALGORITHM
            oid = this@toComponent.oid
            algorithmProperties = AlgorithmProperties().apply {
                primitive = kind.primitive
                cryptoFunctions = kind.functions
                algorithmFamily = kind.family
                parameterSetIdentifier = kind.parameterSet
            }
        }

        is Protocol -> CryptoProperties().apply {
            assetType = PROTOCOL
            oid = this@toComponent.oid
            protocolProperties = ProtocolProperties().apply { type = kind.type }
        }
    }
}
