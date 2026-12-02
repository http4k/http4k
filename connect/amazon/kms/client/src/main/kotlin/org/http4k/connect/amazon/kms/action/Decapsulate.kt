package org.http4k.connect.amazon.kms.action

import org.http4k.connect.Http4kConnectAction
import org.http4k.connect.amazon.core.model.KMSKeyId
import org.http4k.connect.amazon.kms.KMSAction
import org.http4k.connect.amazon.kms.model.EncapsulationAlgorithm
import org.http4k.connect.model.Base64Blob
import se.ansman.kotshi.JsonSerializable

@Http4kConnectAction
@JsonSerializable
data class Decapsulate(
    val KeyId: KMSKeyId,
    val SharedSecretCiphertextBlob: Base64Blob,
    val EncapsulationAlgorithm: EncapsulationAlgorithm,
    val GrantTokens: List<String>? = null
) : KMSAction<Decapsulated>(Decapsulated::class)

@JsonSerializable
data class Decapsulated(
    val KeyId: KMSKeyId,
    val SharedSecret: Base64Blob,
    val EncapsulationAlgorithm: EncapsulationAlgorithm
)
