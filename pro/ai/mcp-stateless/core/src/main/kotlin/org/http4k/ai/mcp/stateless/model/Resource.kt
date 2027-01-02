/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model

import org.http4k.ai.mcp.stateless.util.Rfc6570UriTemplateMatcher.matches
import org.http4k.connect.model.Base64Blob
import org.http4k.connect.model.MimeType
import se.ansman.kotshi.JsonSerializable
import se.ansman.kotshi.Polymorphic
import se.ansman.kotshi.PolymorphicLabel

sealed class Resource : CapabilitySpec {
    abstract fun matches(uri: McpUri): Boolean

    abstract val name: ResourceName
    abstract val size: Size?
    abstract val description: String?
    abstract val mimeType: MimeType?
    abstract val title: String?
    abstract val annotations: Annotations?
    abstract val icons: List<Icon>?
    abstract val meta: Meta?
    abstract val cacheScope: CacheScope

    data class Static(
        val uri: McpUri,
        override val name: ResourceName,
        override val description: String? = null,
        override val mimeType: MimeType? = null,
        override val size: Size? = null,
        override val annotations: Annotations? = null,
        override val title: String? = null,
        override val icons: List<Icon>? = null,
        override val meta: Meta? = null,
        override val cacheScope: CacheScope = CacheScope.public,
    ) : Resource() {
        constructor(
            uri: String, name: String, description: String? = null,
            mimeType: MimeType? = null, size: Size? = null,
            annotations: Annotations? = null, title: String? = null,
            icons: List<Icon>? = null, _meta: Meta? = null, cacheScope: CacheScope = CacheScope.public
        ) : this(McpUri.of(uri), ResourceName.of(name), description, mimeType, size, annotations, title, icons, _meta, cacheScope)

        override fun matches(uri: McpUri) = this.uri == uri
    }

    data class Templated(
        val uriTemplate: ResourceUriTemplate,
        override val name: ResourceName,
        override val description: String? = null,
        override val mimeType: MimeType? = null,
        override val size: Size? = null,
        override val annotations: Annotations? = null,
        override val title: String? = null,
        override val icons: List<Icon>? = null,
        override val meta: Meta? = null,
        override val cacheScope: CacheScope = CacheScope.public,
        internal val matchFn: ResourceUriTemplate.(McpUri) -> Boolean = { matches(it) },
    ) : Resource() {
        constructor(
            uriTemplate: String,
            name: String,
            description: String? = null,
            mimeType: MimeType? = null,
            size: Size? = null,
            annotations: Annotations? = null,
            title: String? = null,
            icons: List<Icon>? = null,
            meta: Meta? = null,
            cacheScope: CacheScope = CacheScope.public,
        ) : this(
            ResourceUriTemplate.of(uriTemplate), ResourceName.of(name), description, mimeType, size, annotations,
            title, icons, meta, cacheScope
        )

        override fun matches(uri: McpUri) = matchFn(uriTemplate, uri)
    }

    @JsonSerializable
    @Polymorphic("type")
    sealed class Content {
        abstract val uri: McpUri
        abstract val mimeType: MimeType?
        abstract val _meta: Content.Meta?

        @JsonSerializable
        @PolymorphicLabel("text")
        data class Text(
            val text: String,
            override val uri: McpUri,
            override val mimeType: MimeType? = null,
            override val _meta: Content.Meta? = null
        ) : Content()

        @JsonSerializable
        @PolymorphicLabel("blob")
        data class Blob(
            val blob: Base64Blob,
            override val uri: McpUri,
            override val mimeType: MimeType? = null,
            override val _meta: Content.Meta? = null
        ) : Content()

        @JsonSerializable
        @PolymorphicLabel("unknown")
        data class Unknown(
            override val uri: McpUri,
            override val mimeType: MimeType? = null,
            override val _meta: Content.Meta? = null
        ) : Content()
    }
}
