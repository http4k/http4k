package org.http4k.connect.amazon.kms

import org.http4k.connect.amazon.AwsJsonFake
import org.http4k.connect.amazon.JsonError
import org.http4k.connect.amazon.core.model.ARN
import org.http4k.connect.amazon.core.model.AwsAccount
import org.http4k.connect.amazon.core.model.AwsService
import org.http4k.connect.amazon.core.model.KMSKeyId
import org.http4k.connect.amazon.core.model.Region
import org.http4k.connect.amazon.kms.KMSKeySpec.Companion.KMS_KEY_SPECS
import org.http4k.connect.amazon.kms.KMSSigningAlgorithm.Companion.KMS_ALGORITHMS
import org.http4k.connect.amazon.kms.action.CreateKey
import org.http4k.connect.amazon.kms.action.Decapsulate
import org.http4k.connect.amazon.kms.action.Decapsulated
import org.http4k.connect.amazon.kms.action.Decrypt
import org.http4k.connect.amazon.kms.action.Decrypted
import org.http4k.connect.amazon.kms.action.DescribeKey
import org.http4k.connect.amazon.kms.action.Encapsulate
import org.http4k.connect.amazon.kms.action.Encapsulated
import org.http4k.connect.amazon.kms.action.Encrypt
import org.http4k.connect.amazon.kms.action.Encrypted
import org.http4k.connect.amazon.kms.action.GetPublicKey
import org.http4k.connect.amazon.kms.action.KeyCreated
import org.http4k.connect.amazon.kms.action.KeyDeletionSchedule
import org.http4k.connect.amazon.kms.action.KeyDescription
import org.http4k.connect.amazon.kms.action.KeyList
import org.http4k.connect.amazon.kms.action.ListKeys
import org.http4k.connect.amazon.kms.action.PublicKey
import org.http4k.connect.amazon.kms.action.ScheduleKeyDeletion
import org.http4k.connect.amazon.kms.action.Sign
import org.http4k.connect.amazon.kms.action.Signed
import org.http4k.connect.amazon.kms.action.Verify
import org.http4k.connect.amazon.kms.action.VerifyResult
import org.http4k.connect.amazon.kms.model.EncryptionAlgorithm
import org.http4k.connect.amazon.kms.model.KeyEntry
import org.http4k.connect.amazon.kms.model.KeyMetadata
import org.http4k.connect.amazon.kms.model.KeySpec
import org.http4k.connect.amazon.kms.model.KeySpec.Companion.SYMMETRIC_DEFAULT
import org.http4k.connect.amazon.kms.model.KeyUsage
import org.http4k.connect.amazon.kms.model.MessageType
import org.http4k.connect.amazon.kms.model.MessageType.Companion.DIGEST
import org.http4k.connect.amazon.kms.model.MessageType.Companion.EXTERNAL_MU
import org.http4k.connect.amazon.kms.model.MessageType.Companion.RAW
import org.http4k.connect.amazon.kms.model.SigningAlgorithm
import org.http4k.connect.model.Base64Blob
import org.http4k.connect.model.Timestamp
import org.http4k.connect.storage.Storage
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.util.Hex
import java.security.Provider
import java.security.SecureRandom
import kotlin.byteArrayOf

@Suppress("DEPRECATION")
fun AwsJsonFake.createKey(keys: Storage<StoredCMK>, crypto: Provider, random: SecureRandom) = route<CreateKey> {
    val keyId = byteArrayOf(8).also(random::nextBytes).let(Hex::hex).let(KMSKeyId::parse)
    val keySpec = it.KeySpec ?: SYMMETRIC_DEFAULT
    val spec = KMS_KEY_SPECS[keySpec] ?: return@route unsupported(keySpec)
    val keyPair = spec.keyPair(crypto, random)

    val storedCMK = StoredCMK(
        keyId = keyId,
        arn = keyId.toArn(),
        keyUsage = it.KeyUsage ?: KeyUsage.ENCRYPT_DECRYPT,
        keySpec = keySpec,
        publicKeyContent = keyPair?.public?.let { key ->
            EncryptionKeyContent(key.format, Base64Blob.encode(key.encoded))
        },
        privateKeyContent = keyPair?.private?.let { key ->
            EncryptionKeyContent(key.format, Base64Blob.encode(key.encoded))
        }
    )

    keys[storedCMK.arn.value] = storedCMK

    KeyCreated(storedCMK.metadata())
}

fun AwsJsonFake.listKeys(keys: Storage<StoredCMK>) = route<ListKeys> {
    KeyList(
        keys.keySet("")
            .mapNotNull { keys[it] }
            .map { KeyEntry(it.keyId, it.arn) }
    )
}

fun AwsJsonFake.describeKey(keys: Storage<StoredCMK>) = route<DescribeKey> { req ->
    keys[req.KeyId.toArn().value]?.let {
        KeyDescription(it.metadata())
    }
}

private fun StoredCMK.metadata() = KeyMetadata(
    KeyId = keyId,
    Arn = arn,
    AWSAccountId = AwsAccount.of("0"),
    KeyUsage = keyUsage,
    SigningAlgorithms = signingAlgorithms.ifEmpty { null },
    CustomerMasterKeySpec = keySpec,
    KeySpec = keySpec
)

fun AwsJsonFake.decrypt(keys: Storage<StoredCMK>) = route<Decrypt> { req ->
    keys[req.KeyId.toArn().value]?.let {
        val plainText = Base64Blob.encode(req.CiphertextBlob.decodedBytes().reversed().toByteArray())
        Decrypted(KMSKeyId.of(it.arn), plainText, req.EncryptionAlgorithm ?: EncryptionAlgorithm.SYMMETRIC_DEFAULT)
    }
}

fun AwsJsonFake.encrypt(keys: Storage<StoredCMK>) = route<Encrypt> { req ->
    keys[req.KeyId.toArn().value]?.let {
        Encrypted(
            KMSKeyId.of(it.arn),
            Base64Blob.encode(req.Plaintext.decodedBytes().reversed().toByteArray()),
            req.EncryptionAlgorithm
                ?: EncryptionAlgorithm.SYMMETRIC_DEFAULT
        )
    }
}

fun AwsJsonFake.getPublicKey(keys: Storage<StoredCMK>) = route<GetPublicKey> {
    keys[it.KeyId.toArn().value]?.let { cmk ->
        PublicKey(
            KMSKeyId.of(cmk.arn), cmk.keySpec, cmk.keyUsage,
            cmk.publicKeyContent!!.encoded, null,
            cmk.signingAlgorithms
        )
    }
}

fun AwsJsonFake.scheduleKeyDeletion(keys: Storage<StoredCMK>) = route<ScheduleKeyDeletion> { req ->
    keys[req.KeyId.toArn().value]?.let {
        keys[req.KeyId.toArn().value] = it.copy(deletion = Timestamp.of(Long.MAX_VALUE))
        KeyDeletionSchedule(KMSKeyId.of(it.arn), Timestamp.of(Long.MAX_VALUE))
    }
}

fun AwsJsonFake.sign(keys: Storage<StoredCMK>, crypto: Provider) = route<Sign> { req ->
    keys[req.KeyId.toArn().value]?.let {
        val messageType = req.MessageType ?: RAW
        it.refusal(req.SigningAlgorithm, messageType, req.Message)
            ?: Signed(
                KMSKeyId.of(it.arn),
                KMS_ALGORITHMS.getValue(req.SigningAlgorithm)
                    .sign(it.loadPrivateKey(crypto)!!, req.Message, messageType),
                req.SigningAlgorithm
            )
    }
}

fun AwsJsonFake.verify(keys: Storage<StoredCMK>, crypto: Provider) =
    route<Verify>(
        {
            when ((it as? VerifyResult)?.SignatureValid) {
                true -> Response(OK).body(autoMarshalling.asFormatString(it))
                else -> Response(BAD_REQUEST).body("""{"__type":"KMSInvalidSignatureException"}""")
            }
        }
    ) { req ->
        keys[req.KeyId.toArn().value]?.let {
            val messageType = req.MessageType ?: RAW
            it.refusal(req.SigningAlgorithm, messageType, req.Message)
                ?: VerifyResult(
                    req.KeyId,
                    KMS_ALGORITHMS.getValue(req.SigningAlgorithm)
                        .verify(it.loadPublicKey(crypto)!!, req.Message, req.Signature, messageType),
                    req.SigningAlgorithm
                )
        }
    }

fun AwsJsonFake.encapsulate(keys: Storage<StoredCMK>, crypto: Provider, random: SecureRandom) = route<Encapsulate> { req ->
    keys[req.KeyId.toArn().value]?.let {
        val kem = it.spec as? KMSKeySpec.ML_KEM ?: return@route it.cannotEncapsulate()
        val encapsulated = kem.encapsulate(it.loadPublicKey(crypto)!!, crypto, random)
        Encapsulated(
            KMSKeyId.of(it.arn),
            Base64Blob.encode(encapsulated.key().encoded),
            Base64Blob.encode(encapsulated.encapsulation()),
            req.EncapsulationAlgorithm
        )
    }
}

fun AwsJsonFake.decapsulate(keys: Storage<StoredCMK>, crypto: Provider) = route<Decapsulate> { req ->
    keys[req.KeyId.toArn().value]?.let {
        val kem = it.spec as? KMSKeySpec.ML_KEM ?: return@route it.cannotEncapsulate()
        Decapsulated(
            KMSKeyId.of(it.arn),
            Base64Blob.encode(kem.decapsulate(it.loadPrivateKey(crypto)!!, req.SharedSecretCiphertextBlob.decodedBytes(), crypto)),
            req.EncapsulationAlgorithm
        )
    }
}

private fun StoredCMK.cannotEncapsulate() =
    JsonError("InvalidKeyUsageException", "Key spec $keySpec cannot be used to encapsulate or decapsulate.")

private fun StoredCMK.refusal(algorithm: SigningAlgorithm, messageType: MessageType, message: Base64Blob): JsonError? {
    val size = message.decodedBytes().size
    return when {
        size > 4096 -> JsonError(
            "ValidationException",
            "1 validation error detected: Value at 'message' failed to satisfy constraint: Member must have length less than or equal to 4096"
        )

        algorithm !in signingAlgorithms ->
            JsonError("InvalidKeyUsageException", "Algorithm $algorithm is incompatible with key spec $keySpec.")

        messageType !in spec.messageTypes ->
            JsonError("ValidationException", "Message type $messageType is incompatible with key spec $keySpec.")

        messageType == EXTERNAL_MU && size != 64 ->
            JsonError("ValidationException", "External Mu is invalid length for algorithm $algorithm.")

        messageType == DIGEST && size != KMS_ALGORITHMS.getValue(algorithm).digestLength ->
            JsonError("ValidationException", "Digest is invalid length for algorithm $algorithm.")

        else -> null
    }
}

fun KMSKeyId.toArn() = when {
    value.startsWith("arn") -> ARN.of(value)
    else -> ARN.of(AwsService.of("kms"), Region.of("ldn-north-1"), AwsAccount.of("0"), "key", this)
}

private fun unsupported(keySpec: KeySpec) = JsonError(
    "ValidationException",
    "1 validation error detected: Value '$keySpec' at 'keySpec' failed to satisfy constraint: " +
        "Member must satisfy enum value set: ${KMS_KEY_SPECS.keys}"
)
