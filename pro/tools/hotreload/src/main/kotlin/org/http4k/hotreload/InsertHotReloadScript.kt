/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.hotreload

import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.Filter
import org.http4k.lens.contentType

/**
 * Filter which injects a script into HTML responses using an event source to detect changes and reload the page.
 */
fun InsertHotReloadScript(path: String): Filter {
    /**
     * Script which connects to an event source and reloads the page when a message is received or connection closed.
     */
    fun reloadScript(path: String) =
        """
            <script>
            (function() {
                async function pingServer() {
                    try {
                        return (await fetch('/http4k/ping')).ok;
                    } catch (e) {
                        return false;
                    }
                }

                async function waitForServer() {
                    while (!(await pingServer())) {
                        await new Promise(resolve => setTimeout(resolve, 500));
                    }
                }

                function connect() {
                    const es = new EventSource('$path');

                    es.onmessage = function(event) {
                        es.close();
                        handleReconnect();
                    };

                    es.onerror = function(error) {
                        es.close();
                        handleReconnect();
                    };

                    es.onclose = function(error) {
                        handleReconnect();
                    };
                }

                async function handleReconnect() {
                    await waitForServer();
                    connect();
                    window.location.reload();
                }

                connect();
            })();
            </script>
        """.trimIndent()

    val script = reloadScript(path)

    return Filter { next ->
        {
            next(it).run {
                when (TEXT_HTML) {
                    contentType() -> bodyString().let { html ->
                        val end = html.lastIndexOf("</body>").takeIf { it >= 0 } ?: html.length
                        removeHeader("Content-Length").body(html.replaceRange(end, end, script))
                    }

                    else -> this
                }
            }
        }
    }
}
