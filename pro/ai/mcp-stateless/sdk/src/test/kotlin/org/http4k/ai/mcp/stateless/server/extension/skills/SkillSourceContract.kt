/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.extension.skills

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.ai.mcp.stateless.ResourceRequest
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Size
import org.http4k.ai.mcp.stateless.model.SkillDigest
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.SkillFile
import org.http4k.ai.mcp.stateless.model.SkillResources.Files
import org.http4k.ai.mcp.stateless.util.McpJson
import org.junit.jupiter.api.Test
import java.net.URLClassLoader
import java.nio.file.Files.isRegularFile
import java.nio.file.Files.walk
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.io.path.createTempFile
import kotlin.io.path.outputStream
import kotlin.io.path.readBytes

abstract class SkillSourceContract {
    abstract val source: SkillSource

    @Test
    fun `lists every skill with its frontmatter and the digest and size of each file`() {
        assertThat(
            source.skills(), equalTo(
                listOf(
                    SkillEntry(
                        uri("acme/billing/refunds/SKILL.md"),
                        frontmatter("refunds", "Process a customer refund"),
                        Files(
                            file("acme/billing/refunds/SKILL.md", "8c2530f741cff2ca5cc010f9afe76c2c4231fef7b4d72a8b5491895b7292b926", 95),
                            file("acme/billing/refunds/escalation/SKILL.md", "01efed00a99d7545d0509f2180ef79617ba53357c11181cf1afe172bcc8978cd", 91)
                        )
                    ),
                    SkillEntry(
                        uri("acme/billing/refunds/escalation/SKILL.md"),
                        frontmatter("escalation", "Escalate a disputed refund"),
                        Files(
                            file("acme/billing/refunds/escalation/SKILL.md", "01efed00a99d7545d0509f2180ef79617ba53357c11181cf1afe172bcc8978cd", 91)
                        )
                    ),
                    SkillEntry(
                        uri("git-workflow/SKILL.md"),
                        frontmatter("git-workflow", "Follow the team git conventions", "license" to "MIT"),
                        Files(
                            file("git-workflow/SKILL.md", "849c4776bf87a625558e8c1f8166cfc8c2eabca29622b2a53e56f9229e77a341", 150),
                            file("git-workflow/examples/commit.md", "8f0ac518feef91b5513d2ab3d86ab6d3e192eab57fe187d683e99021c5579b90", 36)
                        )
                    )
                )
            )
        )
    }

    @Test
    fun `reads the bytes of a listed file`() {
        assertThat(
            source.read(ResourceRequest(uri("git-workflow/examples/commit.md")))?.decodeToString(),
            equalTo("feat(api): add the refunds endpoint\n")
        )
    }

    @Test
    fun `reads nothing for a URI it does not serve`() {
        assertThat(source.read(ResourceRequest(uri("git-workflow/missing.md"))), equalTo(null))
    }

    private fun uri(path: String) = McpUri.of("skill://$path")

    private fun file(path: String, sha256: String, size: Int) =
        SkillFile(uri(path), SkillDigest.of("sha256:$sha256"), Size.of(size))

    private fun frontmatter(name: String, description: String, vararg extra: Pair<String, String>) = McpJson.obj(
        listOf("name" to name, "description" to description, *extra).map { (k, v) -> k to McpJson.string(v) }
    )
}

class DirectorySkillSourceTest : SkillSourceContract() {
    override val source = SkillSource.Directory(Path.of(javaClass.getResource("/skills-fixture")!!.toURI()))
}

class ClasspathSkillSourceTest : SkillSourceContract() {
    override val source = SkillSource.Classpath("/skills-fixture")
}

class JarClasspathSkillSourceTest : SkillSourceContract() {
    override val source = SkillSource.Classpath("/skills-fixture", URLClassLoader(arrayOf(fixtureJar().toUri().toURL()), null))

    private fun fixtureJar(): Path {
        val fixture = Path.of(javaClass.getResource("/skills-fixture")!!.toURI()).parent
        val jar = createTempFile(suffix = ".jar").also { it.toFile().deleteOnExit() }
        JarOutputStream(jar.outputStream()).use { out ->
            walk(fixture.resolve("skills-fixture")).use { paths ->
                paths.forEach {
                    val name = fixture.relativize(it).joinToString("/")
                    if (isRegularFile(it)) {
                        out.putNextEntry(JarEntry(name))
                        out.write(it.readBytes())
                    } else {
                        out.putNextEntry(JarEntry("$name/"))
                    }
                    out.closeEntry()
                }
            }
        }
        return jar
    }
}
