/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.hotreload

import org.http4k.hotreload.ProjectCompiler.Companion.Result.Failed
import org.http4k.hotreload.ProjectCompiler.Companion.Result.Ok
import org.http4k.util.OperatingSystem.Companion.detect
import org.http4k.util.OperatingSystem.Windows
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream

/**
 * Represents the process to compile the project for hot reload.
 */
fun interface ProjectCompiler {

    operator fun invoke(): Result

    companion object {
        sealed interface Result {
            data object Ok : Result
            data class Failed(val error: String) : Result
        }

        /**
         * Compile the project using Gradle. The default task is `compileKotlin`, which may need to be be overridden.
         */
        fun Gradle(task: String = "compileKotlin") = ProjectCompiler {
            val process = ProcessBuilder()
                .command(if (detect() == Windows) "gradlew.bat" else "./gradlew", task)
                .directory(File(".").absoluteFile)
                .start()

            try {
                if (process.waitFor() == 0) Ok else Failed(process.errorStream.reader().readText())
            } catch (e: Throwable) {
                val bytes = ByteArrayOutputStream()
                e.printStackTrace(PrintStream(bytes))
                Failed(String(bytes.toByteArray()))
            }
        }
    }
}
