/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.security.passkeys.model

import org.http4k.connect.model.Base64UriBlob

data class RegistrationResponse(
    val credentialId: Base64UriBlob,
    val clientDataJSON: Base64UriBlob,
    val attestationObject: Base64UriBlob,
    val transports: List<String> = emptyList(),
    val clientExtensionResults: ClientExtensionResults = ClientExtensionResults()
)
