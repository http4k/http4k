/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
@file:Suppress("unused")

package org.http4k.verify

import org.gradle.api.Plugin
import org.gradle.api.Project

class Http4kVerifyPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("http4kVerify", Http4kVerifyExtension::class.java)

        project.tasks.register("verifyHttp4kDependencies", VerifyHttp4kDependencies::class.java) { task ->
            task.group = "verification"
            task.description = "Verifies cosign signatures on http4k artifacts from the http4k Enterprise Repository"
            task.failOnError.set(extension.failOnError)
            task.publicKeyFile.set(extension.publicKey)
            task.keyListUrl.set(extension.keyListUrl)
            task.outputDirectory.set(project.layout.buildDirectory.dir("http4k-verify"))
        }

        project.tasks.register("clearHttp4kVerificationCache") { task ->
            task.group = "verification"
            task.description = "Clears the http4k artifact verification cache"
            task.doLast {
                val cacheCleared = VerificationCache(project.gradle.gradleUserHomeDir).clear()
                val outputDir = project.layout.buildDirectory.dir("http4k-verify").get().asFile
                val outputCleared = outputDir.exists().also { if (it) outputDir.deleteRecursively() }
                project.logger.lifecycle(
                    if (cacheCleared || outputCleared) {
                        "Cleared http4k verification cache"
                    } else {
                        "No http4k verification cache found"
                    }
                )
            }
        }

        project.afterEvaluate {
            project.tasks.findByName("compileKotlin")?.dependsOn("verifyHttp4kDependencies")
            project.tasks.findByName("compileJava")?.dependsOn("verifyHttp4kDependencies")
        }
    }
}
