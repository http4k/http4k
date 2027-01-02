/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.extension.skills

import com.natpryce.hamkrest.Matcher
import com.natpryce.hamkrest.and
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.present
import com.natpryce.hamkrest.throws
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.fileSize
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText

class SkillSourceRejectionTest {

    @TempDir
    lateinit var root: Path

    private fun skill(dir: String, frontmatter: String) = root.resolve(dir).createDirectories()
        .resolve("SKILL.md").writeText("---\n$frontmatter\n---\n\nBody.\n")

    private fun rejected(vararg reason: String) = throws<IllegalArgumentException>(
        has(Throwable::message, present(reason.map<String, Matcher<CharSequence>>(::containsSubstring).reduce { all, next -> all and next }))
    )

    @Test
    fun `a skill whose folder is not its name`() {
        skill("refunds", "name: returns\ndescription: Process a refund")

        assertThat({ SkillSource.Directory(root) }, rejected("skill://refunds/SKILL.md", "returns"))
    }

    @Test
    fun `a skill with no description`() {
        skill("refunds", "name: refunds")

        assertThat({ SkillSource.Directory(root) }, rejected("skill://refunds/SKILL.md", "description"))
    }

    @Test
    fun `a skill of more than 512 files`() {
        skill("big", "name: big\ndescription: Too many files")
        repeat(512) { root.resolve("big/file-$it.md").writeText("x") }

        assertThat({ SkillSource.Directory(root) }, rejected("skill://big/SKILL.md", "512"))
    }

    @Test
    fun `a skill of exactly 512 files loads`() {
        skill("big", "name: big\ndescription: Just enough files")
        repeat(511) { root.resolve("big/file-$it.md").writeText("x") }

        assertThat(SkillSource.Directory(root).skills().size, equalTo(1))
    }

    @Test
    fun `a skill of more than 16 MiB`() {
        skill("heavy", "name: heavy\ndescription: Too large")
        root.resolve("heavy/data.bin").writeBytes(ByteArray(16 * 1024 * 1024 - skillMdSize("heavy") + 1))

        assertThat({ SkillSource.Directory(root) }, rejected("skill://heavy/SKILL.md", "16777216"))
    }

    @Test
    fun `a skill of exactly 16 MiB loads`() {
        skill("heavy", "name: heavy\ndescription: Just fits")
        root.resolve("heavy/data.bin").writeBytes(ByteArray(16 * 1024 * 1024 - skillMdSize("heavy")))

        assertThat(SkillSource.Directory(root).skills().size, equalTo(1))
    }

    private fun skillMdSize(dir: String) = root.resolve("$dir/SKILL.md").fileSize().toInt()
}
