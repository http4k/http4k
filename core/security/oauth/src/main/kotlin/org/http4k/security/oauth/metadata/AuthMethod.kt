package org.http4k.security.oauth.metadata

enum class AuthMethod {
    client_secret_basic, private_key_jwt, client_secret_post, client_secret_jwt, none, tls_client_auth, self_signed_tls_client_auth
}
