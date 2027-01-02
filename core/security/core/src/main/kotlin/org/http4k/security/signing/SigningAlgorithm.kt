package org.http4k.security.signing

/**
 * A signature algorithm, with its name in JWS (RFC 7518) and, when it has one, in HTTP Message Signatures (RFC 9421).
 */
enum class SigningAlgorithm(val jwsName: String, val httpSignatureName: String?) {
    RSA_PKCS1_SHA256("RS256", "rsa-v1_5-sha256"),
    RSA_PSS_SHA256("PS256", null),
    RSA_PSS_SHA512("PS512", "rsa-pss-sha512"),
    ECDSA_P256_SHA256("ES256", "ecdsa-p256-sha256"),
    ECDSA_P384_SHA384("ES384", "ecdsa-p384-sha384"),
    ED25519("EdDSA", "ed25519"),
    HMAC_SHA256("HS256", "hmac-sha256"),
}
