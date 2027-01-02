/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.capability

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.fs4k.dir
import org.http4k.ai.mcp.stateless.Client.Companion.NoOp
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.ResourceName
import org.http4k.ai.mcp.stateless.model.ResourceUriTemplate
import org.http4k.ai.mcp.stateless.protocol.McpException
import org.http4k.ai.mcp.stateless.protocol.messages.McpResource
import org.http4k.ai.mcp.stateless.server.capability.RecursionMode.Flat
import org.http4k.ai.mcp.stateless.server.capability.RecursionMode.Recursive
import org.http4k.connect.model.Base64Blob
import org.http4k.connect.model.MimeType
import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File

class DirectoryResourcesTest {

    val path = "build/tmp_test"

    init {
        dir(path) {
            text("plainfile.txt") {
                content = "hello"
            }
            binary("binary.png") {
                content = "goodbye".byteInputStream()
            }
            dir("directory") {
                text("file2.html") {
                    content = "<html/>"
                }
            }
        }
    }

    @Test
    fun `can list files non-recursive`() {
        assertThat(
            DirectoryResources(File(path), Flat).listResources(McpResource.List.Request.Params(), NoOp, Request(GET, ""))
                .resources.toSet(),
            equalTo(
                setOf(
                    McpResource(
                        uri = McpUri.of("file://plainfile.txt"),
                        name = ResourceName.of("plainfile.txt"),
                        mimeType = MimeType.of("text/plain")
                    ),
                    McpResource(
                        uri = McpUri.of("file://binary.png"),
                        name = ResourceName.of("binary.png"),
                        mimeType = MimeType.of("image/png")
                    )
                )
            )
        )
    }

    @Test
    fun `can list files recursive`() {
        assertThat(
            DirectoryResources(File(path), Recursive).listResources(
                McpResource.List.Request.Params(),
                NoOp,
                Request(GET, "")
            ).resources.toSet(),
            equalTo(
                setOf(
                    McpResource(
                        uri = McpUri.of("file://plainfile.txt"),
                        name = ResourceName.of("plainfile.txt"),
                        mimeType = MimeType.of("text/plain")
                    ),
                    McpResource(
                        uri = McpUri.of("file://directory/file2.html"),
                        name = ResourceName.of("file2.html"),
                        mimeType = MimeType.of("text/html")
                    ),
                    McpResource(
                        uri = McpUri.of("file://binary.png"),
                        name = ResourceName.of("binary.png"),
                        mimeType = MimeType.of("image/png")
                    )
                )
            )
        )
    }

    @Test
    fun `can get templates non-recursive`() {
        assertThat(
            DirectoryResources(File(path), Flat).listTemplates(
                McpResource.ListTemplates.Request.Params(),
                NoOp,
                Request(GET, "")
            ).resourceTemplates.toSet(),
            equalTo(
                setOf(
                    McpResource(
                        uriTemplate = ResourceUriTemplate.of("file://{filename}"),
                        name = ResourceName.of("tmp_test"),
                        description = "Files in tmp_test, recursively: Flat"
                    )
                )
            )
        )
    }

    @Test
    fun `can get templates recursive`() {
        assertThat(
            DirectoryResources(File(path), Recursive).listTemplates(
                McpResource.ListTemplates.Request.Params(),
                NoOp,
                Request(GET, "")
            ).resourceTemplates.toSet(),
            equalTo(
                setOf(
                    McpResource(
                        uriTemplate = ResourceUriTemplate.of("file://{+path}"),
                        name = ResourceName.of("tmp_test"),
                        description = "Files in tmp_test, recursively: Recursive"
                    )
                )
            )
        )
    }

    @Test
    fun `can read text non-recursive`() {
        assertThat(
            DirectoryResources(File(path), Flat).read(
                McpResource.Read.Request.Params(McpUri.of("file://plainfile.txt")),
                NoOp,
                Request(GET, "")
            ),
            equalTo(
                McpResource.Read.Response.Result(
                    listOf(
                        Resource.Content.Text(
                            "hello",
                            McpUri.of("file://plainfile.txt"),
                            MimeType.of("text/plain")
                        )
                    )
                )
            )
        )
    }

    @Test
    fun `reads markdown as text`() {
        val markdown = "build/tmp_test_markdown"
        dir(markdown) { text("notes.md") { content = "# Notes" } }

        assertThat(
            DirectoryResources(File(markdown), Flat).read(
                McpResource.Read.Request.Params(McpUri.of("file://notes.md")), NoOp, Request(GET, "")
            ),
            equalTo(
                McpResource.Read.Response.Result(
                    listOf(Resource.Content.Text("# Notes", McpUri.of("file://notes.md"), MimeType.of("text/markdown")))
                )
            )
        )
    }

    @Test
    fun `can read binary non-recursive`() {
        assertThat(
            DirectoryResources(File(path), Flat).read(
                McpResource.Read.Request.Params(McpUri.of("file://binary.png")),
                NoOp,
                Request(GET, "")
            ),
            equalTo(
                McpResource.Read.Response.Result(
                    listOf(
                        Resource.Content.Blob(
                            Base64Blob.of("Z29vZGJ5ZQ=="),
                            McpUri.of("file://binary.png"),
                            MimeType.of("image/png")
                        )
                    )
                )
            )
        )
    }

    @Test
    fun `can read recursive text`() {
        assertThat(
            DirectoryResources(File(path), Recursive).read(
                McpResource.Read.Request.Params(McpUri.of("file://directory/file2.html")),
                NoOp,
                Request(GET, "")
            ),
            equalTo(
                McpResource.Read.Response.Result(
                    listOf(
                        Resource.Content.Text(
                            "<html/>",
                            McpUri.of("file://directory/file2.html"),
                            MimeType.of(TEXT_HTML)
                        )
                    )
                )
            )
        )
    }

    @Test
    fun `cannot read with directory traversal`() {
        assertThrows<McpException> {
            DirectoryResources(File("$path/directory"), Recursive).read(
                McpResource.Read.Request.Params(McpUri.of("file://../plainfile.txt")),
                NoOp,
                Request(GET, "")
            )
        }
    }

    @Test
    fun `cannot read sibling directory sharing the configured directory's name prefix`() {
        val siblingPrefixRoot = "build/tmp_test_prefix"
        dir(siblingPrefixRoot) {
            dir("data") {
                text("public.txt") { content = "public" }
            }
            dir("data-secret") {
                text("key.pem") { content = "SECRET" }
            }
        }

        assertThrows<McpException> {
            DirectoryResources(File("$siblingPrefixRoot/data"), Recursive).read(
                McpResource.Read.Request.Params(McpUri.of("file://../data-secret/key.pem")),
                NoOp,
                Request(GET, "")
            )
        }
    }

    @Test
    fun `cannot read recursive when not`() {
        assertThrows<McpException> {
            DirectoryResources(File(path), Flat).read(
                McpResource.Read.Request.Params(McpUri.of("file://directory/file2.html")),
                NoOp,
                Request(GET, "")
            )
        }
    }
}
