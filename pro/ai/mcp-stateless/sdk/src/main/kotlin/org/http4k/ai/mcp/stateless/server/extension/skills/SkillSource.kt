/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.extension.skills

import org.http4k.ai.mcp.stateless.ResourceRequest
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.SkillResources
import org.http4k.ai.mcp.stateless.util.McpNodeType
import java.nio.file.FileSystemNotFoundException
import java.nio.file.FileSystems
import java.nio.file.Path

/**
 * Where a server's skills come from: the entries it lists, and the bytes of each file, or null for a URI it does not
 * serve.
 */
interface SkillSource {
    fun skills(): List<SkillEntry>
    fun read(req: ResourceRequest): ByteArray?

    companion object {
        /**
         * Every `SKILL.md` folder under a filesystem directory.
         */
        fun Directory(root: Path): SkillSource = SkillTree(root)

        /**
         * Every `SKILL.md` folder under a classpath root of [classLoader], in a directory or inside a jar.
         */
        fun Classpath(
            root: String = "/skills",
            classLoader: ClassLoader = SkillSource::class.java.classLoader
        ): SkillSource = SkillTree(classpathPath(root, classLoader))

        /**
         * One skill whose files are made when they are read, by [read]. It is listed with `resources: "dynamic"`.
         */
        fun Dynamic(uri: McpUri, frontmatter: McpNodeType, read: (ResourceRequest) -> ByteArray?): SkillSource =
            object : SkillSource {
                override fun skills() = listOf(SkillEntry(uri, frontmatter, SkillResources.Dynamic))
                override fun read(req: ResourceRequest) = read(req)
            }
    }
}

private fun classpathPath(root: String, classLoader: ClassLoader): Path {
    val uri = requireNotNull(classLoader.getResource(root.removePrefix("/"))) { "no classpath skills at $root" }.toURI()
    if (uri.scheme == "jar") {
        try {
            FileSystems.getFileSystem(uri)
        } catch (_: FileSystemNotFoundException) {
            FileSystems.newFileSystem(uri, emptyMap<String, Any>())
        }
    }
    return Path.of(uri)
}
