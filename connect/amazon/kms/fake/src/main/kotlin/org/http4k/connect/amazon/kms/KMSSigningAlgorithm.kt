package org.http4k.connect.amazon.kms

import org.bouncycastle.asn1.ASN1Encoding.DER
import org.bouncycastle.asn1.ASN1ObjectIdentifier
import org.bouncycastle.asn1.DERNull
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers.id_sha256
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers.id_sha384
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers.id_sha512
import org.bouncycastle.asn1.x509.AlgorithmIdentifier
import org.bouncycastle.asn1.x509.DigestInfo
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.http4k.connect.amazon.kms.model.MessageType
import org.http4k.connect.amazon.kms.model.MessageType.Companion.DIGEST
import org.http4k.connect.amazon.kms.model.MessageType.Companion.EXTERNAL_MU
import org.http4k.connect.amazon.kms.model.MessageType.Companion.RAW
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.ECDSA_SHA_256
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.ECDSA_SHA_384
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.ECDSA_SHA_512
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.ML_DSA_SHAKE_256
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.RSASSA_PKCS1_V1_5_SHA_256
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.RSASSA_PKCS1_V1_5_SHA_384
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.RSASSA_PKCS1_V1_5_SHA_512
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.RSASSA_PSS_SHA_256
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.RSASSA_PSS_SHA_384
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.RSASSA_PSS_SHA_512
import org.http4k.connect.model.Base64Blob
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.MGF1ParameterSpec
import java.security.spec.MGF1ParameterSpec.SHA256
import java.security.spec.MGF1ParameterSpec.SHA384
import java.security.spec.MGF1ParameterSpec.SHA512
import java.security.spec.PSSParameterSpec

sealed class KMSSigningAlgorithm(val javaAlgo: String, val digestAlgorithm: String? = null) {
    val digestLength = digestAlgorithm?.let { MessageDigest.getInstance(it, BouncyCastleProvider()).digestLength }

    abstract fun verify(key: PublicKey, message: Base64Blob, signature: Base64Blob, messageType: MessageType = RAW): Boolean

    abstract fun sign(key: PrivateKey, message: Base64Blob, messageType: MessageType = RAW): Base64Blob

    companion object {
        val KMS_ALGORITHMS = mapOf(
            RSASSA_PSS_SHA_256 to RSA_PSS("SHA256withRSA/PSS", SHA256, 32, "SHA-256"),
            RSASSA_PSS_SHA_384 to RSA_PSS("SHA384withRSA/PSS", SHA384, 48, "SHA-384"),
            RSASSA_PSS_SHA_512 to RSA_PSS("SHA512withRSA/PSS", SHA512, 64, "SHA-512"),
            RSASSA_PKCS1_V1_5_SHA_256 to RSA_PCKS1_V1_5("SHA256withRSA", "SHA-256", id_sha256),
            RSASSA_PKCS1_V1_5_SHA_384 to RSA_PCKS1_V1_5("SHA384withRSA", "SHA-384", id_sha384),
            RSASSA_PKCS1_V1_5_SHA_512 to RSA_PCKS1_V1_5("SHA512withRSA", "SHA-512", id_sha512),
            ECDSA_SHA_256 to ECDSA("SHA256withECDSA", "SHA-256"),
            ECDSA_SHA_384 to ECDSA("SHA384withECDSA", "SHA-384"),
            ECDSA_SHA_512 to ECDSA("SHA512withECDSA", "SHA-512"),
            ML_DSA_SHAKE_256 to ML_DSA(),
        )
    }
}

class RSA_PSS(
    algo: String,
    private val mgf: MGF1ParameterSpec,
    private val saltLength: Int,
    private val parameterAlgorithm: String
) : KMSSigningAlgorithm(algo, parameterAlgorithm) {

    private val crypto = BouncyCastleProvider()

    private val pssParameters = PSSParameterSpec(parameterAlgorithm, "MGF1", mgf, saltLength, 1)

    private fun signer(messageType: MessageType) = when (messageType) {
        DIGEST -> Signature.getInstance("RAWRSASSA-PSS", crypto).apply { setParameter(pssParameters) }
        else -> Signature.getInstance(javaAlgo, crypto)
    }

    override fun verify(key: PublicKey, message: Base64Blob, signature: Base64Blob, messageType: MessageType) =
        signer(messageType).run {
            initVerify(key)
            update(message.decodedBytes())
            verify(signature.decodedBytes())
        }

    override fun sign(key: PrivateKey, message: Base64Blob, messageType: MessageType) = Base64Blob.encode(signer(messageType).run {
        initSign(key)
        setParameter(pssParameters)
        update(message.decodedBytes())
        sign()
    })
}

class RSA_PCKS1_V1_5(
    algo: String,
    digestAlgorithm: String,
    private val digestOid: ASN1ObjectIdentifier
) : KMSSigningAlgorithm(algo, digestAlgorithm) {

    private val crypto = BouncyCastleProvider()

    private fun signer(messageType: MessageType) =
        Signature.getInstance(if (messageType == DIGEST) "NONEwithRSA" else javaAlgo, crypto)

    private fun signedBytes(message: Base64Blob, messageType: MessageType) = when (messageType) {
        DIGEST -> DigestInfo(AlgorithmIdentifier(digestOid, DERNull.INSTANCE), message.decodedBytes()).getEncoded(DER)
        else -> message.decodedBytes()
    }

    override fun verify(key: PublicKey, message: Base64Blob, signature: Base64Blob, messageType: MessageType) =
        signer(messageType).run {
            initVerify(key)
            update(signedBytes(message, messageType))
            verify(signature.decodedBytes())
        }

    override fun sign(key: PrivateKey, message: Base64Blob, messageType: MessageType) = Base64Blob.encode(signer(messageType).run {
        initSign(key)
        update(signedBytes(message, messageType))
        sign()
    })
}

class ECDSA(algo: String, digestAlgorithm: String) : KMSSigningAlgorithm(algo, digestAlgorithm) {
    private val crypto = BouncyCastleProvider()

    private fun signer(messageType: MessageType) =
        Signature.getInstance(if (messageType == DIGEST) "NONEwithECDSA" else javaAlgo, crypto)

    override fun verify(key: PublicKey, message: Base64Blob, signature: Base64Blob, messageType: MessageType) =
        signer(messageType).run {
            initVerify(key)
            update(message.decodedBytes())
            try {
                verify(signature.decodedBytes())
            } catch (e: Exception) {
                false
            }
        }

    override fun sign(key: PrivateKey, message: Base64Blob, messageType: MessageType) = Base64Blob.encode(signer(messageType).run {
        initSign(key)
        update(message.decodedBytes())
        sign()
    })
}

class ML_DSA : KMSSigningAlgorithm("ML-DSA") {
    private val crypto = BouncyCastleProvider()

    private fun signer(messageType: MessageType) =
        Signature.getInstance(if (messageType == EXTERNAL_MU) "ML-DSA-EXTERNAL-MU" else javaAlgo, crypto)

    override fun verify(key: PublicKey, message: Base64Blob, signature: Base64Blob, messageType: MessageType) =
        signer(messageType).run {
            initVerify(key)
            update(message.decodedBytes())
            try {
                verify(signature.decodedBytes())
            } catch (e: Exception) {
                false
            }
        }

    override fun sign(key: PrivateKey, message: Base64Blob, messageType: MessageType) =
        Base64Blob.encode(signer(messageType).run {
            initSign(key)
            update(message.decodedBytes())
            sign()
        })
}
