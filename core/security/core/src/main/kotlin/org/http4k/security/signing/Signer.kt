package org.http4k.security.signing

import org.http4k.security.Sha256
import org.http4k.security.signing.SigningAlgorithm.ECDSA_P256_SHA256
import org.http4k.security.signing.SigningAlgorithm.ECDSA_P384_SHA384
import org.http4k.security.signing.SigningAlgorithm.ED25519
import org.http4k.security.signing.SigningAlgorithm.HMAC_SHA256
import org.http4k.security.signing.SigningAlgorithm.RSA_PKCS1_SHA256
import org.http4k.security.signing.SigningAlgorithm.RSA_PSS_SHA256
import org.http4k.security.signing.SigningAlgorithm.RSA_PSS_SHA512
import java.security.AlgorithmParameters
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.EdECPrivateKey
import java.security.interfaces.RSAPrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PSSParameterSpec

/**
 * Signs bytes with one algorithm. ECDSA signatures are the raw r and s, as JWS and RFC 9421 both want them.
 * Use Signer(algorithm) { ... } to sign with a key held in a KMS or an HSM.
 */
interface Signer {
    val algorithm: SigningAlgorithm

    operator fun invoke(input: ByteArray): ByteArray

    companion object {
        fun RsaPkcs1Sha256(key: RSAPrivateKey) = jdk(RSA_PKCS1_SHA256, key) { Signature.getInstance("SHA256withRSA") }

        fun RsaPssSha256(key: RSAPrivateKey) = jdk(RSA_PSS_SHA256, key) {
            Signature.getInstance("RSASSA-PSS")
                .apply { setParameter(PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1)) }
        }

        fun RsaPssSha512(key: RSAPrivateKey) = jdk(RSA_PSS_SHA512, key) {
            Signature.getInstance("RSASSA-PSS")
                .apply { setParameter(PSSParameterSpec("SHA-512", "MGF1", MGF1ParameterSpec.SHA512, 64, 1)) }
        }

        fun EcdsaP256Sha256(key: ECPrivateKey): Signer {
            require(key.isOn("secp256r1")) { "ECDSA P-256 needs a key on the P-256 curve" }
            return jdk(ECDSA_P256_SHA256, key) { Signature.getInstance("SHA256withECDSAinP1363Format") }
        }

        fun EcdsaP384Sha384(key: ECPrivateKey): Signer {
            require(key.isOn("secp384r1")) { "ECDSA P-384 needs a key on the P-384 curve" }
            return jdk(ECDSA_P384_SHA384, key) { Signature.getInstance("SHA384withECDSAinP1363Format") }
        }

        fun Ed25519(key: EdECPrivateKey) = jdk(ED25519, key) { Signature.getInstance("Ed25519") }

        fun HmacSha256(secret: ByteArray) = Signer(HMAC_SHA256) { Sha256.hmac(secret, it) }

        private fun jdk(algorithm: SigningAlgorithm, key: PrivateKey, signature: () -> Signature): Signer {
            signature().initSign(key)
            return Signer(algorithm) { input ->
                signature().run {
                    initSign(key)
                    update(input)
                    sign()
                }
            }
        }

        private fun ECPrivateKey.isOn(curve: String) = AlgorithmParameters.getInstance("EC")
            .apply { init(ECGenParameterSpec(curve)) }
            .getParameterSpec(ECParameterSpec::class.java)
            .let { it.curve == params.curve && it.order == params.order && it.generator == params.generator }
    }
}

fun Signer(algorithm: SigningAlgorithm, sign: (ByteArray) -> ByteArray): Signer = object : Signer {
    override val algorithm = algorithm

    override fun invoke(input: ByteArray) = sign(input)
}
