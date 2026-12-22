<h2 class="github">Changelog</h2>

This list is not intended to be all-encompassing - it will document major and breaking API
changes with their rationale when appropriate. 

Given version `A.B.C.D`, breaking changes are to be expected in version number increments where changes in the `A` or `B` sections. Note that breaking changes could be via direct code or indirectly via dependencies.

> **Distribution notice** - from 1 October 2026, Maven Central receives http4k releases approximately quarterly. [maven.http4k.org](https://maven.http4k.org) continues on the normal 1-2 week cadence. Both channels are supported. Background and current status: **[DISTRIBUTION.md](https://www.http4k.org/distribution/)**


### v7.0.0.0-ee
- **http4k-*** : Upgrade versions, including major versions of various modules (esp those around Jackson)
- **http4k-*** : [Breaking] Minimum Java version is now 25. Java versions 21-24 support is provided through our LTS programme available through the commercial
  version of http4k. Please see: https://www.http4k.org/enterprise/
- **http4k-*** : [Breaking] All deprecations removed. If this is problematic, upgrade to the last available v6 version and deal with deprecations before upgrading to v7.
- **http4k-server-jetty11** : [Removed] Dropped due to EOL.
- **http4k-server-ratpack** : [Removed] Dropped due to EOL and insecurity issues.
- **http4k-server-apache4** : [Removed] Dropped due to EOL. Use `http4k-server-apache` instead.
- **http4k-client-apache4** : [Removed] Dropped due to EOL. Use `http4k-client-apache` instead.
- **http4k-connect-amazon-evidently*** : [Removed] Dropped due to EOL.
- **http4k-core** : [Breaking] Removed `AsyncHttpHandler`, `DualSyncAsyncHttpHandler` and `withAsyncApi()`. With virtual threads available in all supported Java versions, blocking calls are cheap, so callback-based non-blocking client support is no longer needed. Call the synchronous `HttpHandler` from a virtual thread instead, e.g. `Executors.newVirtualThreadPerTaskExecutor()`.
- **http4k-client-apache4-async** : [Removed] Dropped due to EOL. Use `http4k-client-apache` instead - see above.
- **http4k-client-apache-async** : [Removed] Dropped due to EOL. Use `http4k-client-apache` instead - see above.
- **http4k-core** : [Breaking] GZip filters (deprecated in v6.63) removed. Migrate to the `Compression`/`Decompression` filters with `ContentEncoding.Gzip()`:
    - `ServerFilters.GZipContentTypes(types)` -> `ServerFilters.Compression(ContentEncoding.Gzip(), shouldCompress = compressibleContentTypes(*types))`
    - `ClientFilters.GZip()` -> `ClientFilters.Compression(ContentEncoding.Gzip())`
    - `ClientFilters.AcceptGZip()` -> `ClientFilters.Decompression(ContentEncoding.Gzip())`
    - `RequestFilters.GZip()` / `RequestFilters.GunZip()` -> `RequestFilters.Compression(ContentEncoding.Gzip())` / `RequestFilters.Decompression(ContentEncoding.Gzip())`
    - `ResponseFilters.GZip()` / `ResponseFilters.GunZip()` -> `ResponseFilters.Compression(ContentEncoding.Gzip())` / `ResponseFilters.Decompression(ContentEncoding.Gzip())`
    - `ResponseFilters.GZipContentTypes(types)` -> `ResponseFilters.Compression(ContentEncoding.Gzip(), shouldCompress = compressibleContentTypes(*types))`
- **http4k-postbox** : [Breaking] `PostboxProcessing` (deprecated in v6.62), `ExecutionContext` and `DefaultExecutionContext` removed. Use `ScheduledPostboxProcessing` instead: the constructor is the same apart from `maxPollingTime` being renamed to `pollInterval`, and the `context` parameter is replaced by an optional `externalScheduler` (a `ScheduledExecutorService`) and a `timeSource` - use these instead of a custom `ExecutionContext` in tests (eg. time4k `DeterministicScheduler`).
- **http4k-client-fuel** : [Breaking] `Fuel` is now a plain `HttpHandler` - async callback API removed - see above.
- **http4k-client-jetty** : [Breaking] `JettyClient` is now a plain `HttpHandler` - async callback API removed - see above.
- **http4k-client-okhttp** : [Breaking] `OkHttp` is now a plain `HttpHandler` - async callback API removed - see above.
- **http4k-format-jackson** : [Breaking] Upgrade from Jackson 2 to Jackson 3. Jackson classes have moved package from `com.fasterxml.jackson` to `tools.jackson` (annotations stay in `com.fasterxml.jackson.annotation`), so any code which touches Jackson types directly will need re-importing. Jackson 3 also sorts properties alphabetically by default, so JSON output field ordering may change.
- **http4k-format-jackson** : [Breaking] CloudEvents Jackson support (`cloudEventsFormat()`, `cloudEventDataLens()` and CloudEvent lenses) now lives in this module instead of `http4k-api-cloudevents`. Add `http4k-api-cloudevents` alongside it if you use them.
- **http4k-format-jackson-yaml** : [Breaking] `ConfigurableJacksonYaml` now takes a `YAMLMapper`. New `KotlinModule.asConfigurableYaml()` builder.
- **http4k-format-jackson-xml** : [Breaking] `asConfigurableXml()` now builds from an `XmlMapper` builder.
- **http4k-format-jackson-csv** : [Breaking] `JacksonCsv` mapper is now built from a `CsvMapper` builder.
- **http4k-api-cloudevents** : [Breaking] No longer depends on `http4k-format-jackson` or `cloudevents-json-jackson` (which is still on Jackson 2). The Jackson CloudEvent serializers are now embedded and ported to Jackson 3.
- **http4k-api-openapi** : [Breaking] `OpenAPIJackson` ported to Jackson 3.
- **http4k-api-jsonschema** : [Breaking] Jackson-based schema generation ported to Jackson 3.
- **http4k-security-webauthn** : [Breaking] Upgrade `webauthn4j` to `0.31.x` (Jackson 3). Malformed CBOR input now returns a `Failure` instead of throwing.
- **http4k-client-jetty** : [Unlikely break] Websocket client moved off Jetty APIs deprecated in 12.1. Connecting now requires a `ws` or `wss` URI, otherwise an `IllegalArgumentException` is thrown.
- **http4k-server-jetty** : Websocket endpoint moved off Jetty APIs deprecated in 12.1.
- **http4k-bridge-micronaut** : [Breaking] Upgrade to Micronaut 5. Fixed response headers from http4k being dropped when adapting to Micronaut. Headers with no value are now sent as empty strings.
- **http4k-connect-amazon-iamidentitycenter** : [Fix] The SSO client registration cache key includes the configured registration scopes, as the AWS CLI does.

### v6.72.0.0-ee
- **http4k-***: Upgrade versions
- **http4k-core**: [Fix] `Request.toCurl()` quotes each argument so that the shell does not expand it.

### v6.71.0.0-ee
- **http4k-***: Upgrade versions
- **http4k-core**: [Fix] Support Uri with IP 6 host. H/T @harshuuuu
- **http4k-core**: [Fix] `ClientCacheFilters` respects `shared = true` for private cache control headers.

### v6.70.0.0-ee
- **http4k-***: Upgrade versions
- **http4k-***: POMs, JAR manifests, SBOMs and commercial source headers carry an SPDX licence identifier, and commercial modules are marked as not for repository redistribution.
- **http4k-webhook**: [Fix] `HmacSha256` signs and verifies the exact bytes of the webhook body.

### v6.69.0.0-ee
- **http4k-***: Upgrade versions
- **http4k-core**: [Break] `ClientFilters.Cookies` and `DefaultCookieStorage` take a `CookieDomains`, which decides which hosts get a cookie set with a `Domain`.
- **http4k-verify**: [Break] The Verify Gradle plugin is published as `http4k-verify`, not `http4k-tools-verify`. A build that applies it with `id("org.http4k.verify")` needs no change.
- **http4k-testing-webdriver-datastar**: [Break] `DatastarBehaviour` has no `pageSource()`. Read the page source from `DatastarWebDriver.pageSource`.
- **http4k-fanbelt-testing**: [Break] A marble `Lane` takes the `Stage` it shows.
- **http4k-fanbelt-testing**: [Behaviour change] `HtmlMarbles` groups the lanes by stage, and draws a line from each step to the steps it led to.
- **http4k-fanbelt**: [Behaviour change] A `Node` compresses its responses and reports all transactions to the event stream.
- **http4k-fanbelt**: [Behaviour change] A `Node` reports each incoming transaction, and `AppRuntime` each outgoing HTTP call, to the runtime's events.
- **http4k-fanbelt**: [Behaviour change] A `Node` reports each request or stream that throws as a failure, and answers it with a 500.
- **http4k-fanbelt**: [Fix] Distinguish lost access from not-found redirection.
- **http4k-fanbelt**: [Fix] An action's `GoTo` wins over its page's `leaveTo` when the action also takes away the viewer's access.
- **http4k-testing-webdriver-datastar**: [Fix] `DatastarWebDriver` follows the scripts from `Element.goTo` and `Element.goToUnlessRedirecting`.
- **http4k-web-datastar**: [Fix] `Element.goTo` marks the page as redirecting, and `Element.goToUnlessRedirecting` gives way to it.
- **http4k-web-datastar**: [Fix] `String.asScriptString()` quotes a string for a script element, so it can't end its quotes or the script.
- **http4k-ai-mcp-sdk**: [Fix] A streaming HTTP client that subscribes as soon as it receives a response gets that response replayed, so the http4k MCP client's `start()` no longer waits forever.
- **http4k-tools-hotreload**: [Fix] `InsertHotReloadScript` inserts its script once, before the last `</body>`.
- **http4k-testing-webdriver**: [Fix] `Http4kWebDriver.pageSource` shows the page as it is now, including text typed with `sendKeys`. It returns the response body as sent until the page changes.
- **http4k-serverless-lambda**: [Fix] `S3EventAdapter` ignores unknown fields in S3 event notifications, such as `hasObjectAnnotation`.
- **http4k-fanbelt**: [Fix] A `Node` that runs no jobs starts without the `fanbelt_jobs` table.
- **http4k-fanbelt**: [New] With `FANBELT_DEV=true`, every page a `Node` serves shows a debug panel. H/T @aharin

### v6.68.0.0-ee
- **http4k-***: Upgrade versions
- **http4k-wiretap**, **http4k-ai-a2a-sdk**: [Break] `Intercept.a2a` is in `http4k-wiretap`, in the same package. `http4k-ai-a2a-sdk` does not depend on `http4k-wiretap`. `http4k-wiretap` uses the A2A modules as `implementation` dependencies, so add `http4k-ai-a2a-sdk` or `http4k-ai-a2a-client` to use their types.
- **http4k-fanbelt**: [New modules] A framework for creating live, testable, multi-user web apps on http4k + Datastar.
- **http4k-fanbelt-exposed**: [New modules] Exposed backend support for Fanbelt (storage + backplane.
- **http4k-fanbelt-jooq**: [New modules] JOOQ backend support for Fanbelt (storage + backplane.
- **http4k-fanbelt-mysql**: [New modules] MySQL database support for Fanbelt.
- **http4k-fanbelt-postgres**: [New modules] Postgres database support for Fanbelt.
- **http4k-fanbelt-redis**: [New modules] Redis backplane support for Fanbelt.
- **http4k-fanbelt-testing**: [New modules] Tools for testing Fanbelt apps at multiple levels (domain/webdriver/playwright)
- **http4k-ops-opentelemetry**: `ServerFilters.OpenTelemetrySseMetrics` and `PolyFilters.OpenTelemetryMetrics` added.
- **http4k-ops-opentelemetry**: `AutoOpenTelemetryEvents` does not marshal an event that nothing would record.

### v6.67.0.0-ee
- **http4k-***: Upgrade versions, including Kotlin Dataframe to v1.0.0
- **http4k-connect-amazon-kms**: [Break] `CustomerMasterKeySpec`, `SigningAlgorithm`, `KeyUsage` and `EncryptionAlgorithm` are now string value types, not enums to enable different unknown keys to be used.  Change imports of a constant to go through `Companion` to fix.
- **http4k-connect-amazon-kms**: [Break] `CustomerMasterKeySpec` is renamed to `KeySpec`, as in the AWS API. A deprecated `typealias CustomerMasterKeySpec` remains. `KeyMetadata` has the new `KeySpec` field next to the deprecated `CustomerMasterKeySpec` field.
- **http4k-connect-amazon-kms**: [Break] `Sign` and `Verify` take `MessageType` as a value type (`RAW`, `DIGEST`, `EXTERNAL_MU`), not a `String`.
- **http4k-core**: [Behaviour change] `ResponseFilters.EtagSupport` hashes with SHA-256, so it works under a FIPS provider. The ETag values are new, so caches revalidate each resource once after the upgrade.
- **http4k-security-digest**: [Behaviour change] `ClientFilters.DigestAuth` answers only the RFC 7616 algorithms: `MD5`, `SHA-256` and `SHA-512-256`, each with its `-sess` variant.
- **http4k-security-oauth**: [Fix] A JSON Web Key Set parses when a key has a `key_ops` array or any other member that is not a string. `JsonWebKey` models elliptic curve, octet and post-quantum ML-DSA keys (`kty` `AKP` with `pub`, RFC 9964). It has no private-key members, so http4k never publishes `d` or `priv`.
- **http4k-security-core**: [Fix] `OrSecurity` runs the handler once, with the request as modified by the first passing `Security`, and returns the handler's response unchanged (including a 401). H/T @ulrikrasmussen for the implementation idea.
- **http4k-connect-amazon-kms-fake**: [Fix] `FakeKMS` signs and verifies `MessageType.DIGEST` for RSA and ECDSA keys as AWS does: it signs the digest you send, without hashing it again,
- **http4k-connect-amazon-kms-fake**: [Fix] `FakeKMS` creates real `ECC_SECG_P256K1` (secp256k1) keys that sign and verify with `ECDSA_SHA_256`.
- **http4k-server-netty**: [Fix] A request that Netty cannot decode does not reach your app. Netty answers it with `431 Request Header Fields Too Large` when its headers are over the limit, and with `400 Bad Request` otherwise.
- **http4k-server-jetty**, **http4k-server-jetty11**: `http2()` uses the JDK's TLS and names no TLS provider, so it gets the JDK's hybrid post-quantum key exchange where the JDK has it. Neither module depends on `alpn-boot`.
- **http4k-security-digest**: [Fix] `DigestAuthReceiver` answers every RFC 7616 algorithm: `SHA-512-256` (the JDK's `SHA-512/256`), and `MD5-sess`, `SHA-256-sess` and `SHA-512-256-sess` with the session HA1.
- **http4k-server-jetty**, **http4k-server-jetty11**, **http4k-server-apache**, **http4k-server-netty**, **http4k-server-ktornetty**, **http4k-server-ratpack**: The servers accept 32KB of request headers by default.
- **http4k-connect-amazon-kms**: ML-DSA (post-quantum) signing: `KeySpec.ML_DSA_44`, `ML_DSA_65`, `ML_DSA_87` and `SigningAlgorithm.ML_DSA_SHAKE_256`. Sign messages over 4096 bytes by computing the 64-byte mu (FIPS 204) locally and signing it with `MessageType.EXTERNAL_MU`.
- **http4k-connect-amazon-kms**: [New] ML-KEM (post-quantum) key encapsulation: `Encapsulate` and `Decapsulate` actions, and the `EncapsulationAlgorithm` value type (`ML_KEM`). Use them with `KeySpec.ML_KEM_512`, `ML_KEM_768` or `ML_KEM_1024` and `KeyUsage.ENCAPSULATE_DECAPSULATE`. 
- **http4k-connect-amazon-kms**: Constants for every value in the AWS API, including the HMAC, Ed25519, SM2 and ML-KEM key specs and their algorithms and key usages.
- **http4k-connect-amazon-kms-fake**: `FakeKMS` creates ML-KEM keys, and encapsulates and decapsulates with them. `Encapsulate` or `Decapsulate` with a key that is not ML-KEM gives `InvalidKeyUsageException`.
- **http4k-connect-amazon-kms-fake**: `FakeKMS` refuses `CreateKey` with a key spec it does not support. An elliptic curve key lists only the one signing algorithm that AWS allows for its curve.
- **http4k-connect-amazon-kms-fake**: `FakeKMS` signs and verifies with ML-DSA keys, as `RAW` (up to 4096 bytes) or `EXTERNAL_MU` (exactly 64 bytes). `Sign` and `Verify` refuse what AWS refuses, a message type the key cannot use, and an external mu of the wrong length. `CreateKey` and `DescribeKey` return the key spec and signing algorithms.
- **http4k-***: [New] Each module on maven.http4k.org has a signed CycloneDX 1.7 CBOM (cryptography bill of materials) next to its SBOM, as `<module>-<version>-cbom.json`. It lists the algorithms and protocols that the module's own code picks, and is empty for a module that uses no cryptography.
- **http4k-tools-verify**: Verifies the signature of each module's CBOM. A module of the same version as the plugin fails verification when it has no CBOM.

### v6.66.0.0-ee
- **http4k-***: Upgrade versions, including Forkhandles to v4.0.0.0.
- **http4k-***: Forkhandles upgrade has brought in changes to `values4k` which has a new Validation API. See (https://github.com/fork-handles/forkhandles/tree/trunk/values4k) for details.
- **http4k-validation**: [New module!] Lens extensions and problem details rendering (text, [RFC 9457](https://www.rfc-editor.org/info/rfc9457/)) based on `values4k`'s new API.
- **http4k-template-pebble**: [Break] Pebble 4.2.0 defaults to an allowlist for template method access, so templates can no longer call methods on your view models unless allowed. Allow your packages with the new `allowList()` helper: `PebbleTemplates(allowList("com.example"))`, or restore the previous behaviour with `BlacklistMethodAccessValidator` (deprecated by Pebble, slated for removal in 4.3.x). See (https://pebbletemplates.io/docs/guide/installation/#allowlist-mode).

### v6.65.0.0-ee
- **http4k-***: Upgrade versions
- **http4k-format-fory**: [Break] Fory now requires class registration, so untrusted payloads cannot name arbitrary classes to instantiate. The `Fory` object is replaced by `Fory { register<MyType>() }` - every type you marshal must be registered, either with `register<T>()` or with the standard `AutoMappingConfiguration` mappings.
- **http4k-connect-amazon-ses-fake**: [Unlikely Break] Accepts raw messages without a from/destination

### v6.64.0.0-ee 
- **http4k-***: Upgrade versions
- **http4k-realtime-core**: [Break] `ReportSseTransaction` and `ReportWsTransaction` (and `PolyFilters.ReportTransaction`) now report when the response is returned, in line with HTTP.
- **http4k-realtime-core**: [Fix] An SSE request that no route matches no longer passes through the route filters and is always unhandled.
- **http4k-connect-openfga**: [New module!] Client and fake for the OpenFGA authorization API.
- **http4k-compression***: Brotli native JARs are now automatically installed
- **http4k-compression**: `ContentEncoding.Brotli()` takes an optional `window`, which bounds encoder memory
- **http4k-testing-webdriver**: `Http4kWebDriver.drag()` fires a `DragEvent` on an element, through a new `PageBehaviour.dragged` hook, and refuses one that isn't showing
- **http4k-testing-webdriver-datastar**: Improve compatabiity with various Datastar expressions
- **http4k-core**: New `EventMetadata` lens to read and write the metadata attached to an `Event`.

### v6.63.0.0-ee
- **http4k-***: Upgrade versions
- **http4k-compression**: [New module!] `ContentEncoding.Brotli()` and `ContentEncoding.Zstd()` for use with the `Compression` filters. Zstd decoding enforces the 8MB window limit from RFC 9659 to bound decoder memory.
- **http4k-connect-ai-anthropic**: [Break] `AnthropicModels` updated to current models. Removed `Claude_Mythos_5`, `Claude_Opus_4_1` and `Claude_Sonnet_4_5`.
- **http4k-config**: [Break] Fix #1466 - Make multi-value EnvironmentSpec lens require a separator when defining lens.
- **http4k-ai-llm-gemini**: [Break] `GeminiModels` updated to current models. Removed Gemini 1.5, 2.0 and 2.5 models.
- **http4k-ai-llm-github**: [Break] Module removed as GitHub Models has been retired.
- **http4k-ai-llm-azure**: [Break] Removed `AzureGitHubModels` chat support as GitHub Models has been retired.
- **http4k-connect-ai-azure**: [Break] Removed GitHub Models `AzureAI.Http(token)` overload as GitHub Models has been retired.
- **http4k-core**: [Unlikely break] Improve description of mapped String lenses. H/T 0gawa
- **http4k-core**: [Fix] Keep line breaks in parsed HTTP message bodies. H/T @ItsDeadlyProgrammer
- **http4k-core**: [Fix] `ResponseFilters.EtagSupport` uses weak comparison and accepts lists and `*` in `If-None-Match`. H/T @wleeaf
- **http4k-core**: [Fix] `ClientCacheFilters` treats an invalid `Expires` header as already expired. H/T @wleeaf
- **http4k-core**: [Fix] Compressing a request (`RequestFilters.Compression`, and the deprecated `RequestFilters.GZip`) now corrects or removes a stale `content-length`, as already happened for responses.
- **http4k-***: [Fix #1627] Kotshi upgraded to 4.0.1, fixing bundled consumer ProGuard rules that broke every request/response under a minifying build.
- **http4k-web-datastar**: [Fix] `Request.isDatastar` and `Header.DATASTAR_REQUEST` now read the `Datastar-Request` header that Datastar actually sends.
- **http4k-core**: [Fix] `Header.ACCEPT_ENCODING` and `Header.CONTENT_ENCODING` treat `x-gzip` as `gzip` (RFC 9110 §8.4.1.3), so the `Compression` filters keep the deprecated filters' support for it. Note that decompressing filters now remove the `content-encoding` header, unlike the deprecated `GunZip` filters.
- **http4k-testing-webdriver**: [Fix] A find now sees the new page if the `PageBehaviour` navigated while catching up.
- **http4k-realtime-core**: New `ServerFilters.SseCompression(vararg ContentEncoding)` compresses event streams message by message (each message is flushed as a compressed chunk, sharing context with earlier ones - ideal for Datastar). Supported by the Jetty, Jetty 11, Undertow and Helidon servers; `SseResponse` gains `contentEncoding`. `PolyFilters.Compression` applies HTTP and SSE compression together.
- **http4k-core**: New negotiating `ServerFilters.Compression` / `ResponseFilters.Compression` / `RequestFilters.Decompression`, and client-side `ClientFilters.Compression` / `ClientFilters.Decompression` (`RequestFilters.Compression` / `ResponseFilters.Decompression`).
- **http4k-testing-webdriver-datastar**: The driver is now built from plugins, and you can add your own: an `AttributePlugin` models a `data-*` attribute the driver doesn't (or replaces a built-in), and a `WatcherPlugin` reacts to patched elements
- **http4k-testing-webdriver-datastar**: Closing or quitting the `DatastarWebDriver` closes the page's open streams. `actions()` logs the actions the page fired (method, full URI and status).
- **http4k-core**: Deprecated `ServerFilters.GZip`, `ClientFilters.GZip`, `ClientFilters.AcceptGZip`, `RequestFilters.GZip`, `RequestFilters.GunZip`, `ResponseFilters.GZip`, `ResponseFilters.GunZip` and both `GZipContentTypes` in favour of the `Compression`/`Decompression` filters with `ContentEncoding.Gzip()`. See above.
- **http4k-connect-amazon-dynamodb-fake**: Fake DynamoDB refuses unused expression attribute names and values. H/T @ItsDeadlyProgrammer
 
### v6.62.0.0-ee
- **http4k-***: Upgrade versions, including possibly breaking OpenTelemetry upgrade (see below)
- **http4k-ops-opentelemetry**: [Possible Break] OpenTelemetry 1.67 returns no-op tracers when the `SdkTracerProvider` has no span processors (including when no tracer provider is set at all), so the tracing filters will silently produce no spans. Fix: register a span processor.
- **http4k-core**: [Break - Java only] `Body.EMPTY` is no longer a static field. Java callers should use `Body.getEMPTY()` instead.
- **http4k-connect-ai-openai-***: [Break] `OpenAIModels` updated to current models.
- **http4k-ops-opentelemetry**: [Possible Break] OpenTelemetry 1.67 returns no-op tracers when the `SdkTracerProvider` has no span processors (including when no tracer provider is set at all), so the tracing filters will silently produce no spans. Fix: register a span processor.
- **http4k-core**: [Possible Break] `Header.ACCEPT_ENCODING` and `Header.CONTENT_ENCODING` lenses now lowercase content-coding names, which are case-insensitive (RFC 9110, section 8.4.1).
- **http4k-core**: [Possible Break] `PriorityList.preferred()` (and so content negotiation routing) now follows RFC 9110: options weighted `q=0` are never selected, an explicit range overrides a `*` wildcard, and options of equal weight are selected in server (offered) order rather than client header order.
- **http4k-template-thymeleaf**: [Unlikely break] `ThymeleafTemplates.Caching`/`HotReload` now canonicalize the resolved template path.
- **http4k-core**: [Fix #1630] Class initialization deadlock between Body and MemoryBody
- **http4k-ai-llm-typesafe**: [New module!] `Decide` implementation backed by the TypeSafe AI "System One" API.
- **http4k-ai-llm-core**: New `Decide` interface for structured decisions (choice, score, yes/no questions with probabilities) evaluated against a piece of state.
- **http4k-server-helidon**: SSE is now written directly to the response rather than via Helidon's `SseSink`, so SSE responses honour their status code, and messages use the same wire format as other servers (eg. pings are `:` comments).
- **http4k-postbox**: New `ScheduledPostboxProcessing` replaces the now-deprecated `PostboxProcessing`. More testable and allows for external scheduler to be used (eg. time4k DeterministicScheduler for tests).
- **http4k-ai-llm-core**: New `Decide` interface for structured decisions (choice, score, yes/no questions with probabilities) evaluated against a piece of state.
- **http4k-connect-ai-openai-***: Support for the Decisions API (`POST /v1/decisions`, `gpt-6-luna`) in the client and `FakeOpenAI`, with a pluggable `DecisionAnswerer`.
- **http4k-ai-llm-openai**: `Decide` implementation backed by the OpenAI Decisions API, including image input.
- **http4k-ai-llm-core**: `ModelParams` gains an optional `reasoningEffort` (new `ReasoningEffort` value type in `http4k-ai-core`). 
- **http4k-realtime-core**: Fix SSE so that routed requests are passed through to the Sse object
- **http4k-realtime-core**: `ServerFilters.CatchAllSse` (and so `PolyFilters.CatchAll`) now also catches exceptions thrown by the SSE consumer.
 in server (offered) order rather than client header order.
- **http4k-testing-webdriver**: `PageBehaviour` can be built from the browser's handler
- **http4k-testing-webdriver-datastar**: Supports `data-init`, page-relative action URLs, cookies on actions, and live (unbounded) event streams.

### v6.61.0.0 
- **http4k-***: Upgrade versions, including Gradle and Kondor to v3 -> v4 (possible API break)
- **http4k-testing-webdriver**: [Breaking] Underlying library has started using Nullable annotations, so there might be breaks to fix
- **http4k-connect-ai-typesafe-***: [New module!] TypeSafe AI "System One" client
- **http4k-connect-ai-typesafe-fake***: [New module!] TypeSafe AI "System One" fake

### v6.60.0.0
- **http4k-***: Upgrade versions 
- **http4k-security-digest**: [Break] Proper support for Digest `auth-int` QoP. `DigestEncoder.invoke` gains a required `entityBody` parameter and `DigestAuthProvider.verify` now takes the `Request`. Note that auth-int requires buffering the request body in memory to hash it.

### v6.59.0.0
- **http4k-***: Upgrade versions & Gradle
- **http4k-ai-core**: [Break] `toCompletionSequence` is replaced by `toSseSequence` and `toJsonLinesSequence`.
- **http4k-web-htmx**: [Break] Upgrade to HTMX 4.0.0 so webjars will have changed URL and version we are shipping. If you're not on HTMX 4 then expect breaks.
- **http4k-connect-ai-anthropic-***: [Break] The Messages API model is much more complete, so a few things move. In rough order of how likely you are to hit them:
    - Handling response content: `Content` has many more arms plus an `Unknown`.
    - Setting a system prompt: `system` is a `List<Content.Text>` rather than a `SystemPrompt`.
    - Using tools: `Tool(name, description, schema)` becomes `Tool.User(name, schema, description)`, and `ToolResult.content` is a `List<Content>` rather than `Any`.
    - Sending images: `Source(data, mediaType)` becomes `Source.Base64(data, mediaType)`.
    - Streaming: `MessageGenerationEvent` gains `StopMessage` at the end of the stream and an `Unknown` arm, and `Error` carries `ErrorDetail(type, message)`.
- **http4k-postbox**: [New module!] Reliable asynchronous processing of HTTP requests using http4k's uniform transactional outbox/inbox pattern 
- **http4k-connect-amazon-cognitoidentity-fake**: [New module!] Amazon Cognito Identity fake, backed by a `Storage<StoredIdentity>`. One identity per pool and set of logins, as the real service does. H/T @torfinnberset
- **http4k-connect-amazon-xray**: [New module!] AWS X-Ray read APIs, covering `GetTraceSummaries` and `BatchGetTraces`. Segment documents are returned as the raw JSON X-Ray stores; the root-cause structures of a trace summary are not modelled. H/T @torfinnberset
- **http4k-connect-amazon-xray-fake**: [New module!] AWS X-Ray fake, backed by a `Storage<StoredTrace>`. It evaluates `annotation.<key> = "<value>"` filter expressions and refuses any other, rather than answering with every trace in the window. H/T @torfinnberset
- **http4k-format-kotlinx-serialization**: [Fix #1609] Parse rejects top-level arrays, silently dropping OpenAPI examples for list bodies. H/T @cies
- **http4k-format-jackson-csv**: [Fix] CSV deserialization column ordering and unknown columns handling H/T @aharin
- **http4k-connect-amazon-dynamodb-fake**: [Fix] failed `TransactWriteItems` now returns the same `TransactionCanceledException` error as DynamoDB, with a reason for each item. H/T @torfinnberset
- **http4k-connect-ai-anthropic-***: [Fix] `temperature`, `top_k` and `top_p` only sent when set. Opus 4.7+, preventing request failure.
- **http4k-ai-llm-anthropic**: [Fix] Claude 5 models return a `Thinking` block by default, which the chat shim rejected.
- **http4k-connect-ai-anthropic-fake**: [Fix] Streamed responses emit a complete event sequence.
- **http4k-connect-amazon-iot**: `DescribeCertificate`, which reads a certificate's status, owner, mode and validity window from its id. H/T @torfinnberset
- **http4k-connect-amazon-iot-fake**: `DescribeCertificate`, backed by a `Storage<StoredCertificate>`. H/T @torfinnberset
- **http4k-connect-amazon-sqs**: `ChangeMessageVisibility`, which returns a received message to the queue early (timeout 0) or extends the time a consumer holds it. H/T @torfinnberset
- **http4k-connect-amazon-sqs-fake**: `ChangeMessageVisibility`. Received messages stay visible in the fake, so the call only checks that the queue exists. H/T @torfinnberset
- **http4k-core**: [Deprecation] Align ResponseLens/ResponseKet lenses with Request equivalents. H/T @aharin

### v6.58.1.0
- **http4k-***: Upgrade versions & Gradle
- **http4k-template-kotlinx-html**: [New module!] Renders `kotlinx-html` DSL views as http4k `TemplateRenderer`s.

### v6.58.0.0
- **http4k-***: Upgrade versions, including Swagger UI upgrade (path change)
- **http4k-serverless-tencent**: [Possible break] Removed the dependency on `com.tencentcloudapi:scf-java-events`, which has been abandoned since its last release in June 2021 and has no replacement artifact. Vendored dependent classes. The module has no third-party runtime dependencies at all.
- **http4k-format-fory**: [New module!] Support for Apache Fory binary serializationn.
- **http4k-connect-amazon-dynamodb-fake**: [Fix] `REMOVE #a, #b` now parses. Targets could previously only be separated by whitespace, so an update removing two attributes failed.
- **http4k-connect-amazon-route53-fake** - Escape wildcard characters in record name. H/T @youdie006

### v6.57.2.0
- **http4k-***: Upgrade versions
- **http4k-connect-amazon-iot**: [New module!] AWS IoT Core control plane, covering the Jobs operations (`CreateJob`, `DescribeJob`, `DescribeJobExecution`, `ListJobExecutionsForThing`, `CancelJob`, `DeleteJob`), the stream operations devices pull files over MQTT from (`CreateStream`, `DescribeStream`, `ListStreams`, `UpdateStream`, `DeleteStream`) and `DescribeEndpoint`.
- **http4k-connect-amazon-iot-fake**: [New module!] AWS IoT Core control plane fake, backed by a `Storage<StoredJob>` and a `Storage<StoredStream>`.
- **http4k-connect-amazon-iotjobsdataplane**: [New module!] AWS IoT Jobs Data Plane client - the device side of Jobs - supporting `GetPendingJobExecutions`, `DescribeJobExecution` (including `$next`), `StartNextPendingJobExecution` and `UpdateJobExecution`. It signs as `iot-jobs-data` against the account's `data.jobs.iot.<region>.amazonaws.com` endpoint.
- **http4k-connect-amazon-iotjobsdataplane-fake**: [New module!] AWS IoT Jobs Data Plane fake. Takes the same `Storage<StoredJob>` as `FakeIot`, so one store passed to both gives the control plane and the device API a single jobs state.
- **http4k-connect-amazon-dynamodb**: [Fix] `ConditionalCheckFailed.Message` is now read from the `message` field DynamoDB actually sends (lower-cased, as on its other error bodies), so deserialising a real conditional-write failure no longer throws instead of returning the `Item` the caller asked for. DynamoDB Local spells it `Message`, so both are accepted. The property keeps its name, so existing callers compile; the fake now emits the same spelling as AWS.
- **http4k-connect-amazon-sqs**: `SQSMessage` gains `systemAttributes` (the `Attributes` map SQS reports on a received message); `SentMessage` and `SendMessageBatchResultEntry` gain the previously-dropped `MD5OfMessageSystemAttributes`; `ReceiveMessage` gains `MessageSystemAttributeNames`, the selector which supersedes the deprecated `AttributeNames`. The attribute names SQS uses are available as `MessageSystemAttributeName`, and `MessageFieldsDto.toSqs()` is now public so the checksums can be computed outside the module. All new fields are defaulted, and each type keeps its previous primary constructor as a secondary, so existing bytecode still links (only the synthetic `copy` of a `data class` unavoidably changes shape).
- **http4k-connect-amazon-sqs-fake**: [Fix] A send no longer drops its FIFO fields: `MessageGroupId`, `MessageDeduplicationId` and `MessageSystemAttributes` are recorded alongside the `SenderId`, `SentTimestamp` and (on a `.fifo` queue) `SequenceNumber` SQS itself populates, and `ReceiveMessage` reports them in `Attributes`, honouring the request's selection. A `.fifo` queue now deduplicates as SQS does: repeating a `MessageDeduplicationId` within 5 minutes of the accepted send succeeds and reports the original `MessageId`/`SequenceNumber` without enqueueing again - but with the checksums of the request just received, since SQS digests what it was sent even when it deduplicates it away. `FakeSQS` gains defaulted `deduplication`, `queueConfig` and `clock` constructor parameters.
- **http4k-connect-amazon-dynamodb-fake**: [Fix] `attribute_type(#a, :t)` - the only form real DynamoDB accepts, with the type passed as an expression attribute value - now parses, resolved through the request's `ExpressionAttributeValues`. It previously failed to parse (escaping as a 500 on `UpdateItem`), so conditions written for the real service could not run against the fake. The bare-name form (`attribute_type(a, S)`), which the fake has always accepted and real DynamoDB rejects, still parses.
- **http4k-connect-amazon-dynamodb-fake**: [Fix] An expression naming an undefined `#name` or `:value` (or a malformed `attribute_type` operand) is now reported as the 400 `ValidationException` the real service answers with, instead of escaping as a 500 - by the conditional writes (`PutItem`/`UpdateItem`/`DeleteItem`/`TransactWriteItems`) as well as `Scan`/`Query`. As at DynamoDB it is a *request* error, checked before the expression is evaluated, so `AND`/`OR` short-circuiting cannot hide it - and it stays distinct from the `ConditionalCheckFailedException` a condition which resolved and came out false still produces.
- **http4k-connect-amazon-dynamodb-fake**: [Fix] `PutItem`, `UpdateItem`, `DeleteItem` and `BatchWriteItem` now serialise their read-modify-write on the table storage - the monitor `TransactWriteItems` already synchronises on - so two concurrent writes to the same table can no longer both read the pre-write table and have the loser overwrite the winner.
- **http4k-connect-amazon-cognito**: Added `AdminSetUserMFAPreference` and `SetUserMFAPreference` actions (with `SMSMfaSettingsType`/`SoftwareTokenMfaSettingsType`/`EmailMfaSettingsType`/`WebAuthnMfaSettingsType` models), so a user's MFA factors can be enabled and a preferred factor chosen. The fake supports both.

### v6.57.1.0
- **http4k-***: Republish 6.57.0.0 due to broken release

### v6.57.0.0
- **http4k-***: Upgrade versions
- **http4k-server-undertow***: [Unlikely break] SSE now falls back to HTTP handler if the request is not handled.
- **http4k-connect-amazon-dynamodb**: [Unlikely Break] `DynamoDbContract.table` (testFixtures) is now an abstract property supplied by the implementing test, instead of a `get()` which recomputed `TableName.sample(suffix = uuid(0))` on every access: against an implementation whose `uuid()` is random (`RealAwsContract`), `create()` made one table and the test bodies then addressed a different, non-existent one. `LocalDynamoTest` had already had to override it to work around this; implementations that relied on the default now supply a fixed name.
- **http4k-connect-amazon-iotdataplane**: [New module!] AWS IoT Core Data Plane client supporting Publish, GetThingShadow, UpdateThingShadow, DeleteThingShadow, ListNamedShadowsForThing, GetRetainedMessage, ListRetainedMessages and DeleteConnection.
- **http4k-connect-amazon-iotdataplane-fake**: [New module!] AWS IoT Core Data Plane fake which records published messages for test assertions, stores Thing Shadows, and serves the retained messages that its retained publishes create.
- **http4k-api-jsonschema***: Ability to chain schema model namer. H/T @potfur
- **http4k-connect-amazon-dynamodb**: Added `DescribeTimeToLive` and `UpdateTimeToLive` actions (with `TimeToLiveStatus`/`TimeToLiveDescription`/`TimeToLiveSpecification` models), so callers can read and set a table's TTL configuration. The fake supports both.
- **http4k-connect-amazon-cognito**: Support for the `USER_AUTH` choice-based sign-in flow: `AuthFlow` gains `USER_AUTH`, `ExplicitAuthFlow` gains `ALLOW_USER_AUTH`, and `AuthInitiated` gains the `AvailableChallenges` list Cognito returns when the user can choose a sign-in method.

### v6.56.0.0
- **http4k-***: Upgrade versions
- **http4k-testing-webdriver-datastar**: [Break] Datastar attributes now use the 1.0 colon separator (e.g. `data-on:click`, `data-bind:foo`, `data-computed:total`) instead of the removed 0.x hyphen form.
- **http4k-connect-amazon-dynamodb-fake**: [Unlikely Break] `UpdateResult.ConditionFailed` is now a `data class` carrying the item to report back, rather than a `data object`.
- **http4k-multipart**: [Fix] MultipartFormBody cannot be constructed on read-only filesystems.
- **http4k-connect-amazon-dynamodb-fake**: [Fix] A conditional `DeleteItem` is now evaluated. The `ConditionExpression` was previously ignored outright, so a guarded delete always succeeded against the fake - including inside `transactWriteItems`, where a failing condition now correctly cancels the transaction.
- **http4k-connect-amazon-dynamodb-fake**: [Fix] Fake DynamoDB attribute_exists condition for missing item will always succeed for key
- **http4k-connect-amazon-dynamodb**: `PutItem`, `UpdateItem` and `DeleteItem` gain `ReturnValuesOnConditionCheckFailure`, so a failed conditional write can return the record which blocked it (DynamoDB reports it in the error body). The enum and `TransactWriteItem`'s support for it already existed.
- **http4k-api-openapi**: add support for a JSON schema dialect selector in swagger ui.  H/T @dzappold
- **http4k-platform-k8s**: add k8s server extension for PolyHandler. H/T @dzappold
- **http4k-testing-webdriver** - Specify locator name for a better debugging experience H/T @tamj0rd2

### v6.55.0.0
- **http4k-***: Upgrade versions including Toon to v2.0.0
- **http4k-server-undertow**: [Unlikely Break] The request URI is now built from Undertow's raw request target instead of the already-decoded `getRelativePath()`
- **http4k-server-apache**: [Unlikely Break] The request path and query are now built from the raw request-target.
- **http4k-client-jetty**: [Fix] A request carrying both a body and an explicit `Content-Length` header no longer produces a duplicate `Content-Length` on the outgoing request.
- **http4k-multipart**: [Unlikely Break] Nested `multipart/mixed` parts are now rejected with a `ParseError` instead of being parsed recursively, bounding parser stack usage on crafted inputs. The unbounded 3-argument `StreamingMultipartFormParts.parse` overload now applies a default 10MB stream-length cap.
- **http4k-core**: [Unlikely Break] Cookie values are now percent-encoded on serialization so `;`, `,` and control characters can no longer be interpreted as additional cookie attributes; the same characters are stripped from `Domain`/`Path` attributes. Existing quoting of normal values is unchanged.
- **http4k-core**: [Unlikely Break] `DefaultCookieStorage` now only accepts a `Set-Cookie` `Domain` that domain-matches the origin host, and rejects dotless public-suffix domains (e.g. `com`). Host-only and exact-host cookies (e.g. `localhost`, `example.co.uk`) are unaffected.
- **http4k-realtime-core**/**http4k-ai-mcp-sdk**: [Unlikely Break] The HTTP transport now enforces DNS-rebind protection via the new `ServerFilters.HttpRebindProtection`.
- **http4k-connect-mpp**/**http4k-ai-mcp-mpp**: [Break] `MppVerifier.verify` now receives the server-issued `Challenge` alongside the `Credential`, so verifiers can bind the payment to the challenge the server issued (checking `id`/`opaque`, `expires` and single-use), closing a bypass/replay gap. The HTTP, MCP and tool filters now reject a credential whose payment fields (`realm`/`method`/`intent`/`request`) don't match an offered challenge, before invoking the verifier. A malformed `Authorization: Payment` header now returns a `402` `malformed-credential` problem instead of a `500`.
- **http4k-security-webauthn**: [Unlikely Break] `Passkeys.passwordless(...)` now defaults to `userVerification = REQUIRED`.
- **http4k-core**: Hardened docs: extracted path parameters are percent-decoded and may contain `/`, `\` or `..`, so should be treated as untrusted; clearer warnings on the deliberately-loose `ReverseProxyHostMatcher.Contains` and on `CorsPolicy.UnsafeGlobalPermissive`.
- **http4k-api-ui-swagger-**: [Fix] OAuth URI is not quoted properly
- **http4k-core**: [Fix] `Body.webForm`/form parsing no longer truncates field values containing `=` (e.g. base64 padding); the value is now preserved intact.
- **http4k-serverless-lambda**: [Fix] The API Gateway V1 and Application Load Balancer adapters now merge multi-value headers/query params.
- **http4k-serverless-lambda**: [Fix] A request that fails to parse no longer reflects the exception message into the `BAD_REQUEST` response body.
- **http4k-serverless-tencent**: [Fix] Requests with no query parameters no longer NPE.
- **http4k-serverless-openwhisk**: [Fix] An event missing `__ow_method` now returns `NOT_IMPLEMENTED` instead of throwing an NPE.
- **http4k-connect-x402**/**http4k-ai-mcp-x402**: The payment filters (HTTP + MCP) gain an optional `resourceFor` lambda; when supplied, a payment is rejected with `402` unless `payload.resource` matches, so a payment signed for one resource can't be replayed against another. Off by default (standard behaviour unchanged).
- **http4k-template-pug4j**: The file-backed `Caching` renderer now applies the same canonical-path containment check as `HotReload`, rejecting template paths that escape the base directory.
- **http4k-core**: `URLConnectionHttpClient` now accepts a `BodyMode` (defaulting to `Memory`), allowing responses to be streamed rather than always buffered fully into memory.
- **http4k-security-webauthn**: Minor hardening and robustness improvements to passkey verification

### v6.54.0.0
- **http4k-***: Upgrade versions including Pug to v3.0.0
- **http4k-template-pug4j**: [Breaking] Pug4J upgrade to v3.0.0 now uses a PugEngineBuilder instead of a PugConfiguration. The API is broadly the same (hopefully better!)
- **http4k-api-openapi**: [Unlikely break] Updated to support OpenApi 3.2.0, with various extra fields such as License and JSON Schema dialect.
- **http4k-testing-webdriver-datastar**: [New module!] Datastar-enabled WebDriver implementation
- **http4k-security-webauthn**: [New pro module!] Support for passkeys and passwordless login.
- **http4k-core**: [Fix] Incorrect gzip content length in streaming mode. H/T @adamschoenemann
- **http4k-core**: [Fix] Handle UTF-8 percent-encoding for supplementary-plane characters in URI path segments
- **http4k-connect-github**: [Fix] `HttpGitHub` will now properly authorize requests.  H/T @oharaandrew314
- **http4k-connect-github**: Add `GetAuthedUserEmails` and `GetAuthedUserPublicEmails` actions. H/T @oharaandrew314
- **http4k-connect-github-fake**: Implement `FakeGitHub` for all supported actions.  H/T @oharaandrew314
- **http4k-connect-ksp-generator**: [Fix] Resolve several cases of non-deterministic ksp behaviour, causing extensions to silently fail generation.  H/T @oharaandrew314

### v6.53.0.0
- **http4k-***: Upgrade versions including Kotlin to 2.4.0
- **http4k-testing-webdriver**: Http4kWebDriver supports multiple file upload H/T @savagematt

### v6.52.0.0
- **http4k-security-digest**: [Break] `ServerFilters.DigestAuth` and `DigestAuthProvider` now can have a `DigestAlgorithm` enum (`MD5` / `SHA_256`).
- **http4k-ai-a2a-sdk**: [Unlikely Break] `PushNotificationSender.Http` now takes a `PushNotificationUrlPolicy`.
- **http4k-ai-mcp-client**: [Unlikely Break] `DiscoveredMcpOAuth` rejects cross-origin `resource_metadata` and the legacy `auth_server` directive from `WWW-Authenticate`; discovery now falls through to `.well-known/oauth-protected-resource` at the resource origin.
- **http4k-ai-mcp-x402**: [Unlikely Break] `X402ToolFilter` and `McpFilters.X402PaymentRequired` now take a `SettlementMode`.
- **http4k-api-jsonrpc**: [Unlikely Break] `RoutingJsonRpcHandler` now caps batch requests at 100 elements; oversized batches are rejected with a single `Invalid Request` error instead of being processed.
- **http4k-bridge-micronaut**: [Unlikely Break] `HttpRequest.asHttp4k()` returns `null` for an unrecognised HTTP method (was `IllegalArgumentException`); the fallback controller responds with `501 Not Implemented` in that case.
- **http4k-connect-storage-core**: [Unlikely Break] `Storage.Disk` now canonicalises and containment-checks the `key` parameter on `get`/`set`/`remove`; keys whose resolved path escapes the configured directory are silently treated as missing.
- **http4k-connect-storage-http**: [Unlikely Break] `Storage.Http` now URL-encodes the `key` before interpolating it into the request path.
- **http4k-connect-storage-jdbc**: [Fix] `Storage.Jdbc` now escapes `LIKE` metacharacters (`%`, `_`, `\`) in `keyPrefix`, so `keySet("%")`/`removeAll("%")` no longer over-match. Implemented via Exposed's `LikePattern.ofLiteral`.
- **http4k-connect-storage-redis**: [Fix] `Storage.Redis` now escapes glob metacharacters (`*`, `?`, `[`, `]`, `\`) in `keyPrefix`, so `keySet("*")`/`removeAll("*")` no longer over-match.
- **http4k-multipart**: [Unlikely Break] Disk-spilled multipart parts (via `DiskLocation.Temp`/`Permanent`) are created with owner-only POSIX permissions where the underlying filesystem supports them.
- **http4k-realtime-core**: [Unlikely Break] `InputStream.chunkedSseSequence()` now caps the in-progress message buffer(10 MB by default).
- **http4k-security-oauth**: [Unlikely Break] `AuthServerDiscovery.fromProtectedResource` now requires the metadata `resource` to match the expected resource at a path-segment boundary,
- **http4k-server-jetty**: [Unlikely Break] WebSocket message aggregation is now capped at 10 MB.
- **http4k-server-jetty***: [Unlikely Break] SSE event name and id are now CR/LF-stripped before being written to the wire (matching `SseMessage.Event.toMessage()`).
- **http4k-server-jetty11**: [Unlikely Break] WebSocket message aggregation is now capped at 10 MB.
- **http4k-server-netty**: [Unlikely Break] WebSocket message aggregation is now capped at 10 MB.
- **http4k-server-undertow**: [Unlikely Break] Default Undertow builder now caps request bodies at 10 MB.
- **http4k-serverless-lambda**: [Unlikely Break] `ApiGatewayV1`, `ApplicationLoadBalancer`, and `ApiGatewayRest` response adapters now also emit `multiValueHeaders`, preserving duplicate response headers (e.g. multiple `Set-Cookie`).
- **http4k-webhook**: [Unlikely Break] `HmacSha256.Signer` rejects a `WebhookId` containing the signing delimiter `.`; `HmacSha256.Verifier` returns `false` for the same.
- **http4k-ai-mcp-sdk**: [Fix] MCP transports now contain optional CorsPolicy to apply to traffic. Defaults to null to avoid breaking existing usages.
- **http4k-ai-mcp-sdk**: [Fix] `DirectoryResources` in `Recursive` mode no longer permits reading a sibling.
- **http4k-connect-storage-core**: [Fix] `Storage.InMemory().removeAll(keyPrefix)` now returns `true` only when at least one key was actually removed (was returning `true` whenever the map was non-empty, even if no keys matched the prefix).
- **http4k-connect-storage-http**: [Fix] `Storage.Http().keySet(keyPrefix)` no longer returns `{""}` when the server replies with an empty body; empty lines are filtered out.
- **http4k-format-moshi-yaml**: [Fix] SnakeYAML is now constructed with `SafeConstructor` instead of `Constructor`.
- **http4k-multipart**: [Fix] `multipartIterator()` now selects the `boundary` directive from `Content-Type` by name.
- **http4k-multipart**: [Fix] `DiskLocation.Temp`/`Permanent` no longer use the multipart `filename` as the on-disk temp-file prefix.
- **http4k-multipart**: [Fix] `MultipartFormBody.from(...)` now closes the underlying `DiskLocation` on parse failure.
- **http4k-realtime-core**: [Fix] `SseMessage.Data.toMessage()` and `SseMessage.Event.toMessage()` now safer.
- **http4k-security-digest**: [Fix] `DigestCredential.fromHeader` no longer throws on an `Authorization` header containing only the scheme; the request now receives the standard challenge instead of a 500.
- **http4k-server-netty**: [Fix] A WebSocket-upgrade request with a non-standard HTTP method no longer throws `IllegalArgumentException`.
- **http4k-template-freemarker**: [Fix] `FreemarkerTemplates.safeConfiguration(...)` now sets `newBuiltinClassResolver = TemplateClassResolver.SAFER_RESOLVER` and disables `?api`
- **http4k-wiretap**: [Fix] `MermaidDiagramView` no longer renders captured Mermaid source with `?no_esc`
- **http4k-template-freemarker**: Adds `FreemarkerTemplates.safeConfiguration(...)` factory.
- **http4k-ai-a2a-sdk**: Added PushNotificationUrlPolicy so urls can be validated.

### v6.51.0.0
- **http4k-***: Upgrade versions
- **http4k-server-netty**: [Unlikely Break] Add websocket heartbeat monitor.  H/T @oharaandrew314
- **http4k-security-digest**: [Unlikely Break] `DigestAuthReceiver` to generate challenge response with correct URI.  H/T @oharaandrew314
- **http4k-core**: Adds a `maxDecompressedSize: Long` parameter to `RequestFilters.GunZip`, `ResponseFilters.GunZip`, `ServerFilters.GZip`, `ServerFilters.GZipContentTypes`, `ClientFilters.GZip`, `ClientFilters.AcceptGZip`, and the underlying `Body.gunzippedStream`.

### v6.50.0.0
- **http4k-template-pug4j**: [Unlikely break] `Pug4jTemplates.HotReload` now canonicalizes the resolved template path against `baseTemplateDir` and rejects any `ViewModel.template()` that escapes the base.
- **http4k-security-digest**: [Unlikely break] `DigestAuthProvider.verify` now also rejects credentials whose `uri` parameter does not match the actual request URL.
- **http4k-ai-mcp-***: [Unlikely Break] MCP session and message IDs now derive from `SecureRandom` by default.
- **http4k-security-oauth**: [Unlikely break] OAuth server now persists a nonce for any `openid` scope (previously only `CodeIdToken`) and `validateNonceAfterToken` fail-closes when the token-endpoint id_token is missing or its nonce mismatches. 
- **http4k-format-xml**: [Unlikely break] `defaultXmlParsingConfig` now sets `disallow-doctype-decl` and `FEATURE_SECURE_PROCESSING`, so `Body.xml()`/`asXmlDocument()` reject any document with a `<!DOCTYPE>`.
- **http4k-webhook**: [Unlikely break] `ServerFilters.VerifyWebhookSignature` now also rejects messages whose `webhook-timestamp` is more than `tolerance` away from `clock.instant()` (default tolerance `5.minutes`, clock `Clock.systemUTC()`), per the Standard Webhooks scheme. Captures of valid webhooks can no longer be replayed indefinitely. Pass a `Clock.fixed(...)` to control timing in tests.
- **http4k-multipart**: [Unlikely break] `MultipartFormBody.from`, `multipartIterator()` and `Body.multipartForm(...)` cap the body at 10MB and 1000 parts by default. Pass `maxStreamLength`/`maxPartCount` to override.
- **http4k-serverless-lambda**: [Unlikely break] Single-value headers from API Gateway/ALB events are no longer split on commas; values that legitimately contain commas (e.g. `X-Forwarded-For: client, proxy1, proxy2`) now reach the handler intact. True multi-values continue to flow via `multiValueHeaders`.
- **http4k-connect-github**: [Fix] `Header.X_HUB_SIGNATURE_256` lens no longer crashes on an `X-Hub-Signature-256` header missing the `sha256=` prefix; `VerifyGitHubSignatureSha256` now returns `401` for malformed signatures instead of `500`.
- **http4k-ai-llm-azure**: [Fix] `AzureClient` now attaches the API key as an outbound `Authorization: Bearer` header (was wired to the inbound `ServerFilters.BearerAuth` checker.
- **http4k-config**: [Fix] `Secret.toString()` and `Secret.hashCode()` no longer expose a stable hash of the plaintext (was `Secret(hashcode = <Arrays.hashCode-of-plaintext>)`); `Secret.equals` returns `false` for non-`Secret` inputs instead of throwing `ClassCastException`.
- **http4k-multipart**: [Fix] A multipart part whose first header line begins with whitespace (a folded-header continuation with nothing to continue) now raises a `ParseError` instead of crashing with `NullPointerException`.
- **http4k-ops-opentelemetry**: [Fix] OpenTelemetry tracing strips `user:pass@` userInfo from request URIs before writing them to span attributes (`url.full`, legacy `http.url`) and the default span name, so basic-auth-in-URL credentials no longer reach the tracing backend.
- **http4k-security-oauth**: [Fix] Server-side PKCE is now enforced — `code_challenge` is stored at authorize and an S256 `code_verifier` is required at token. `code_challenge_method=plain` is rejected per RFC 7636 §7.2.
- **http4k-security-oauth**: [Fix] Post-callback redirect strips scheme/authority and collapses leading `/` and `\` runs, neutralizing open-redirects of the form `//evil.com` and `/\evil.com`.
- **http4k-security-oauth**: [Fix] `AuthRequest` is re-validated at `AuthenticationComplete`; CSRF/nonce compare is null/blank-safe; several `redirectUri!!` NPEs replaced with typed `InvalidAuthorizationRequest`.
- **http4k-security-oauth**: Adds opt-in `requirePkce: Boolean = false` on `OAuthServer`. When `true`, every authorize/token exchange must use PKCE (recommended per RFC 9700).
- **http4k-security-oauth**: [Fix] `AuthServerDiscovery` rejects a scheme-less resource pointing at root.
- **http4k-security-oauth**: `requirePkce` is exposed on the underlying `GenerateAccessToken` / `GenerateAccessTokenForGrantType` / `AuthorizationCodeAccessTokenGenerator`, mitigating potential PKCE downgrade.
- **http4k-security-digest**: [Fix] `DigestAuthProvider.verify` now hashes with the configured `algorithm` instead of hardcoded MD5.
- **http4k-***: Secret-bearing value types are now `hidden()` so their raw value no longer surfaces in `toString()`.

### v6.49.0.0
- **http4k-***: Upgrade versions
- **http4k-core**: [Break] `reverseProxy()`/`reverseProxyRouting()` now default to `Exact` host matching instead of `Contains`, so a request Host header that merely contains a configured virtual host (e.g. `host1.evil.com` for vhost `host1`) no longer routes to it. Pass `matcher = Contains` to opt back into substring matching.
- **http4k-core**: [Unlikely break] `ExecutorService.withRequestTracing()` applies a `defaultTimeout` (60s by default, configurable) to the untimed `invokeAll`/`invokeAny` so a slow or dead task can no longer pin pool threads indefinitely. No code change needed; only affects callers whose tasks legitimately ran longer than default.
- **http4k-core**: [Unlikely break] `Header.AUTHORIZATION_BASIC` / `Request.basicAuthentication()` now return `null` for any malformed Basic credentials (wrong scheme, invalid base64, or no colon in the decoded value) instead of manufacturing `Credentials("", "")`. Lets callers reliably distinguish absent/invalid credentials from genuinely empty ones.
- **http4k-server-netty**: [Unlikely break] Cap aggregated request body size at 10MB (was unbounded ~2GB) to prevent OOM; oversized requests now get a `413 Request Entity Too Large`. Duplicate and modify the `Netty` class if you need a different limit.
- **http4k-core**: [Unlikely break] Cap GZip decompression at 10MB (was unbounded) to prevent possible OOM; oversized requests through `ServerFilters.GZip`/`RequestFilters.GunZip` now get a `413 Request Entity Too Large`, and decompressing elsewhere throws `SizeLimitExceededException`. Duplicate and modify the `Gzip` functions if you need a different limit.
- **http4k-core**: [Unlikely break] `ServerFilters.Cors` no longer emits the spec-invalid `Access-Control-Allow-Origin: *` together with `Access-Control-Allow-Credentials: true`.
- **http4k-core**: [Fix] `bearerToken()` extracts the token for any casing of the `Bearer` scheme (e.g. `BEARER`), instead of returning the raw header value.
- **http4k-core**: [Fix] Improve safe path parsing in `ResourceLoader.Classpath`
- **http4k-core**: [Deprecation] Add `Sha256` (with `hash` and `hmac`) and deprecate `HmacSha256`, whose `hash` was misleadingly unkeyed SHA-256. Replace `HmacSha256.hash`/`hmacSHA256` with `Sha256.hash`/`Sha256.hmac`.
- **http4k-connect-openfeature**: [New module] Standard OpenFeature Remote Evaluation Protocol client
- **http4k-connect-openfeature-fake**: [New module] Fake to setup and evaluate OpenFeature flags
- **http4k-ops-openfeature**: [New module] Support for plugging OpenFeature into request chain, including typesafe lenses for extracting flags from prinicpal and context during request processing.
- **http4k-bridge-vertx**: Stream request and response bodies instead of buffering.
- **http4k-bridge-ratpack**:  Stream request and response bodies instead of buffering.

### v6.48.0.0
- **http4k-***: Upgrade versions
- **http4k-security-digest**: [Break] Remove default Nonce verifier option so avoid bad config
- **http4k-core**: [Break] Deprecate BasicCookieStorage (rename to InsecureCookieStorage) and replace with RFC 6265 compliant DefaultCookieStorage. This should be a drop-in replacement.
- **http4k-core**: [Deprecation] Rename Java8HttpClient -> URLConnectionHttpCilent
- **http4k-core**: [Fix] Handle brace quantifiers in UriTemplate regex patterns. H/T @ukman48
- **http4k-connect-amazon-iamidentitycenter**: Update amazon sso grant type wire values. H/T @oharaandrew314
- **http4k-connect-amazon-s3**: Allow content streaming for S3 via connect H/T @asadmanji
- **http4k-core**: Rejects illegal characters in Status description field (could break HTTP message)
- **http4k-client-okhttp**: Fix request streaming

### v6.47.2.0
- **http4k-***: Upgrade versions
- **http4k-connect-amazon-kms-fake**: `FakeKMS` to generate keys with an injectable `SecureRandom`; allowing for deterministic testing.

### v6.47.1.0
- **http4k-***: Upgrade versions
- **http4k-bridge-spring**: Add support for SSE and WS bridging

### v6.47.0.0
- **http4k-***: Upgrade versions
- **http4k-platform-aws**: [Unlikely break] - Fix #1533 Aws sig4 path canonicalization needs double encoding. H/T @aharin
- **http4k-ai-mcp-a2a-bridge**: [New Pro module!] Expose any A2A server as an MCP server, allowing for LLM -> LLM communication.
- **http4k-wiretap**: Better recording of incoming HTTP requests.
- **http4k-connect-amazon-iamidentitycenter**: [Fix] Use generated JSON adapters for SSOCacheManager. H/T @oharaandrew314

### v6.46.1.0
- **http4k-***: Upgrade versions
- **http4k-***: Various Moshi adapters converted to be Factories instead of using annotation based lookup
- **http4k-connect-amazon-sts-***: Add GetCallerIdentity support to STS client and fake. H/T @feknall

### v6.46.0.0
- **http4k-***: Upgrade versions
- **http4k-ai-a2a-sdk**: [New Pro module!] A fully-featured SDK for the [A2A](https://a2a-protocol.org/) protocol. Supports JSON RPC and Rest version of the protocol.
- **http4k-ai-a2a-client**: [New Pro module!] Typesafe HTTP and testing clients for A2A.
- **http4k-wiretap**: [Breaking] Better support for HTTP/Poly/A2A/MCP. The old `Intercept {}` form is now `Intercept.http {}`

### v6.45.1.0
- **http4k-security-oauth**: Added missing OAuth client filter override.

### v6.45.0.0
- **http4k-***: Upgrade versions
- **http4k-security-oauth**: [Break] `RefreshingOAuthToken`, `AutoDiscoveryOAuthToken` refactored with pluggable OAuth flow and refresh filters. The `oAuthFlowFilter` parameter no longer has a default — use the `OAuthProviderConfig` or `Credentials` overloads for the previous behaviour. Parameter `oauthCredentials` renamed to `clientCredentials`.
- **http4k-api-openapi**: Include webhook schemas in contract spec. H/T @cies
- **http4k-security-oauth**: Add `ClientFilters.OAuthJwtAssertion` for RFC 7523 JWT assertion grants (SEP-990 ID-JAG enterprise auth).
- **http4k-ai-mcp-sdk**: Add support for all recent `DRAFT-2026-v1` features (as of 04/26).
- **http4k-ai-mcp-client**: `DiscoveredMcpOAuth` now supports pluggable OAuth flow and refresh filters for custom grant types (e.g. JWT assertion for enterprise IdP).
- **http4k-core**: Add `Header.ALLOW` lens for RFC 9110 `Allow` header.
- **http4k-realtime-core**: Add `Header.X_ACCEL_BUFFERING` lens with `XAccelBuffering` enum.

### v6.44.0.0
- **http4k-***: Upgrade versions, including Kotlin to 2.3.21
- **http4k-ai-mcp-sdk**: [Break] Unified JSON-RPC message handling. `McpHandler` now takes `McpRequest`/`McpResponse` (sealed: `Ok`/`Accepted`/`Unknown`). Custom `McpHandler` and `McpFilter` implementations will need adjusting.
- **http4k-ai-mcp-sdk**: [Break] All MCP Message objects have _meta fields now. Conversion from `object` to class.
- **http4k-ai-mcp-sdk**: [Break] `McpOpenTelemetrySpanModifiers` renamed to `McpOpenTelemetrySpanModifier` (singular). Methods now take `McpRequest`/`McpResponse` instead of `McpJsonRpcRequest`/`McpJsonRpcResponse`, giving access to session and HTTP request context. Dispatch by `method` field removed — modifiers use typed `is` checks instead.
- **http4k-ai-mcp-sdk**: [Break] `Client.updateTask()` no longer takes a `timeout` parameter. Added `Client.requestRoots()`.
- **http4k-ai-mcp-sdk**: [Break] `ToolResponse.ElicitationRequired.elicitations` type changed from `List<McpElicitations.Request.Url>` to `List<McpElicitations.Request.Params.Url>`.
- **http4k-ai-mcp-testing**: [Break] Test MCP Clients now need to be started in all tests. This allows for handshaking and forces compliance with the MCP spec. You can use `TestMcpClient.useClient()` to get a pre-started instance.
- **http4k-ai-mcp-sdk**: [Fix] Number values in tool schemas serialized correctly.
- **http4k-ai-mcp-sdk**: [Fix] X402 and MPP payment filters fail with correct error message.
- **http4k-testing-chaos**: Add `ReturnResponse` behaviour. H/T @jamieredding.
- **http4k-connect-amazon-dynamodb-fake** [Fix] Condition expression to be properly evaluated when item is missing. H/T @oharaandrew314
- **http4k-connect-openai-*** Add logprobs, structured output, and reasoning to OpenAI chat completions. H/T @torfinnberset

### v6.43.0.0 
- **http4k-***: Upgrade versions
- **http4k-connect-amazon-kms**: [CVE upgrade] Bouncy Castle upgrade to 1.84 [Advisory](https://github.com/http4k/http4k/security/dependabot/194)
- **http4k-template-thymeleaf**: [CVE upgrade] Thymeleaf upgrade to 3.1.4.RELEASE [Advisory](https://github.com/thymeleaf/thymeleaf/security/advisories/GHSA-r4v4-5mwr-2fwr)
- **http4k-ai-mcp-sdk**: [Fix] All Tool Calls in OTel are mistakenly tagged as errors.
- **http4k-ai-mcp-sdk**: [Unlikely Break] `ServerTools` and co are now constructed via `tools()`. Simply replace the calls - the as the rest of the behaviour is unchanges.
- **http4k-ai-mcp-sdk**: [Unlikely Break] Externalised Progress Token so that you need
- **http4k-ai-mcp-sdk**: [Unlikely Break] Drop support for JsonRpc batching as it is not supported by the MCP spec.
  to pass it directly into progress calls. This makes it explicit that callers without progress tokens will not be able to track progress.
- **http4k-core**: [Unlikely Break] `FollowRedirects` no longer follows HTTPS to HTTP redirects, preventing possible credential leakage over unencrypted connections.
- **http4k-security-oauth**: Validate OAuth discovery metadata per RFC 8414 §3.3 (issuer same-origin check) and RFC 9728 §3.3 (resource field same-origin and path validation).

### v6.42.0.0
- **http4k-***: Upgrade versions
- **http4k-ai-mcp-sdk**: [Unlikely Break] Better support for custom MCP app resource loading. Rename of `RenderMcpApp` parameters might break anything using named params.
- **http4k-ai-mcp-sdk**: [Fix] Include tool and prompt names in OTel traces.
- **http4k-ai-mcp-sdk**: Add better OTel support for MCP tracing span modifiers. We have extrapolated from the OTel semantic conventions here and are following the spec so some of these are not official values.
- **http4k-tools-verify**: Verification scanning of test dependencies as well as production dependencies.

### v6.41.0.0
- **http4k-***: Upgrade versions
- **http4k-ai-mcp-sdk**: [Unlikely Break] Add support for custom MCP session handshaking by introducing `InitializeHandler`.
- **http4k-ai-mcp-testing**: Support for testing MCP handshaking with custom `ClientCapabilities`.
- **http4k-tools-verify**: Support for key rotation when signing cosigned artifacts.

### v6.40.1.0
- **http4k-***: Upgrade versions
- **http4k-tools-verify**: Exports all verification artifacts (bundles, SBOMs, provenance, license reports, cosign.pub) to `build/http4k-verify/` for independent inspection and audit.
- **http4k-tools-verify**: Generates a JSON verification report at `build/http4k-verify/verification-report.json` with per-module signature status and exported file paths.
- **http4k-tools-verify**: Added `clearHttp4kVerificationCache` Gradle task to force re-verification of all artifacts.

### v6.40.0.0
- **http4k-***: Upgrade versions
- **http4k-tools-verify**: [New Pro module!] Gradle plugin for automated supply chain verification. Verifies cosign signatures on all http4k artifacts resolved from the http4k Enterprise Repository at build time. Pure JVM — no CLI tools required. Apply with `id("org.http4k.verify")`.

### v6.39.1.0
- **http4k-***: Upgrade versions
- **http4k-server-netty**: [Fix] Properly chunk and consume chunked websocket messages. H/T @oharaandrew314

### v6.39.0.0
- **http4k-***: Upgrade versions
- **http4k-security-oauth**: Better support for OAuth discovery in FakeOAuthServer.
- **http4k-ai-mcp-***: [Breaking] `ResourceResponse`, `PromptResponse`, and `CompletionResponse` are now sealed interfaces with `Ok` and `Error` subtypes. Construct via `ResourceResponse.Ok(...)` etc. `SamplingResponse` and `ElicitationResponse` gain a new `Error` subtype. Error variants take a `message: String` and round-trip through the protocol using a custom domain error code (`-32050`), allowing http4k clients to reconstruct `*.Error` on the client side rather than surfacing them as `McpError.Protocol`.

### v6.38.0.0 
- **http4k-***: Upgrade versions
- **http4k-***: New [http4k Agent Skills Marketplace](https://github.com/http4k/agent-skills) — a Claude Code plugin providing AI coding guidance for all 200+ http4k modules. Install the marketplace and then the plugin via `/plugin` in Claude Code.
- **http4k-connect-ai-ollama-**: Support JSON schema structured output in Ollama. H/T @torfinnberset

### v6.37.0.0
- **http4k-***: Upgrade versions, including Kotlin to 2.3.20
- **http4k-ops-opentelemetry**: [Possible Break] Convert to use new `OpenTelemetrySemanticConventions` for attribute naming. This may break some observability. It is possible to revert to the old versions by passing `LegacyHttp4kConventions` to the OTel filters instead. It is worth studying the new conventions to see if they are suitable for your use case.
- **http4k-ops-opentelemetry**: [Fix] Urls not being correctly shown in `defaultSpanNamer`. This affected client filter span naming.
  **http4k-ops-opentelemetry**: Add `OpenTelemetryClock` shim to allow the control of time inside OpenTelemetry APIs.

### v6.36.0.0
- **http4k-***: Upgrade versions
- **http4k-connect-mpp**: [New Pro module!] Support for MPP payments protocol. Protect your endpoints with MPP payments and sign and verify MPP payments using standardised server and client filters. 
- **http4k-ai-mcp-mpp**: [New Pro module!] Support for MPP payments in MCP servers, allowing payments to be charged for tool and general MCP usage by plugging in an MPP verifier.
- **http4k-server-netty**: [Fix] Don't drop websocket messages if received before the websocket is fully registered.  H/T @oharaandrew314
- **http4k-connect-amazon-sqs**: [Fix] Correct property typo in SendMessageBatch operation.  H/T @oharaandrew314
- **http4k-connect-x402**: [Fix] This module was published under the wrong Maven central coordinates.
- **http4k-connect-x402-fake**:[Fix] This module was published under the wrong Maven central coordinates.

### v6.35.0.0
- **http4k-***: Upgrade versions
- **http4k-ai-mcp-x402**: [New Pro module!] Support for X402 payments in MCP servers, allowing payments to be charged for tool and general MCP usage by plugging the server into a standardised X402 facilitators. Includes server and client filters.
- **http4k-connect-***: [Unlikely break] Corrected http4k Connect Action variance. This affects all Connect client modules.
- **http4k-ai-mcp-sdk**: [Unlikely break] Improved support for varying the shape of the MCP meta response fields, and plugging into the http4k lense system.

### v6.34.0.0
- **http4k-***: Upgrade versions
- **http4k-connect-x402**: [New Pro module!] Support for X402 payments protocol client. You'll need to plug in your own signer (use an OSS one such as web3j).
- **http4k-connect-x402-fake**: [New Pro module!] Fake implementation of X402 Facilitator for testing.
- **http4k-ops-opentelemetry**: Added events implementation `AutoOpenTelemetryEvents` for plugging the http4k event system into OpenTelemetry backends. Supports both span-based and log events.
- **http4k-testing-webdriver**: Include basic auth in requests from the WebDriver. H/T @tamj0rd2
- **http4k-ai-mcp-sdk**: Fix to allow for custom JSON types in MCP server tool responses.

### v6.33.0.0
- **http4k-***: Upgrade versions
- **http4k-ai-mcp-***: [Deprecation] use `mcp()` as a replacement for `mcpHttpStreaming()` as this is now the standard implementation. Simple replacement

### v6.32.0.0
- **http4k-***: Upgrade versions
- **http4k-ai-mcp-sdk**: [Breaking] Defaulting of MCP Entity and Version names in MCP Clients. We have reordered the parameters to the constructor to
  accommodate.
- **http4k-web-datastar**: [Possible Break] Render Datastar Elements with new lines as events with multiple data element lines.
- **http4k-ai-mcp-sdk**: [Fix] Improve lens support for Tool arguments which are not strings.
- **http4k-ai-mcp-sdk**: [Fix] Improve lens support for Tool arguments which are not strings.
- **http4k-ai-mcp-sdk**: Improve support for OpenTelemetry tracing as per the OTel specification.
- **http4k-template-handlebars**: Support for template suffixes.
- **http4k-ops-opentelemetry**: Fix up SSE tracing propagation.
- **http4k-realtime-core**: SSE security filters now support modification of the incoming request - this allows attachment of request context to be passed
  through the filter chain.
- **http4k-testing-playwright**: Add support for Polyhandlers as well as HttpHandlers.

### v6.31.1.0

- **http4k-***: Upgrade versions
- **http4k-ai-mcp-sdk**: [Fix] Add missing ToolUseId type to MCP JSON

### v6.31.0.0

- **http4k-***: Upgrade versions
- **http4k-core**: [Unlikely break] Header lenses now strip quotes from header values (RFC 2045). H/T @andy-barlow
- **http4k-multipart**: [Unlikely break] Default to using `application/octet-stream` for unknown content types. H/T @andy-barlow
- **http4k-ai-mcp-sdk**: Add convenience function `asServer()` to convert any singular ServerCapability into a server

### v6.30.1.0
- **http4k-***: Upgrade versions
- **http4k-testing-webdriver**: [Fix] Respect the formaction and formmethod of the used submit input H/T @tamj0rd2
- **http4k-ai-mcp-testing**: Fixed test MCP Apps host to accept non-string arguments from hosted app.
- **http4k-ai-mcp-testing**: Honour CSP headers when running MCP Apps host.

### v6.30.0.0
- **http4k-***: Upgrade versions
- **http4k-ai-mcp-sdk**: [Breaking] Adding support for serverside OpenTelemetry Conventions MCP spans. API changes to allow for this change.

### v6.29.0.0
- **http4k-***: Upgrade versions
- **http4k-ai-mcp-client**: [Breaking] Alteration to ToolResponse.Error to have content instead of just a string
- **http4k-ai-mcp-sdk**: [Breaking] Alteration to ToolResponse.Error to have content instead of just a string
- **http4k-ops-opentelemetry**: Added SSE filters to capture OTel traces
- **http4k-ops-opentelemetry**: Add support for OpenTelemetry Semantic Conventions (1.38.0)

### v6.28.1.0
- **http4k-***: Upgrade versions
- **http4k-ai-mcp-testing**: Remove unnecessary dependencies, various fixes to the MCP App test host

### v6.28.0.0

- **http4k-***: Upgrade versions, including Kotlin to 2.3.10
- **http4k-ai-mcp-sdk**: [Pro: Breaking] - Update MCP SDK to support latest MCP specification (2025-11-25), including support for Tasks, expanded Tool support,
  URL Form Elicitations and Sampling upgrades. Plus conformance updates to the latest MCP conformance tests. Also support for MCP Apps spec, allowing UIs to be
  usable inside Claude Code and friends. Small tweaks to the API surface which should be simple to fix.
- **http4k-ai-mcp-client**: [Pro: Breaking] - Updated client to support MCP 2025-11-25 features.
- **http4k-ai-mcp-testing**: [Pro: New module!] - Clients for testing MCP servers and a basic MCP Apps host to test out MCP Apps (UIs which can live in Claude
  and co)

### v6.27.0.0

- **http4k-***: Upgrade versions
- **http4k-connect-amazon-dynamo-fake**:[Fix #1477]  Fake DynamoDB KeyConditionExpression sometimes fails with floating-point values
- **http4k-***: [Breaking] Upgrades to Exposed v1.0.0 will mean API changes are required for modules relying on that library. See the Exposed docs for details
- **http4k-testing-webdriver**: [Fix] Was throwing wrong NoSuchElementException.

### v6.26.1.0

- **http4k-***: Upgrade versions
- **http4k-connect-amazon-secretsmanager**: Add the `SecretsManagerRotationEvent`. H/T @oharaandrew314
- **http4k-server-undertow**: [Fix] CVE-2024-3884 CVE-2024-4027 CVE-2025-12543
- **http4k-template-***: Templates report underlying cause when ViewNotFound. H/T @npryce

### v6.26.0.0

- **http4k-***: Upgrade versions
- **http4k-web-datastar***: [Unlikely break] #1467: Only include useViewTransition and mode fields in events if values are overridden. H/T @Christian-Broomfield
- **http4k-format-argo***: [Breaking] Changes to object hashcodes generated by Argo

### v6.25.1.0

- **http4k-***: Upgrade versions
- **http4k-connect-amazon-cognito***: Implement additional AWS Cognito actions H/T @torfinnberset
- **http4k-connect-slack**: Support better BlockKit options H/T @torfinnberset
- **http4k-core**: [Fix] ClientFilters.FollowRedirects handles relative URLs in the Location header. H/T @npryce

### v6.25.0.0

- **http4k-***: Upgrade versions, including Kotlin to 2.3.0

### v6.24.1.0

- **http4k-connect-amazon-scheduler**: [New module!] AWS EventBridge Scheduler client. H/T @aharin
- **http4k-connect-amazon-scheduler-fake**: [New module!] AWS EventBridge Scheduler fake. H/T @aharin

### v6.24.0.0

- **http4k-***: Upgrade versions
- **http4k-platform-azure**: [Fix #1453] AzureHttpClient blocks forever.
- **http4k-platform-docker***: [New module!] Utility module for working with Docker configurations H/T @time4tea
- **http4k-format-toon***: [New module!] Support for compact Toon format. Includes auto-marshalling capabilities.

### v6.23.1.0

- **http4k-***: Upgrade versions
- **http4k-ai-mcp-sdk***: [Fix] Wire in outputSchema for MCP tools

### v6.23.0.0

- **http4k-***: Upgrade versions, including Kotlin to 2.2.21
- **http4k-multipart**: [Fix #1446] Added length field to MultipartFormFile.
- **http4k-format-kondor**: Simpler API for registering converters. H/T @npryce

### v6.22.0.0

- **http4k-***: Upgrade versions
- **http4k-core***: [Unlikely break] Introduce QUERY HTTP method as RFC has been approved. H/T @npryce
- **http4k-core***: [Fix #1438] URL encode Flash cookie content. H/T @cies
- **http4k-core***: [Fix #1426] Avoiding repeated copies of HttpMessage.bodyString(). H/T @hermannm

### v6.21.1.0

- **http4k-***: Upgrade versions
- **http4k-ai-mcp-conformance**: [New module!] Published MCP SDK Conformance test server as a separate example module. This allows for wider deployment against
  the MCP conformance tests.

### v6.21.0.0

- **http4k-***: Upgrade versions
- **http4k-ai-mcp-sdk**: [Breaking] Various tweaks to align with MCP conformance tests. Some trivial breaks, which should make servers better aligned with the
  spec.

### v6.20.2.1

- **http4k-realtime-core**: [Fix] Better support for all SSE delimiters.
- **http4k-ai-mcp-client**: [Fix] Better support for all SSE delimiters.

### v6.20.2.0

- **http4k-***: Upgrade versions
- **http4k-realtime-core**: SSE client now supports more line ending types (previously only /n/n)
- **http4k-ai-mcp-client**: MCP client now supports more line ending types (previously only /n/n)

### v6.20.1.0

- **http4k-***: Upgrade versions
- **http4k-ops-opentelemetry**: Set open telemetry http.user_agent and http.client_ip attributes as they are used by AWS Xray. H/T @aharin
- **http4k-ops-opentelemetry**: AWS Xray requires message.type and messaging.message_payload_size_bytes. H/T @aharin
- **http4k-ops-opentelemetry**: Set span request attribute before span is created so that they can be used by RuleBasedRoutingSampler. H/T @aharin
- **http4k-platform-aws**: Add support for configurable payload mode in `AwsRequestPreSigner`. H/T @torfinnberset

### v6.20.0.3

- **http4k-ai-mcp-***: [Fix] Fix up missing extension (accidentally removed).

### v6.20.0.2

- **http4k-ai-mcp-***: [Fix] Add session id to output in HttpNonStreaming mode

### v6.20.0.1

- **http4k-ai-mcp-***: [Fix] Some MCP clients require a 200 instead of a 202 in MCP responses (that are stateless)

### v6.20.0.0

- **http4k-***: Upgrade versions
- **http4k-ai-mcp-***: [Breaking] Non-streaming mode spec: Alignment with the MCP spec to be compatible with clients such as Claude Desktop (change to the spec
  to not support JSON RPC). This simplifies integration points.

### v6.19.0.0

- **http4k-***: Upgrade versions, including JUnit to v6.0.0
- **http4k-ai-llm-gemini**: Fix #1421. Make strict flag nullable for Gemini chat completions.

### v6.18.1.0

- **http4k-***: Upgrade versions
- **http4k-server-helidon**: [Unlikely break] Helidon upgrade has slightly changed behaviour around new lines in data events. Before, new lines would be put
  into multiple data events, now they are preserved in a single event.
- **http4k-template-htmlflow**: [New module] Typesafe templates using HTMLFlow. H/T @BernardoPe
- **http4k-***: Handle additional connection issues in HTTP Clients. H/T @alex859

### v6.18.0.1

- **http4k-***: Fix maven dependencies in published POMs

### v6.18.0.0

- **http4k-***: Upgrade versions, including Kotlin to 2.2.20
- **http4k-core**: Fix SPA routing bug with subroutes

### v6.17.0.0

- **http4k-***: Upgrade versions
- **http4k-mcp-***: [Breaking] These modules are now living under their new coordinates in `http4k-ai-mcp-*`. Please change your imports and dependencies to
  reflect this.
- **http4k-web-datastar***: [Breaking] This is the post Datastar v1 release. The API has significantly changed to match the changes to D* mechanisms - most
  notably: `Fragments` are now called `Elements`, and the number of SSE events has been reduced from 5 to 2 (datastar-patch-elements and
  datastar-patch-signals). See the D* docs for more details. You can of course continue to use the old API by using an old version of this module.
- **http4k-connect-amazon-cognito** [Breaking] Align RespondToAuthChallenge to the official doc. The `ChallengeResponses` in the response is now a
  `Map<String, String>` instead of the incorrect `Map<ChallengeName, String>`. H/T @alphaho
- **http4k-testing-powerassert** [New Module!] Power Assert is now bundled with Kotlin, so it's the perfect assertions library to use! This module provides
  assertions for http4k entities in your tests.
- **http4k-realtime-core**: SseMessage.Event now supports retry field.
- **http4k-core***: Lenses, content negotiation & routing for accept-like header. H/T @npryce
- **http4k-realtime-core**: SseMessage now supports lens injection.

### v6.16.0.0

- **http4k-***: Upgrade versions, including Kotlin to 2.2.0
- **http4k-connect-amazon-route53** [New Module!] for basic hosted zone and record set management. H/T @oharaandrew314
- **http4k-core**: [Fix #1377] Add optional host matching for reverse proxy routing
- **http4k-format-dataframe**: [Breaking] Upgrade to v1 beta build has resulted in API changes to the CSV and JSON objects. There are entirely new signatures so
  these will need to be migrated by hand.
  **http4k-core**: [Fix #1376: Unlikely Break] Fix SPA routing when it's mounted to a non-root path
  **http4k-client-apache**: [Fix #1387] Handle NoHttpResponseException by returning SERVICE_UNAVAILABLE status
- **http4k-client-jetty**: [Fix #1315: Unlikely Break] JettyClient to convert header value as it is, even for csv header value
- **http4k-client-okhttp**: [Possible break] Upgrade to v5 of the client, which may involve API changes
- **http4k-core**: Add `Uri.credentials` methods to get and set url-encoded credentials. H/T @oharaandrew314
- **http4k-realtime-core** : Add `WsFilter.Tap`. H/T @oharaandrew314
-

### v6.15.1.0

- **http4k-***: Upgrade versions
- **http4k-connect-amazon-instancemetadata**: [Fix] Http InstanceMetadataService will now refresh tokens properly. H/T @oharaandrew314

### v6.15.0.1

- **http4k-ai-mcp-sdk**: [Fix] `resource` parameter in OAuth corrected (was "resourceUri")

### v6.15.0.0

- **http4k-***: Upgrade versions
- **http4k-ai-mcp-sdk**: [Breaking] Support for `2025-06-18` spec. Changes to require OAuth resource indicators now require the MCP server URL to be used (to
  prevent token attack) so if you are using OAuth then you will need to specify it at creation time
- **http4k-connect-amazon-cloudwatch***: [New module!] with a server fake. H/T @PaulWMR for the contribution.
- **http4k-connect-amazon-instancemetadata**: [Unlikely Break] Support IMDSv2. H/T @oharaandrew314

### v6.14.0.0

- **http4k-***: Upgrade some dependency versions
- **http4k-connect-langchain**: [Breaking!] This is now `http4k-ai-langchain4j`. The packages have been moved to `org.http4k.ai.langchain4j` - you can search
  and replace the imports to fix the breaks.
- **http4k-ai-mcp-sdk**: Add new draft spec features to model.
- **http4k-ai-llm-anthropic**: [New module!] Universal LLM support for OpenAI.
- **http4k-ai-llm-azure**: [New module!] Universal LLM support for Azure and Azure GitHubModels.
- **http4k-ai-llm-gemini**: [New module!] Universal LLM support for Google Gemini models.
- **http4k-ai-llm-github**: [New module!] Universal LLM support for GitHubModels through the GitHub API.
- **http4k-ai-llm-openai**: [New module!] Universal LLM support for OpenAI and compatible LLM APis, including Gemini, Azure, GitHubModels

### v6.13.0.0

- **http4k-***: Upgrade some dependency versions
- **http4k-server-undertow**: [Fix #1365] Gracefully handle unrecognized/invalid HTTP verbs
- **http4k-ai-mcp-sdk**: [Breaking] Rename Reference.Resource to Reference.ResourceTemplate.
- **http4k-connect-ai-langchain**: [Breaking] Rename some classes for consistency. Easy fix :)

### v6.12.0.0

- **http4k-***: Repackaging modules into new http4k ecosystem `http4k-ai`
- **http4k-ai-llm-core**: [New module!] Core abstractions for a unified LLM API, providing a functional interface for working with LLMs in true http4k style. :)
- **http4k-mcp-core**: [Breaking] Package migration `org.http4k.mcp` to `org.http4k.ai.mcp`. Fix: Simple replacement will fix imports.
- **http4k-mcp-core**: [Deprecation] Replaced with `http4k-ai-mcp-core`
- **http4k-mcp-client**: [Breaking] Package migration `org.http4k.mcp` to `org.http4k.ai.mcp`. Fix: Simple replacement will fix imports.
- **http4k-mcp-client**: [Deprecation] Replaced with `http4k-ai-mcp-client`
- **http4k-mcp-sdk**: [Breaking] Package migration `org.http4k.mcp` to `org.http4k.ai.mcp`. Fix: Simple replacement will fix imports.
- **http4k-mcp-sdk**: [Deprecation] Replaced with `http4k-ai-mcp-sdk`

### v6.11.1.0

- **http4k-ai-core**: [Rename] Disambiguate System and User Prompt
- **http4k-connect***: [Rename] Disambiguate System and User Prompt

### v6.11.0.0

- **http4k-ai-core**: [New module!] Core module for common AI types
- **http4k-connect-ai-core**: [Breaking] This module has been renamed to `http4k-ai-core`.
- **http4k-connect***: [Deprecation] Repackaging of core types into `org.http4k.ai` package. Change the offending package names to fix.
- **http4k-mcp-***: [Deprecation] Repackaging of core types into `org.http4k.ai` package. Change the offending package names to fix. `SystemMessage` is now
  `Prompt`

### v6.10.2.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-mcp-sdk**: Add typesafe lens access to Elicitations.

### v6.10.1.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-mcp-sdk**: Support for `Elicitations` capability, allowing the server to request User submitted information from the client. This is in the draft
  spec.
- **http4k-mcp-client**: Support for `Elicitations` capability, allowing the server to request User submitted information from the client. This is in the draft
  spec.

### v6.10.0.0

- **http4k-***: Upgrade some dependency versions, including LangChain4k to V1.
- **http4k-connect-ai-langchain**: Implement HTTP Client adapter so that http4k clients and fakes slot effortlessly into the new LangChain4J v1 APIs.
- **http4k-connect-ai-langchain**: [Breaking] Replacement of `ChatLanguageModel` implementations with `ChatModel`. These will eventually go away once all
  LangChain models support HTTP client injection (see above).
- **http4k-testing-webdriver**: [Possible break]: Upgrade of JSoup dependency may cause issues with parsing of HTML
  content. [GitHub](https://github.com/jhy/jsoup/issues/2330)
- **http4k-testing-approval**: [Possible break]: Upgrade of JSoup dependency may cause issues with parsing of HTML
  content. [GitHub](https://github.com/jhy/jsoup/issues/2330)
- **http4k-mcp-sdk***: Add cancellation capability.

### v6.9.2.0

- **http4k-core**: Add typesafe Uri builders using the lens system.
- **http4k-realtime-core**: [Fix #1353] SSE Cors filter not setting CORs headers correctly.

### v6.9.1.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-mcp-sdk**: Support for `structuredContent` field and typesafe outputs in Tools. This is in the draft spec.
- **http4k-web-datastar**: [Fix] Correctly handle templates with Windows new-lines in.

### v6.9.0.0

- **http4k-mdk-sdk**: [Breaking] Removed options for running MCP servers without explicitly supplying a security implementation. This is now mandatory. If you
  wish to not supply a security implementation, please use the `NoMcpSecurity` object in place of one of the others (Basic, Bearer, ApiKey, OAuth).

### v6.8.1.0

- **http4k-***: Upgrade some dependency versio.
- **http4k-mdk-sdk**: Added support for auto-marshalled Tool args. You will need Kotlin Reflect on the classpath to use this feature.

### v6.8.0.0

- **http4k-***: Upgrade some dependency versio.
- **http4k-realtime-core**: Added `PolyFilter` and convenience filter for common `CorsAndRebindProtection`
- **http4k-mcp-sdk**: [Breaking] Rework Tool Args to better support JSON schema definitions and for every arg to require an explicit type. To fix breaking
  changes, simply make `Tool.Arg` with `Tool.Arg.string()`.
- **http4k-mcp-client**: Added scopes to OAuth2 client credentials client filter.

### v6.7.0.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-mcp-sdk**: Improved support for MCP security models, including new Protected Resource OAuth Standard which is present in the latest MCP Draft. This
  is a much more convenient way to use OAuth2 with the MCP.
- **http4k-security-oauth**: [Breaking] Can now retrieve Auth Server in various ways, using Protected Resource standard. Implementation of automatic auth
  server discovery.
- **http4k-api-openapi**: Add modelNamer to Jackson extension for OpenApi3 renderer. H/T @mbcltd
- **http4k-api-graphql**: Add support for root-level GraphQL extensions field in GraphQLResponse H/T @joostbaas

### v6.6.1.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-security-oauth**: Add some WellKnown endpoints for serving metadata for OAuth2 providers.
- **http4k-mcp-core-**: Added `DirectoryResources` to be able to read from a directory of files.

### v6.6.0.1

- **http4k-mcp-core-**: [Fix] Missing BOM for ForkHandles caused break in dependencies when using BOM

### v6.6.0.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-mcp-sdk**: [Breaking] Repackaging of MCP code to avoid cross-module dependencies. It's just imports that need to be changed.
- **http4k-mcp-client**: [New module] New module purely for projects that need an MCP client without the server side code.
- **http4k-mcp-core**: [New module] New module for the core of the MCP domain.
- **http4k-template-freemarker**: [Fix #1337] FreemarkerTemplates sets incompatibleImprovements

### v6.5.6.1

- **http4k-mcp-sdk-***: [Fix] Fixes to RFC 6570 support in Resource URI Template.

### v6.5.6.0

- **http4k-mcp-sdk-***: Proper RFC 6570 support in Resource URI Template.

### v6.5.5.1

- **http4k-mcp-sdk-***: Fixing up resource template matching to better resemble RFC 6570.

### v6.5.5.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-mcp-sdk-***: Add better matching around ResourceTemplates.

### v6.5.4.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-format-***: Some convenience functions for JSON rendering.
- **http4k-connect-amazon-sqs-***: [Fix] Correct SQS SendMessage request DTO (#1336) H/T @mghwang

### v6.5.3.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-mcp-sdk**: Updates to support objects in new spec.
- **http4k-connect-amazon-s3***: More support for keys containing hash (#). H/T @aharin

### v6.5.2.0

- **http4k-***: Upgrade some dependency versions.
- **http4k-connect-amazon-s3***: Added support for s3 bucket keys containing hash (#). H/T @aharin
- **http4k-mcp-sdk**: Updates to support sampling callbacks in Tool and other requests.
- **http4k-mcp-sdk**: Add filters for all common MCP Request types

### v6.5.1.0

- **http4k-mcp-sdk**: Tidy up completions API.

### v6.5.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-mcp-sdk** [Breaking]: Protocol negotiation and turning on Server and Client capabilities by default.
- **http4k-mcp-sdk** Add in-band sampling and progress to most client requests

### v6.4.1.0

- **http4k-mcp-sdk** [DevEx]: Capabilities now implement their Handler type, allowing you to call through directly to the handler,

### v6.4.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-mcp-sdk** : [NEW PRO MODULE] A fully-featured SDK for the [MCP](https://modelcontextprotocol.io) platform. See
  the [MCP microsite](https://mcp.http4k.org) for more details.

### v6.3.0.0

- **http4k-*** : Upgrade some dependency versions.

### v6.2.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-realtime-core** : Add Router binding for all Websockets and SSE handlers
- **http4k-connect-** : [Breaking] Repackage of common AI model classes into `org.http4k.connect`. Import changes will be required.
- **http4k-connect-openai-*** : [Breaking] Rename `FinishReason` to `StopReason`
- **http4k-connect-ai-anthropic-*** : [Breaking] Replaced `Schema` with a simple `Map<String, Any>`, as we are unifying the types across all AI modules. A new
  Schema type will be introduced in a future release. Replace existing Schema usage with a Map<String, Any> for now.
- **http4k-connect-ai-anthropic-*** : [Fix] Correct name of input_schema field in Tool.
- **http4k-client-helidon** : Add Helidon Websocket client. H/T @oharaandrew314
- **http4k-server-helidon** : [Fix] Support headers for websocket upgrade request. H/T @oharaandrew314
- **http4k-connect-storage-redis** : Changes to allow Storage instance to act as a ReadWriteCache H/T @ollieabbey

### v6.1.0.1

- **http4k-core** : Return null value rather than throw exception if `Request.path(name)` cannot find a path parameter in a valid (routed) request.
-

### v6.1.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-tools-hotreload** :[Fix] Hot Reload Module does not work in Windows - again :) H/T @haaloworld
- **http4k-security-oauth** :[Breaking] Reorganised filter argument order for OAuth filters to pass scopes through to token endpoint.
- **http4k-realtime-core** :[Breaking] SseEventId is now a type instead of just a string
- **http4k-connect-amazon-ses***: [Breaking] Upgrade to SES V2 API. H/T @oharaandrew314
- **http4k-bridge-spring** : Translates LensFailure exceptions to 400 HTTP status codes. H/T @npryce
- **http4k-realtime-core** : Added PolyHandlerTestClient for testing poly servers in a single place

### v6.0.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-moshi** : [Fix #1291] Moshi + ProtocolStatus Serialization Exception
- **http4k-tools-hotreload** : [Fix #1290] Hot Reload Module does not work in Windows

### v6.0.0.0

- **http4k-*** : [License update] Selected "Pro-tier" modules will start to be introduced under the new
  http4k [commercial license](https://github.com/http4k/http4k/blob/master/pro/LICENSE). These modules remain freely available for personal and academic
  purposes, and bear the new `org.http4k.pro` Maven coordinate group to distinguish them from the open-source modules.
- **http4k-*** : [Breaking] Minimum Java version is now 21. Java versions 8-20 support is provided through our LTS programme available through the commercial
  version of http4k. Please see: https://www.http4k.org/enterprise/
- **http4k-*** : [Breaking] Repackaging/splitting code into new modules coordinates. See the mapping grid below:

| SOURCE MODULE - v5.X.X.X   | DESTINATION MODULE(S) - v6.X.X.X                                    |
|----------------------------|---------------------------------------------------------------------|
| http4k-aws                 | http4k-platform-aws                                                 |
| http4k-azure               | http4k-platform-azure                                               |
| http4k-cloudevents         | http4k-api-cloudevents                                              |
| http4k-cloudnative         | Split into http4k-config, http4k-platform-core, http4k-platform-k8s |
| http4k-contract            | http4k-api-openapi                                                  |
| http4k-contract-jsonschema | http4k-api-jsonschema                                               |
| http4k-contract-ui-redoc   | http4k-api-ui-redoc                                                 |
| http4k-contract-ui-swagger | http4k-api-ui-swagger                                               |
| http4k-failsafe            | http4k-ops-failsafe                                                 |
| http4k-gcp                 | http4k-platform-gcp                                                 |
| http4k-graphql             | http4k-api-graphql                                                  |
| http4k-htmx                | http4k-web-htmx                                                     |
| http4k-jsonrpc             | http4k-api-jsonrpc                                                  |
| http4k-metrics-micrometer  | http4k-ops-micrometer                                               |
| http4k-opentelemetry       | http4k-ops-opentelemetry                                            |
| http4k-resilience4j        | http4k-ops-resilience4j                                             |

- **http4k-*** : [Breaking] Complete rewrite of the routing logic to work identically across HTTP, WS and SSE. Mostly backwards compatible, but some small may
  be required if you are referencing low level routing classes.
- **http4k-*** : [Breaking] Removal of all deprecations. See the migration guide for more details.
- **http4k-core** : [Breaking] `regex` lens now returns the entire matched string. To match groups, use `regexGroup` instead.
- **http4k-contract** : [Breaking] `withPostSecurityFilter()` removed as is part of the contract DSL.
- **http4k-realtime-core** : [Breaking] From above, repackaging of SSE and Websocket routing and filters.
- **http4k-connect-amazon-kms** : [Breaking] `CustomerKeySpec` removed and replaced with `KeySpec` (as per AWS deprecations)
- **http4k-server** : [Breaking] For consistency, all server configurations have been simplified to only support only simple examples. Anything more convoluted
  should be handled by user implementations.
- **http4k-api-contract** : [Breaking] Security implementations moved from contract to security-core. This has involved repackaging them, but the APIs remain
  the same.
- **http4k-api-jsonrpc** : [Breaking] Repackaging of some classes - APIs remain the same.
- **http4k-cloudnative** : [Breaking] Code has moved to a combination of `http4k-config`, `http4k-platform-core` and `http4k-platform-k8s` modules.
- **http4k-*** : [Unlikely Break] Upgrades all dependencies to latest versions. This may involve API changes if you are reliant on APIs in previous versions.
- **http4k-format-moshi** : [Unlikely break/Enhancement] Support for `MoshiLong` as well as `MoshiInteger`. This has improved the handling of longs when using
  the `MoshiNode` types.
- **http4k-serverless-*** : [Unlikely break] Replacement of serverless `Context` system to use new `RequestKey` mechanism.
- **http4k-core** : [Replacement/Upgrade] `RequestContextKey` mechanism replaced with new simpler `RequestKey` lenses. This obliviates the need for the old
  `InitializeRequestContext` mechanism and filter
- **http4k-server-helidon** : [Fix] SSE implementation now cleans up SSE connections correctly on close.
- **http4k-*** : [Enhancement] Unified the Events for HTTP, WS and SSE to use the same `ProtocolEvent` type for tracing and logging transactions.
- **http4k-realtime-core** : [Enhancement] Added ability to use debugging filters for both SSE and WebSockets.
- **http4k-realtime-core** : [Enhancement] New DSL for defining Polyhandlers for routing to different types of HTTP/SSE/Websocket protocols connections. Use
  `poly()`.
- **http4k-realtime-core** : [Enhancement] SSE client for connecting to Server-sent events. Includes configurable auto-reconnection modes.
- **http4k-format-moshi** : [Enhancement] Support for Data4k containers for Moshi.
- **http4k-tools-hotreload** : [New Pro module!] Work with any http4k-based application without restarting the server. Includes browser reloading when working
  with web-based code, assets and templates. Extensible with custom rebuild logic - ships with Gradle support.
- **http4k-bridge-jakarta** : [New module!] Easy migrations from/to Jakarta-based servers.
- **http4k-bridge-spring** : [New module!] Easy migrations from/to Spring-based servers.
- **http4k-bridge-vertx** : [New module!] Easy migrations from/to Vertx-based servers.
- **http4k-bridge-ktor** : [New module!] Easy migrations from/to Ktor-based servers.
- **http4k-bridge-micronaut** : [New module!] Easy migrations from/to Micronaut-based servers.
- **http4k-bridge-ratpack** : [New module!] Easy migrations from/to Ratpack-based servers.
- **http4k-web-datastar** : [New module!] Deep support for the super-powerful [Datastar](https://data-star.dev) Hypermedia library, which helps you build
  reactive web applications with the simplicity of server-side rendering and the power of a full-stack SPA framework..
- **http4k-tools-traffic-capture** : [New module!] A set of tools to help the capture and replay of traffic from any HTTP server.

### v5.47.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4-aws** : Fix AWS signature when path contains plus symbol. H/T @aharin
- **http4k-template-core** : [Unlikely break] Fix classpath template resolution on Windows. H/T @oharaandrew314

### v5.46.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4-connect-amazon-s3** : [Unlikely break] Make name and region parameters of S3Bucket. H/T @oharaandrew314
- **http4-contract** : Add ClientCredentialsOAuthSecurity. H/T @ashcor

### v5.45.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4-core** : Support `Query.noValue()` lenses for query parameters.

### v5.45.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-undertow** : [Fix #1259] POST requests have empty body with Undertow if an SSE handler is registered

### v5.45.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-bridge-servlet** : [PRE RELEASE PREPARATION] This will be the ultimate destination of the Servlet integrations in http4k v6. We are providing this
  new module as a migration step before the upgrade to v6, so module changes can be dealt with separately.
- **http4k-server-servlet** : [Breaking] Renamed as above.

### v5.44.3.0

- **http4k-server-servlet** : [PRE RELEASE PREPARATION] This will be the ultimate destination of the Servlet integrations in http4k v6. We are providing this
  new module as a migration step before the upgrade to v6, so module changes can be dealt with separately.
- **http4k-tools-traffic-capture** : [PRE RELEASE PREPARATION] This will be the ultimate destination of the Traffic Capture functionality from http4k-core in
  http4k v6. We are providing this new module as a migration step before the upgrade to v6, so module changes can be dealt with separately.

### v5.44.2.0

- **http4k-template-thymeleaf** : Support template fragments. H/T @mikaelstaldal

### v5.44.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-template-thymeleaf** : Support template fragments. H/T @mikaelstaldal

### v5.44.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-approval** : [Possible Break] `HtmlApprovalTest` formatter improved handling of HTML attributes which may require re-approving files.
- **http4k-connect-amazon-iamidentitycenter*** : Read AWS profile configuration both from credentials and config files. H/T @aharin
- **http4k-core** : Deprecate lens' `regex()` in favour of `regexGroup`. In v6 `regex()` will match fully, changing its current behaviour.

### v5.43.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-connect-amazon-iamidentitycenter*** : Files containing tokens should only be readable by owner. H/T @aharin
- **http4k-connect-slack** : [New module!] Minimal support for Slack and Slack Webhooks.

### v5.42.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-template** : Fix line separators for templates to allow working across platform with templates.
- **http4k-connect-amazon-iamidentitycenter*** :[Fix 1239] CredentialsProvider.SSO - Credentials caching issue.
- **http4k-connect-amazon-iamidentitycenter*** : [Unlikely break] PKCE-based Authorization for AWS SSO. Tweaks should be easy to remedy in previous SSO
  implementation. H/T @aharin

### v5.41.0.0

- **http4k-format-xml** : [Fix CVE-2024-55875: Possible Break] Fixed XML processing by disabling entity expansion in DocumentBuilderFactory configuration.
  **Note:** This change affects how XML entity references are handled. If your code relies on XML entity expansion (like
  replacing &entity; references with their defined content), it will need to be updated to provide the correct configuration when deserialising the XML body.
  Entity references will now remain as unexpanded text in the document.

Full details at: https://www.http4k.org/security/cve-2024-12345/

H/T to @@JAckLosingHeart for the report.

### v5.40.0.0

- **http4k-core** : Allow invalidation of cookie with a path. H/T @ollieabbey
- **http4k-core** : Allow setting cookie value without quotes. H/T @ollieabbey
- **http4k-core** : Fix cookie format for cookie with no attributes. H/T @ollieabbey
- **http4k-testing-webdriver** : Remove usages of deprecated getAttribute API. Now use getDomAttribute instead.
- **http4k-cloudnative** : [Breaking] Deprecation of various functions and re-homing into http4k-platform-k8s module. Some classes and functions have been
  repackaged.
- **http4k-*** : [PRE RELEASE PREPARATION] As a part of the upcoming V6, several modules are being rehoused to new Maven coordinates within http4k Community
  edition (and retaining the Apache2 license). In preparation, we have introduced these modules to give users the time to migrate without taking on-board other
  breaking changes from v6 - essentially allowing the upgrade cycle to be:

1. Upgrade to latest v5 release. Deal with deprecations and module changes.
2. Upgrade to v6 when it is released. Deal with other breaking changes. We expect these to be mainly imports and will be detailed in the v6 release note when we
   have the chance. In the meantime, this is the list of modules that are being rehoused:

| SOURCE MODULE - v5.X.X.X   | DESTINATION MODULE(S) - v6.X.X.X                                    |
|----------------------------|---------------------------------------------------------------------|
| http4k-aws                 | http4k-platform-aws                                                 |
| http4k-azure               | http4k-platform-azure                                               |
| http4k-cloudevents         | http4k-api-cloudevents                                              |
| http4k-cloudnative         | Split into http4k-config, http4k-platform-core, http4k-platform-k8s |
| http4k-contract            | http4k-api-openapi                                                  |
| http4k-contract-jsonschema | http4k-api-jsonschema                                               |
| http4k-contract-ui-redoc   | http4k-api-ui-redoc                                                 |
| http4k-contract-ui-swagger | http4k-api-ui-swagger                                               |
| http4k-failsafe            | http4k-ops-failsafe                                                 |
| http4k-gcp                 | http4k-platform-gcp                                                 |
| http4k-graphql             | http4k-api-graphql                                                  |
| http4k-htmx                | http4k-web-htmx                                                     |
| http4k-jsonrpc             | http4k-api-jsonrpc                                                  |
| http4k-metrics-micrometer  | http4k-ops-micrometer                                               |
| http4k-opentelemetry       | http4k-ops-opentelemetry                                            |
| http4k-resilience4j        | http4k-ops-resilience4j                                             |

### v5.39.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-amazon-*-fake** : [Unlikely break] Rename `AmazonRestfulFake` to `AmazonRestJsonFake`
- **http4k-amazon-evidently-fake** : Fixed Project status value to be a valid value instead of an empty string

### v5.38.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : [Unlikely break] Split of RequestWithRoute into Request and RoutedMessage
- **http4k-realtime-core-*** : Further rework on Sse and Ws to add functionalities missing (which are present in HTTP)

### v5.37.1.1

- **http4k-format-*** : [Fix 1225] Issue with Datastar module being required on the classpath. Causes NoClassDefFoundError.

### v5.37.1.0

- **http4k-format-jackson** : Fixed issue with Jackson pulling in a dependency that it didn't need.

### v5.37.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract-*** :  Ability to model binary downloads in OpenAPI format. H/T @hektorKS
- **http4k-server-*** : [Possible Break] The return type to sse.send() is now `Sse` instead of `Unit`
- **http4k-server-helidon** : Add WebSocket support.
- **http4k-server-*** : Fixes to SSE support for various servers.

### v5.36.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-realtime-core** : [Possible Break] SSE responses now contain a "handled" flag, so we can now fallback from SSE to HTTP if the route is unbound in
  SSE. SSE now also returns a 404 if the route is unbound.
- **http4k-server-helidon** : [Possible Break] Slight refactor of SSE code to support SSE -> HTTP fallback
- **http4k-server-helidon** : [Possible Break] Throw exception if configured with `Immediate` stop mode as it's not supported.
- **http4k-server-jetty** : [Possible Break] Slight refactor of SSE code to support SSE -> HTTP fallback
- **http4k-server-jetty11** : [Possible Break] Slight refactor of SSE code to support SSE -> HTTP fallback
- **http4k-server-netty** : [Possible Break] Throw exception if configured with `Immediate` stop mode as it's not supported.
- **http4k-server-undertow** : [Possible Break] Slight refactor of SSE code to support SSE -> HTTP fallback

### v5.35.5.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-helidon** : Fixes to SSE support
- **http4k-server-helidon** : Throw exception if configured with `Graceful` stop mode as it's not supported.
- **http4k-server-undertow** : Fixes to SSE support

### v5.35.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-helidon** : Add support for SSE. There are some limitations - see HelidonSseTest for details.
- **http4k-server-helidon** : Add support for SSE. There are some limitations - see HelidonSseTest for details.

### v5.35.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-helidon** : Add support for SSE. There are some limitations - see HeliconSseTest for details.
- **http4k-realtime-core** : Added Debugging for Websocket and SSE connections.
- **http4k-realtime-core** : Can now route SSE based on the method as well as the path.

### v5.35.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-gcp** : [New module!] SDK support for GCP services.

### v5.35.2.0

- **http4k-server-ktorcio** : Upgrade to Ktor 3
- **http4k-server-ktornetty** : Upgrade to Ktor 3
- **http4k-*** : Upgrade some dependency versions.

### v5.35.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*** - [Fix again!] Missing dependencies in various modules
- **http4k-connect*** - [Fix again!] Missing dependencies in various modules

### v5.35.0.0

- **http4k-bom** : Now includes all http4k-connect modules.

### v5.34.1.0

- **http4k-*** : Upgrade some dependency versions.

### v5.34.0.0

- **http4k-core** : [Unlikely break] Fix parsing of accept header. It may break direct usages of `Accept` class
- **http4k-core** : Fix tracking of uri templates during in-memory request redirection
- **http4k-core** : Make LocalCookie serialisable
- **http4k-testing-tracerbullet** : Render other types of participant in PlantUML diagrams

### v5.33.1.0

- **http4k-*** : Upgrade some dependency versions.

### v5.33.0.1

- **http4k-multipart** : [Fix #1188] MultiPartFormBody reads body into memory even when stream is available

### v5.33.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 2.0.21
- **http4k-core** : [Unlikely break] Adding start time to HTTP Transaction. Should be a simple fix if you are already creating your own for some reason. :) H/T
  @npryce
- **http4k-resilience4j** : Add resilience4j timeout filter. H/T @ollieabbey
- **http4k-format-*** : Adding ability to create BiDiMapping lens. H/T @potfur
- **http4k-server-apache** - [Fix] Apache httpcomponents server throws when returning 204.

### v5.32.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-approval** Better diffing of failures in the IDE. @H/T @frednordin
- **http4k-core** Gzip mixed compression mode H/T @IlyaNerd
-

### v5.32.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-approval** Support for binary comparisons using BinaryApprovalTest. @H/T @oharaandrew314

### v5.32.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-approval** : Fix `withNameSuffix` which wasn't checking the content type when you overrode the name suffix.§

### v5.32.1.0

- **http4k-core** : Fix ordering of params on `Body.webForm()`
- **http4k-*** : Tightened up nullable types and data class constructor visibility on various APIs

### v5.32.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-client-apache*** : [Unlikely break]: Removed `insecureApacheHttpClient()` due to deprecated API.
- **http4k-webdriver*** : [Unlikely break]: New Nullable types on WebDriver API led to tightening up our implementations.

### v5.31.1.0

- **http4k-*** : Upgrade some dependency versions.

### v5.31.0.0

- **http4k-server-apache** : [Possible Break] Upgrade httpcore to 5.3, which introduces stricter authority validation. This may break projects with custom
  version of ApacheServer.

### v5.30.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-client-jetty** : [Fix] encoding of binary content in Jetty client. H/T @kwydler
- **http4k-client-*** : All websocket implementations implement a unified `WebsocketFactory`. @H/T @oharaandrew314

### v5.30.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-multipart** : [Fix] Further fixes to deletion of temporary files. Should fix memory leak. @H/T @oharaandrew314
- **http4k-server-jetty11** : [Fix] Received binary Websocket frames will no longer have their content coerced to text. @H/T @oharaandrew314
- **http4k-*** : [Breaking] Make `WsMessage` mode explicit. @H/T @oharaandrew314

#### Migration Guide

Previously, a `WsMessage` was sent in either `TEXT` or `BINARY` mode based on whether the `Body` was a `MemoryBody` or `StreamBody`, respectively.

:warning: **Warning:** If you were using the primary constructor of `WsMessage`, you will need to explicitly provide a `WsMessage.Mode` to resolve the new
compiler errors.

```kotlin
val textMessage = WsMessage(MemoryBody("hi"), WsMessage.Mode.Text)
val binaryMessage = WsMessage(StreamBody(imageStream), WsMessage.Mode.Binary)
```

:bulb: **Note:** If you were using the secondary `WsMessage` constructors, no changes are necessary.

```kotlin
val textMessage = WsMessage("hi") // Text like before
val binaryMessage = WsMessage(imageStream) // Binary like before
```

:bulb: **Note:** You now have full control over how content is sent.

```kotlin
// have a very long string?  Stream it!
val lotsOfText = WsMessage(StreamBody(imageStream), WsMessage.Mode.Text)

// have your binary buffered already?  Send it as is!
val bufferedBinary = WsMessage(MemoryBody(imageBytes), WsMessage.Mode.Binary)
```

### v5.29.0.0

- **http4k-*** : Upgrade some dependency versions including Kotlin to 2.0.20
- **http4k-security-oauth** : [Breaking] OAuthProvider support for PKCE. This may break code because of the addition of an extra parameter in the OAuth
  construction. H/T @dkandalov
- **http4k-*** : [New module] Azure SDK integration - use an http4k client with the official libraries
- **http4k-server-*** : [Fix #1163] Request.version is always HTTP/1.1 for server requests, even when using HTTP/2.0

### v5.28.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-multipart** : [Fix] Further fixes to deletion of temporary files. @H/T @oharaandrew314

### v5.28.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Include Vary header on CORS responses. H/T @ollieabbey
- **http4k-multipart** : [Fix Break] Multipart form files were all calling deleteOnExit() instead of being deleted when the Body is closed. Possible memory leak
  for long running processes. The fix MAY be a change of OS files-system usage if you are not closing your MultiPart form body. @H/T @oharaandrew314 for the
  report.

### v5.27.0.0

- **http4k-*** : Upgrade some dependency versions including Kotlin to 2.0.10
- **http4k-core** New HTTP status codes. H/T @torfinnberset
- **http4k-core** Added helper method for dealing with forms. H/T @tim-mortimer
- **http4k-core** [Fix] Close backing DiskLocation when MultipartForm closed. H/T @oharaandrew314
- **http4k-testing-kotest** Fix haveSetCookie and haveCookie to work when cookie isn't present. H/T @bagguley

### v5.26.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*** : Fix transformer is lost when adding name suffix to Approver H/T @ilya.aliaksandrovich

### v5.26.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Response caching extensions. H/T @ollieabbey
- **http4k-config** : [New Module!] Extraction of typesafe configuration module from http4k-cloudnative.
- **http4k-cloudnative** : [Breaking!] Repackaging of typesafe configuration module classes (org.http4k.cloudnative.env) to http4k-config (org.http4k.config).
  New imports are required.
- **http4k-contract** : Adds ApiKeySecurity that identifies a consumer and makes it available for later use. H/T @dhs3000

### v5.25.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-lambda*** : [Breaking Fix] Incorrect lambda request context variable is passed - we now pass the incoming reqeust object instead of the
  converted http4k request. If you were using the LAMBDA_REQUEST_KEY, you can just use the request passed into the handler instead.

### v5.24.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-lambda*** : [Fix] AWS adapter throws on invalid URLs.
- **http4k-testing-webdriver** : [Fix] Base path replacement logic for same-dir-path and dot-path URLs. H/T jweidler

### v5.24.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Allow removal of all queries for a URI. H/T @dhs3000
- **http4k-format-kondor** : Upgrade to new version of Kondor. H/T @uberto
- **http4k-testing-strikt** [Break] The upgrade to the latest version drops Java <17 support. If you are still using Java 8, you will need to stick with the
  previous version of this module.

### v5.23.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract** : [Approval test break]  Addition of "nullable" field to every model property. This improves JSON output compatability with various
  tooling for generating types from the definitions.

### v5.22.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-dataframe** : [Break] Move classes to alternative package to not clash with existing format objects.

### v5.21.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-dataframe** : [New module] Support for KotlinX DataFrame.

### v5.21.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-multipart** : [Fix #1113] Disk-backed multipart form field data is now cleaned up when the body is closed, including the parent form directory.

### v5.21.0.0

- **http4k-*** : Upgrade some dependency versions including Kotlin to v2
- **http4k-testing-chaos** : [Breaking] Changed Trigger to be a fun interface instead of a typealias. Should be no-op or a simple fix to the type.
- **http4k-core** : [Possible Break] Renamed `CachingFilters.Request/Response`to `CachingFilters.CacheRequest/CacheResponse`. If you have imports then they may
  break and need to be updated.

### v5.20.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-chaos*** : [Unlikely break]: remove Hamkrest dependency so that it does not appear randomly in your projects. If you were accidentally
  relying on this it will need to be re-added manually.

### v5.19.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.9.24
- **http4k-core** : Add support for the timesource typealias `() -> Instant` where a Clock is used. H/T @kwydler

### v5.18.2.0

- **http4k-core** : Add convenience methods to read bodies from HttpMessages as JSON/XML/CSV etc.. `request.json<MyType>()`

### v5.18.1.0

- **http4k-core** : Add convenience methods to set common headers to HTTP message.

### v5.18.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : [Behaviour break] We now do not set the legacy Expires header in CachingFilters. Modern caches should use the Cache-Control header instead (
  max-age).

### v5.17.0.0

- **http4k-*** : Tweaks to make the K2 compiler happy
- **http4k** : Added convenience methods to set the body of an HTTP message. The works for both standard body types and with automarshallers.
- **http4k-core** : Fix request source in SunHttp. H/T @dkandalov
- **http4k-contract** : Added top-level MetadataRetrieval to schema objects. H/T @BBB
- **http4k-format-*** : [Unlikely break] rename `with()` functions on auto-marshallers to match content type, so you can now do `req.json(myObj)` and get the
  content type and body set in one go. Likewise for other content types

### v5.16.2.0

- **http4k-*** : Upgrade some dependency versions.

### v5.16.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core**: Add support for surrogate-key headers in EtagSupport. H/T @jason-annadani-springer

### v5.16.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-approval** : [Unlikely break] Rename typo in an ApprovalSource instance
- **http4k-testing-approval** : Addition of optional suffix to the approval file name, and added ApprovalTransformer for varying the compared content from the
  InputStream
- **http4k-core** : [Fix #1084] Route name without a beginning / works for everything except static resources. H/T @ArthurS1

### v5.15.1.0

- **http4k-core** : [Unlikely break] Change to Meta to remove default params
- **http4k-testing-approval** : Add ability to add a suffix to the approval file name.

### v5.15.0.0

- **http4k-core** : [Unlikely break] Change to Meta to remove default params

### v5.14.5.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Make Lenses support metadata passed through the LensBuilder construction methods. H/T @BBB, @ivanmoore @jack-bolles
- **http4k-testing-tracerbullet** : Account for spans across traces with same spanId. H/T @IvanPavlov1995

### v5.14.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-tracerbullet** : Improve identification of actor for incoming traces.
- **http4k-client-helidon** : Various fixes H/T @dkandalov

### v5.14.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-tracerbullet** : Improve identification of actor for incoming traces.
- **http4k-client-helidon** : Various fixes H/T @dkandalov

### v5.14.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract** : Validator optimisation. H/T @dkandalov
- **http4k-testing-webdriver** : Adding a space between method name and URI when naming spans H/T @ReinholdsB
- **http4k-testing-webdriver** : Multipart forms in the webdriver, including sending files. H/T @gypsydave5
- **http4k-testing-webdriver** : Fix bug in webdriver form submission + a method for relative Uri resolution. H/T @gypsydave5

### v5.14.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.9.23
- **http4k-*** : Static handlers serve an index.html file from a subdirectory. H/T @mbcltd

### v5.13.9.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-contract** : Implement Kondor Schema creator. H/T @tamj0rd2
- **http4k-cloudnative** : Read environment properties from yaml resources. H/T @dzappold
- **http4k-webdriver** : [Fix] Bug when submitting with inputs of type submit. H/T @gypsydave5
- **http4k-testing-approval** : Allow adding a suffix to an approval test file name. H/T @becky-sequence

### v5.13.8.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-format-kondor** : Expose converterFor method. H/T @tamj0rd2

### v5.13.7.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-contract** : Allow user to provide schema creation implementation. H/T @tamj0rd2
- **http4k-core** : [Fix #1053]:  Add BiDiLensSpec defaulted with factory method
- **http4k-core** : [Fix #1059]:  Update kondor-json to 2.2.2. H/T @asadmanji

### v5.13.6.1

- **http4k-core** : FollowRedirects also sets port on redirect.

### v5.13.6.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-serverless-lambda** :[Fix #1057] Error when parsing AWS lambda event from S3 bucket
- **http4k-testing-webdriver** :[Fix #1050]  Http4kWebDriver does not work on Windows due to path issues. H/T @cmh-dev
- **http4k-core** :[Fix #1055]  Host header should contain host with port. H/T @obecker

### v5.13.5.0

- **http4k-client-core** : Ensure consistent content-length behaviour across clients
- **http4k-client-apache** : Ensure consistent content-length behaviour across clients
- **http4k-client-apache4** : Ensure consistent content-length behaviour across clients
- **http4k-client-fuel** : Ensure consistent content-length behaviour across clients
- **http4k-client-jetty** : Ensure consistent content-length behaviour across clients

### v5.13.4.1

- **http4k-*** : Fix broken POM dependencies.

### v5.13.4.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-contract** : Support for data4k progressive data models with field metadata via delegate properties

### v5.13.3.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-cloudnative*** : Ability to override separator in `Environment`.

### v5.13.2.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-contract*** : [Fix] Enums do not pick up custom prefixes in model naming. H/T @ashcor for the tip-off!
- **http4k-opentelemetry*** : [Fix] Fix to set HTTP_REQUEST_BODY_SIZE attribute in OpenTelemetryTracing. H/T @dkandalov
- **http4k-contract*** : Added Canonical model-namer.

### v5.13.1.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-client-helidon** : [Fix #1037] Improve support for query parameters. H/T @franckrasolo

### v5.13.0.1

- **http4k-testing-tracerbullet** : [Fix] Mermaid sequence diagram generation was constantly changing by default editorconfig files and people committing with
  different IDE settings
- **http4k-server-jetty** : [Fix #1023] Header values in quotes lose their quotes. H/T @efasel, @dhs3000

### v5.13.0.0

- **http4k-format-jade4j** : [Breaking] This module has been renamed due to the library Jade4J becoming Pug4J. Migration should be a no-op apart from switching
  the imported module, and renaming your templates from .jade to .pug. Please see [Pug4j docs](https://github.com/neuland/pug4j) for anything else.
- **http4k-format-pug4j** : [New module] Replacement for Jade4j

### v5.12.2.1

- **http4k-webhooks** : Move `VerifyWebhookSignature` filter to ServerFilters as it's not for HTTP clients!

### v5.12.2.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-core** : [New module!] Support for the [Standard Webhooks](https://www.standardwebhooks.com/) format
- **http4k-core** [Fix #1022] For a request with matching `if-none-match header` the response lacks the etag header. H/T @efasel
- **http4k-core** [Fix #1030] Maven POM for http4k-format-jackson-xml is invalid: jackson-dataformat-xml is missing a version

### v5.12.1.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-core** : Fix lens replacement of path parameter when there is a regular expression in the path segment
- **http4k-format-jackson** : Added lens support for deserialising [data4k](https://github.com/fork-handles/forkhandles/tree/trunk/data4k) containers directly
  from HTTP message bodies (via `Body.json(::JsonNodeDataContainer)).toLens()`

### v5.12.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.9.22, and Jetty 12 (see below).
- **http4k-server-jetty** - [Breaking] Upgrade to Jetty 12. This is a major rewrite of the Jetty engine and the API surface is incompatible with v11. If you are
  using vanilla Jetty backend then this is a NoOp replacement, otherwise fallback to using the new `Jetty11` module and then plan migration accordingly. Massive
  H/T to H/T @FredNordin for the implementation upgrade.
- **http4k-server-jetty11** - [New Module!] Drop-in replacement module for custom Jetty11 users. Constructor is now called `Jetty11()` instead of `Jetty()`, so
  migration should be very simple. Other renames as required (using `11`) to avoid API clashes in the http4k codebase.
- **http4k-aws** : [Breaking] Tweaks to the signature of `AwsPreSignRequests`. Use `AwsRequestPreSigner` instead. H/T @oharaandrew314

### v5.11.1.0

- **http4k-aws** : Pre-sign AWS requests with the new `AwsPreSignRequests` class. H/T @oharaandrew314
- **http4k-serverless-lambda** : [Fix #1013] Support multi value query parameters in ApiGatewayV2LambdaFunction (
  http4k-serverless/lambda)

### v5.11.0.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-core** : [Unlikely Break: Fix #1011] Jackson does not honour serialisation of Enums when they are used as Map
  keys. The fix MAY break JSON serialisation (which actually is a bug as the expected behaviour is for the Enums to use
  the predefined mapping).

### v5.10.7.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-core** : [Fix #1009] Extracting access token from non-standard AccessToken response fails

### v5.10.6.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-core** : Make RouterDescription print-friendly

### v5.10.5.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-serverless-lambda** : Add support for custom EventBridgeEvent format

### v5.10.4.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.9.21

### v5.10.3.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-contract** [Fix #1002]: Ability to use RequestContexts for providing a User Principal with Security.

### v5.10.2.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-core-** : [Fix] FollowRedirects now remove host header
- **http4k-testing-webdriver-** : Ability to inject clock into the Webdriver

### v5.10.1.0

- **http4k-testing-webdriver*** : Allow the originalUri method of the OAuthRedirectionFilter to be configured when
  constructing an OAuthProvider H/T @mbcltd
- **http4k-format-*** : Add alternative syntax for Automarshalling injection/extraction of bodies into and out of
  HttpMessages

### v5.10.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.9.20
- **http4k-testing-webdriver*** : Host header is populated in Http4kWebDriver H/T @mbcltd

### v5.9.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-helidon** : [Breaking] Upgrade to stable v4 of Helidon, API changes.
- **http4k-client-helidon** : [Breaking] Upgrade to stable v4 of Helidon, API changes.
- **http4k-*** : [Breaking - dev only] http4k is now built with Java 21, although Java 8 is still targeted.

### v5.8.6.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : New filter to validate zipkin headers. H/T @time4tea

### v5.8.5.1

- **http4k-*** : Fix maven dependencies marked as optional in various http4k modules

### v5.8.5.0

- **http4k-*** : Upgrade some dependency versions, including CVE fix for Jetty.
- **http4k-core** : Rename `Events.then()` with `Events.and()` for clarity.

### v5.8.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-lambda** : Add support to multiple query/header values with the same key

### v5.8.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-incubator*** : Added HTMX emulation on Http4kWebDriver H/T @mbcltd

### v5.8.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Added extension function `ExecutionService.withRequestTracing()` to propagate Zipkin traces across
  threads

### v5.8.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : BiDiLenses now implement LensInjectorExtractor

### v5.8.0.0

- **http4k-core** : BiDiLenses now implement LensInjectorExtractor
- **http4k-contract** : [Unlikely break] NoRenderer now returns a 404 instead of an empty JSON document.

### v5.7.5.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-aws** : Add support for AwsSdkAsyncClient. H/T @oharaandrew314

### v5.7.4.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-testing-playwright** : [New Module] Easily browser-test your http4k apps with this Playwright JUnit
  extension! H/T @dmcg for the inspiration.

### v5.7.3.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.9.10
- **http4k-htmx** : Added hyperscript.js webjar to the distribution.

### v5.7.2.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-htmx** : [New Module] Basic support for htmx development, including Webjar and custom lens types
- **http4k-testing-webdriver** : Improve support for radio buttons and radio groups in the http4k-testing-webdriver. H/T
  @mbcltd

### v5.7.1.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-contract*** : [Fix #964] ContractRoute - inconsistent behavior on route matching. H/T @potfur for the
  investigation.

### v5.7.0.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-server-undertow** : [Unlikely break] - Reverse removal of the connectRequest from the SSE interface. This
  should undo the break caused by the recent rewrite.
- **http4k-server-jetty** : [Unlikely break] - Reverse removal of the connectRequest from the SSE interface. This should
  undo the break caused by the recent rewrite.

### v5.6.5.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-testing-approval** : Whitespace is now trimmed from end of approval file content. Improves compatibility with
  IntelliJ (as final line endings might be added automatically)
- **http4k-testing-webdriver** : [Fix #963] Submitting empty textarea form element in the webdriver causes a validation
  error

### v5.6.4.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-server-apache4**: Upgrade compromised `commons-codec` version. H/T @oharaandrew314
- **http4k-template-jte** : [New module] JTE templating support

### v5.6.3.0

- **http4k-security-oauth** :Add ability to override response mode in OAuthProvider.

### v5.6.2.1

- **http4k-core** : [Fix] Extend URI now supports fragment parameters

### v5.6.2.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-security-oauth** : [Fix] In-memory request tracking for FakeOAuthServer now supports full AuthRequest.

### v5.7.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-core** : Add some filters for Serverless functions.

### v5.6.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Added `nonBlank()` to set of standard BiDiMappings. H/T @dmcg
- **http4k-core** : [Unlikely break: Fix #956] Lenses don't really work for optional fields in HTML form parsing.
  Form-fields are now filtered for values which are not blank. This means that you may need to change form lenses to be
  optional and default to an empty string if they are missing.

### v5.5.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-cloudnative** - Add support for enums in EnvironmentKey
- **http4k-testing-tracerbullet** : [Breaking] Fixed SequenceDiagrams for Mermaid to be formatted correctly. This may
  break approval files for any tests.

### v5.4.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-client-helidon** : API changes from Helidon alpha to M1
- **http4k-server-helidon** : API changes from Helidon alpha to M1
- **http4k-contract** : [Fix #750] JacksonFieldMetadataRetrievalStrategy is incompatible with kotlinx.serialization
  @Serializable classes. H/T @krissrex
- **http4k-realtime-core** : [Fix #951] Add filters to initialise request context for SSE and WS.
- **http4k-realtime-core** : [Fix #885] Accept websocket subprotocols. Note that not all servers are currently supported
- **http4k-server-jetty** : [Fix #885] Support subprotocols for Websockets

### v5.4.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-aws**: [Fix #656] AWS request signing issue for URLs with special characters. H/T @krissrex
- **http4k-aws**: [Fix #947] AWS request signing issue for duplicated headers and header values with multiple spaces.
  H/T @krissrex
- **http4k-format-kondor-json**: [Unlikely Break] Upgrade kondor-json to 2.0.0. H/T @FredNordin

### v5.3.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.9.0.
- **http4k-core** : Surface root error messages in Body lenses when failure occurs on deserialisation.
- **http4k-template-thymeleaf** : [Unlikely Break] Use HTML rendering mode and .html suffix by default for Thymeleaf
  templates. H/T @mikaelstaldal

### v5.2.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : [Fix #939] Override all Request and Response mutators for routed messages. H/T @kwydler

### v5.2.0.0

- **http4k-contract-jsonschema** : [New module] Extracted this so we can reuse in non-OpenAPI scenarios
- **http4k-contract** : [Deprecation] Repackaging of JSON schema classes. Should only affect users if they have
  explicitly used/extended the standard behaviour.

### v5.1.2.1

- **http4k-serverless-lambda*** : [Fix #936] AWS SQS null deserialization issues

### v5.1.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-oauth*** : Remove dependency on Kotlin-reflect by adding custom adapters. H/T

### v5.1.1.1

- **http4k-serverless-lambda*** : [Fix #933] AWS SQS deserialization issue when md5OfMessageAttributes is null. H/T
  @oharaandrew314

### v5.1.1.0

- **http4k-realtime-core** : Readd test client methods for SSE and WS

### v5.1.0.0

- **http4k-server-realtime-core** : [Breaking - Fix #931] Change Websocket and SSE interfaces to return `WsResponse`
  and `SseResponse` objects. This makes it easier to set response headers and control if a connection is made from the
  incoming request as it is no-longer hidden (it is exposed at the top level instead of being hidden in the SSE and
  Websocket objects). It also means that the interfaces for the protocols follow the same pattern.
- **http4k-server-jetty** : As above
- **http4k-server-undertow** : As above
- **http4k-core** : [Fix #930] Update content-length header after GZipping it. H/T @bjornbugge

### v5.0.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*** : [Breaking] Remove all previous deprecations from all modules for v4. To upgrade cleanly, first upgrade
  to `v4.48.0.0` and then re-upgrade to `v5.0.0.0`. This will ensure that you only have to deal with Deprecations
  between the major versions.
- **http4k-templates-dust**: [Breaking] Nashorn is finally removed, so we are dropping support for this module. If you
  are on-pre Java 19 you can continue to use the old module version with no breaking changes.
- **http4k-***: [Breaking] http4k is now built with Java 20. We are still compiling for older Java versions. New major
  versions will now be incoming with every major JDK release in order to track new and retired JVM features (6 month
  cycle).
- **http4k-server-jetty**: New Server Backend `JettyLoom`, based on Loom VirtualThreads. Requires Java 21 to use.
  Standard `Jetty` remains usable with any Java version.
- **http4k-core**: New Server Backend `SunHttpLoom`, based on Loom VirtualThreads. Requires Java 21 to use.
  Standard `SunHttp` remains usable with any Java version.
- **http4k-server-helidon**: [New Module] Helidon is a Loom-first rewrite of the popular server. Requires Java >= 19 to
  use.
- **http4k-server-websocket**: [New Module] A lightweight Websocket server built
  on  [TooTallNate/Java-Websocket](https://github.com/TooTallNate/Java-WebSocket). H/T @oharaandrew314
- **http4k-client-helidon**: [New Module] An HTTP client build from the ground up to take advantage of project Loom.
  Requires Java >= 19 to use.
- **http4k-format-kondor-json**: [New Module] Support for [KondorJson](https://github.com/uberto/kondor-json) , the
  reflection-free JSON library.
- **http4k-testing-tracerbullet**: [New Module] TracerBullet allows you to hook into the http4k `Events` implementation
  to visually document your applications through testing. See example in reference guide.
- **http4k-contract**: Allow RouteMetaDsl to be marked as hidden H/T @oharaandrew314

### v4.48.2.0

- **http4k-*** : [Commercially licensed](https://http4k.org/commercial-license) LTS version of http4k v4. This is a marker release only and is covered by
  the [http4k Enterprise Edition](https://http4k.org/enterprise) subscription. Non-licensed parties should NOT use this version of http4k libraries. Either
  downgrade to the Apache2 licensed v4.48.0.0, or contact us to arrange an http4k Enterprise Edition subscription.

### v4.48.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.8.22.

### v4.47.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-incubator** Further simplifications of tracing algorithm

### v4.47.1.0

- **http4k-core** Make it easy to propagate or update trace spans in ZipkinStorage
- **http4k-incubator** Further simplifications of tracing algorithm

### v4.46.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Added status lookup by code. H/T @jhult
- **http4k-core** : [Unlikely break] Client request tracing now sets and resets the ThreadLocal containing the current
  Zipkin traces. Possible break
  if you were relying on Zipkin state in a downstream handler. This change will allow better in-memory testing as traces
  will be reported correctly inside the context of the filter.
- **http4k-incubator** : [Break] Changes to improve how we create Tracing trees, and this the signature of the Tracer to
  take EventNode which is a tree node.

### v4.45.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core**: [Breaking] Fix #912 - CatchLensFailure filter now can pass the Request object into the receiver. H/T
  @mikaelstaldal
- **http4k-server-format-moshi**: Add support for Sets
- **http4k-security-oauth**: [Breaking] AccessTokens create method took an unnecessary duplicate parameter. To fix, just
  remove the `authorizationCode` parameter from your implementations and use the code from the `tokenRequest`

### v4.44.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core**: SameSite cookie is now lax when it comes to casing.

### v4.44.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : [Breaking] Allow setting of compression level on GZip filter in both Streaming and Memory mode. To
  fix, simply change from `GzipCompressionMode.Memory/Streaming` to `GzipCompressionMode.Memory()/Streaming()`

### v4.43.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : [Fix] #901. Improve performance of GZip in streaming mode.

### v4.43.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-undertow** : Upgrade websocket requests based on other common headers. H/T @endofhome
- **http4k-security-oauth** : [Breaking] Make full callback URI available as part `AuthorizationCodeMissing` error.
  Fixes #895
- **http4k-core** : Static resources now return directives as well as content type on served assets.

### v4.42.1.0

- **http4k-*** : Upgrade some dependency versions.

### v4.42.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-kotest** : [Possible break] Fix of [this Kotest issue](https://github.com/kotest/kotest/issues/3130)
  in new dependency release might lead to some surprising changes in behaviour of matchers for comparing JSON nodes

### v4.41.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract-ui-redoc**: [New Module] Serve Redoc with the `redocUiWebjar` function.
- **http4k-contract**: [New Feature] Serve Redoc with the `redocUiLite` function.
- **http4k-contract-ui-swagger**: [Fix] #880. `swaggerUiWebjar` now works properly with a non-root path. Plus
  performance improvements.

### v4.41.3.0

- **http4k-incubator** TracerBullet diagrams have more options for reporting errors.

### v4.41.2.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.8.20.
- **http4k-incubator** TracerBullet diagrams have added colours.

### v4.41.1.1

- **http4k-contract-ui-swagger** Fix dependency from provided -> api

### v4.41.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-opentelemetry*** :Fix #867. OpenTelemetry tracing uses bad default span naming. H/T @krissrex for the report.
- **http4k-contract-ui-swagger** : [New Module] Serve a customized Swagger UI via a bundled WebJar with the
  new `swaggerUiWebjar` function. H/T @oharaandrew314
- **http4k-contract** : Deprecate `swaggerUI` in favor of new `swaggerUiLite` function, which uses a new config format.
  H/T @oharaandrew314

### v4.41.0.0

- **http4k-core** : [Unlikely break] Fix creation of UriTemplate when it starts/ends with multiple slashes. This
  shouldn't cause any problems that we know about, but we are bumping the breaking version number just in case.

### v4.40.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-client-apache*** : Fix #866 - ApacheClient does not handle SocketException.

### v4.40.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-incubator** : TracerBullet now renders results of tests by default. Use `RenderingMode` to switch off this
  default behaviour.

### v4.40.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-moshi-yaml** : [Possible clash/break] Upgrade to v2.0 of SnakeYaml (CVE fixes etc) may break
  dependencies which previously used v1.3X.X. It is safe to pin your SnakeYaml version to 1.3X.X if there is a clash
  with other libraries in your stack.

### v4.39.0.0

- **http4k-contract** : [Breaking] Support for HTTP webhooks and callbacks in OpenApi3 models. Note that the Swagger UIs
  do not support OA 3.1.0 yet so we have limited the OA version number to 3.0.0.

### v4.38.0.1

- **http4k-core** : [Fix] Header parsing to split correctly.

### v4.38.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.8.10.
- **http4k-core** : [Unlikely break] Header values now trim leading space (as per RFC)
- **http4k-incubator**: Added D2 support for tracing diagrams.
- **http4k-testing-approval**: Make tests line-ending-agnostic. H/T @oharaandrew314
- **http4k-format-*** : Various tweaks to modules to standardise behaviour. H/T @oharaandrew314

### v4.37.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.8.0.
- **http4k-core** : [Fix] #846 - Status.hashCode is inconsistent with Status.equals.
- **http4k-contract** : Add new endpoint security type: `OpenIdConnectSecurity`. H/T @oharaandrew314
- **http4k-contract** : `swaggerUi` now supports Oauth2 redirects. H/T @oharaandrew314

### v4.36.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-multipart** : Add lensing of Multipart form fields using JSON and Automarshalling
- **http4k-server-jetty** : Add support for serving SSE. H/T @FredNordin
- **http4k-contract** : [Breaking Fix] Fix #842 - Map OpenAPI implementation adds all properties as required H/T @BBB

### v4.35.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Allow access-control-max-age header to be set from cors policy. H/T @moddular
- **http4k-contract** : [Fix] Or security renderer was not rendering properly when the component parts are themselves
  composite securities.

### v4.35.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-incubator**: Trace diagram improvements for PUML, Mermaid and Markdown.

### v4.35.2.0

- **http4k-incubator** : More diagram tweaking.

### v4.35.1.0

- **http4k-incubator** : Tweak of some diagramming.

### v4.35.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-failsafe** : [New Module!] Failsafe is a lightweight, zero-dependency library for handling failures.
  H/T @FredNordin
- **http4k-incubator** : [Breaking] Rewrite of infrastructure for generating tracing diagrams, including new interfaces
  and support for rendering to various formats. Initial support for PUML and Mermaid.

### v4.34.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-undertow** : Remove extra dependencies which aren't needed.
- **http4k-contract**: fix Path value resolution it starts with same string as the prefix URL segment. H/T @tkint

### v4.34.3.1

- **http4k-*** : Fix #827 - Requests with unknown HTTP method result in uncaught exceptions

### v4.34.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract** : Support for arrays of enums in OA3.

### v4.34.2.0

- **http4k-*** : Upgrade some dependency versions.

### v4.34.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-template-rocker** : [New module] Compile-time templating with Rocker!

### v4.34.0.4

- **http4k-contract-** : Fix errant import which broke multipart Openapi V3 spec.

### v4.34.0.3

- **http4k-format-*** : Remove `Json` extension method on `MultipartFormField.Companion` due to problem in JUnit.
  Re-re-fix.

### v4.34.0.2

- **http4k-format-*** : Remove `Json` extension method on `MultipartFormField.Companion` due to problem in JUnit. Refix.

### v4.34.0.1

- **http4k-format-*** : Remove `Json` extension method on `MultipartFormField.Companion` due to problem in JUnit.

### v4.34.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.7.21.
- **http4k-format-*** : Added `auto()` methods to arbitrary lenses (so Query, Header, FormField etc..)
- **http4k-core** : [Unlikely break] `reverseProxy()` now takes the authority into account instead of just the hostname
  from the request. This should only impact you if you are doing reverse proxy operational on client side and using
  localhost without a port as a proxy. To fix - simply add the port to your proxying setup and all should be good.
- **http4k-contract*** : Fix: Remove duplicate content type header.

### v4.33.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-ktor*** : Fix: Remove duplicate content type header.

### v4.33.2.1

- **http4k-contract** : Fix OpenApi rendering for enums when there isn't reflection.

### v4.33.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-resilience4j-jetty** : Fix #804 - CircuitBreaker counts error twice, once as an error and once as a success
- **http4k-client-okhttp** : Added websocket client. H/T @FredNordin.
- **http4k-format-argo** : Fix problem with duplicate keys when creating objects.
- **http4k-security-oauth** : Ability to add scopes to the OAuth refresh token. H/T @p10r

### v4.33.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-client-jetty** : Added websocket client. H/T @FredNordin.
- **http4k-format-moshi** : Add facility to use lightweight metadata adapter instead of Kotlin reflect. H/T
  @oharaandrew314

### v4.33.0.0

- **http4k-*** : Upgrade some dependency versions, including CVE fix for Handlebars.
- **http4k-multipart**: [Breaking] Add `DiskLocation` and the ability to keep uploaded files permanently stored on disk.
  H/T @jippeholwerda

### v4.32.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Move Jakarta Servlet code from Jetty as is now shared.
- **http4k-contract** : Add `UserCredentialsOAuthSecurity`. This allows the OpenApi spec to define a Resource Owner
  Password Credentials grant. It also includes a shortcut to load the principal into a `RequestContextLens`. H/T
  @oharaandrew314
- **http4k-core**: Add `StringBiDiMappings.csv` to map between string and list, with a configurable delimiter and
  element mapping. H/T @oharaandrew314
- **http4k-multipart**: [Breaking] Add `DiskLocation` and the ability to keep uploaded files permanently stored on disk.
  H/T @jippeholwerda

### v4.32.3.0

- **http4k-*** : Upgrade some dependency versions including CVE fix for Undertow backend.

### v4.32.2.0

- **http4k-core** : Add `StringBidDiMapping.basicCredentials` to easily convert between `Credentials` and basic auth.
  H/T oharaandrew314
- **http4k-core**: Add `Header.AUTHORIZATION_BASIC` lens to easily get and set basic `Credentials` for a message. H/T
  oharaandrew314
- **http4k-contract**: `BasicAuthSecurity` now supports a `RequestContextLens` to store the principal. H/T
  oharaandrew314

### v4.32.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-moshi*** : Added ability to make Automarshallers strict.

### v4.32.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.7.20.
- **http4k-testing-webdriver** : [Unlikely Break] Upgrade has removed deprecated method.

### v4.31.0.0

- **http4k-core** : [Unlikely Break] Added `ZipkinTraceStorage`, defaulting to ThreadLocal implementation. This allows
  centralised storage of trace information in non-standard threading environments (eg. coroutines).

### v4.30.10.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : YAML is now a recognised content type.

### v4.30.9.0

- **http4k-cloudevents** : Add custom lenses to retrieve data from a cloud event and an extension function to set it.

### v4.30.8.0

- **http4k-cloudevents** : Add `Jackson.cloudEventsFormat()` so we can use custom formats in cloud events lenses

### v4.30.7.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Fix #779: SunHttp does not blow up if you add a ll value.

### v4.30.6.0

- **http4k-*** : Upgrade some dependency versions.

### v4.30.5.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-client-websocket**: Fix #775 - WebsocketClient.nonBlocking cannot receive messages in binary mode. H/T
  oharaandrew314

### v4.30.4.0

- **http4k-*** : Upgrade some dependency versions.

### v4.30.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-oauth** : RefreshingOAuthToken does not blow up when no expiry returned by server.

### v4.30.2.1

- **http4k-format-moshi-yaml** : [Fix] Re-fix YAML defaults for over greedy boolean values (regression caused by upgrade
  to SnakeYaml).

### v4.30.2.0

- **http4k-security-oauth** : Make `FakeOAuthServer` more configurable, and removed the need for passing in an auth-code
  generator.

### v4.30.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-oauth** : [Unlikely Break] Converted AccessToken to be an interface, and internalised a lens which
  shouldn't have been used by anyone. To fix uses of `accessTokenResponseBody`, replace
  with `Body.auto<AccessTokenResponse>().toLens()`, importing from OAuthServerMoshi.

### v4.29.1.0

- **http4k-*** : Upgrade some dependency versions.

### v4.29.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-oauth** : [Unlikely Break] Slight changes to CSRF generator interface. Should be easy to fix.

### v4.28.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-oauth** : Internal refactoring

### v4.28.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-client-okhttp** : Handle previously escapable HTTP client timeout case.
- **http4k-contract** : Added Swagger UI helper route. H/T @oharaandrew314

### v4.28.0.0

- **http4k-*** : Upgrade some dependency versions, including CVE fix for Undertow backend.
- **http4k-contract** : [Unlikely break] Remove direct dependency on kotlin-reflect JAR, as it is brought in
  my `http4k-format-jackson` anyway. This builds ok but we have bumped the version number just to be sure. H/T
  @oharaandrew314 for the inspiration.
- **http4k-format-core** : Add `ContentNegotiator` and auto versions to be plugged into `http4k-format-*` modules. H/T
  @oharaandrew314
- **http4k-core**: Add cors exposed headers property. H/T @oharaandrew314

### v4.27.4.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-moshi*** : Upgrade Moshi to introduce a JSON node model, thus converting Moshi to be an
  AutoMarshallingJson. This should open the door to us eventually allowing Moshi to be used in http4k-contracts (and
  OpenAPI). Massive H/T to @oharaandrew314 for the work that went into this.

### v4.27.3.0

- **http4k-contract** : OpenApi3 Operation Ids now replace '-' with '_', as '-' interfere with generation of OpenAPI
  clients.

### v4.27.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-graphql** : Add GraphQL explorer for http4k-graphql. H/T @arnabkd
- **http4k-realtime-core** : Add helper for test Websocket. H/T @oharaandrew314
- **http4k-resilience4j*** : Fix #745: ResilienceFilters.CircuitBreak counts an error twice: once as successful, once as
  error.

### v4.27.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Added support for Web Linking header standard
- **http4k-multipart**: Fix multipart upload failure if charset is included in content type. H/T @wickwirew
- **http4k-server-jetty**: Remove usage of deprecated status description API. H/T @@makowalski + @mandyvuong

### v4.27.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.7.0

### v4.26.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : [Unlikely break] Remove dependency on kotlin stdlib JDK 8 as we don't need it to compile. If this
  causes a problem, simply re-add `api(Kotlin.stdlib.jdk8)` to your project dependency list.
- **http4k-*** : Fix #744 - Provided dependencies included as runtime in http4k versions > 4.19.1.0.

### v4.25.16.2

- **http4k-core** : Fix query parameter parsing when value contained `=`. H/T @overfullstack
- **http4k-security-digest** : Fix digest challenge parsing when nonce contained `=`. H/T @oharaandrew314

### v4.25.16.1

- **http4k-contract** : [Revert fix] - File field is described as "string" instead of "file" in OA3 specification.

### v4.25.16.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Deprecate eTag filter in favour of ETagSupport.
- **http4k-contract** : [Fix] - File field is described as "string" instead of "file" in OA3 specification.

### v4.25.15.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Fix #738 - Calculating eTag ate body.
- **http4k-core** : Caching filters now replace headers instead of adding them.
- **http4k-server-jetty** : Change constructor to use supported shutdown mode. H/T @jshiell

### v4.25.14.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Refreshing Credentials Provider now does not block if there is more than half of the expiring time
  left.
- **http4k-core** : Fix #735 - use whole message body for etag hash. H/T @aSemy
- **http4k-metrics-micrometer** - Enable publishPercentileHistogram for Micrometer request timer H/T @jakubjanecek

### v4.25.13.0

- **http4k-server-***: Add support for graceful shutdown (available to most server implementations) H/T @nlochschmidt
- **http4k-core**: Simplify hex decoding H/T @dzappold

### v4.25.12.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-moshi-yaml-***: Replace default YAML boolean resolver to be less greedy.

### v4.25.11.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.6.21.
- **http4k-core**: Fix #728 - No way to set the request timeout when using the JavaHttpClient. H/T @gmulders
- **http4k-oauth-security**: Add missing Moshi adapter

### v4.25.10.1

- **http4k-core**: Fix ServerFilters.BasicAuth handling of passwords containing colons H/T @robd

### v4.25.10.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Expand out values4k lens option
- **http4k-core** : Allow cookie values to be returned unquoted H/T @2x2xplz
- **http4k-format-*** : Throw a lens failure if a valid locale was not parsed H/T @oharaandrew314
- **http4k-opentelemetry** : Fix #726 - OpenTelemetry: t.localizedMessage can't be null

### v4.25.9.0

- **http4k-*** : Upgrade some dependency versions, including Ktor to v2.0.0
- **http4k-format-jackson-csv*** : [New module] H/T @oharaandrew314 for the contribution.
- **http4k-core**: New standard mappings for Time primitives. H/T @oharaandrew314

### v4.25.8.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.6.20.
- **http4k-core**: Enable overridable behaviour for CatchAll filter. H/T @dcmg
- **http4k-multipart**: Add disk cache path to MultipartFormBody.from() parameters. H/T @rny

### v4.25.7.0

- **http4k-client-fuel**: [New module] An http4k client based on [Fuel](https://github.com/kittinunf/Fuel) with both
  sync
  and async support.

### v4.25.6.0

- **http4k-*** : Upgrade some dependency versions, including Jackson to overcome CVE-2020-36518.

### v4.25.5.2

- **http4k-contract**: Don't output required fields into OpenAPI if there are none.

### v4.25.5.1

- **http4k-contract**: Small tweak to internal API

### v4.25.5.0

- **http4k-contract**: Add format OpenApi hints to Arrays and Maps

### v4.25.4.1

- **http4k-contract**: Remove println from AutoJsonToJsonSchema. Doh!

### v4.25.4.0

- **http4k-format-***: Correctly identify integer and number JSON types. This has a knock on effect in OpenApi
  specifications.

### v4.25.3.0

- **http4k-serverless-tencent** : Downgrade events library as is insecure.

### v4.25.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract**: Values4k metadata population for OpenApi3 specifications (via
  Values4kFieldMetadataRetrievalStrategy).

### v4.25.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract**: Values4k metadata population for OpenApi3 specifications (via
  Values4kFieldMetadataRetrievalStrategy).

### v4.25.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-oauth** [Breaking]: Rename `OauthCallbackError` to `OAuthCallbackError`

### v4.24.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-webdriver*** : [Breaking] Upgrade of webdriver to V4 has changed the APIS. The custom `By`
  implementation is no longer required so you can use the inbuilt Selenium version instead. The disabledCssSelector By
  implementation has been removed, although you can simply replicate this using the existing CSS selector model.

### v4.23.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract**: Support OA3 meta fields on properties if they are populated by a custom annotation.
- **http4k-graphql** : [Possible breaks] Due to upgrade of underlying graphql lib.

### v4.22.0.1

- **http4k-security-oauth**: Fix error messages for oauth callback failures

### v4.22.0.0

- **http4k-security-oauth** [Breaking]: apiBase path is now preserved when building auth and token uris
- **http4k-security-oauth** [Breaking]: provide reason when an oauth callback fails
- **http4k-security-oauth** [Breaking]: allow id token consumer to fail authentication flow

### v4.21.1.1

- **http4k-contract**: OpenApi3 - Expose new prefix-overriding in OpenApi definitions.

### v4.21.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract**: OpenApi3 - Ability to provide prefixes for all models in a tree. This allows you to have multiple
  versions of a single model in the specification (at the cost of duplicated schema models).

### v4.21.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core**: [Breaking] All metrics now include `path` when labelled and routed. For consistency, `.` in path
  names are now convert to underscores as well. Regexes are also removed from paths on both client and server. H/T
  @hektorKS
- **http4k-testing-strikt**: Fix #709 - Strikt assertion builder for Uri.path H/T @michaelbannister

### v4.20.2.0

- **http4k-contract**: OpenApi3 - Don't add required field if no fields are required!

### v4.20.1.0

- **http4k-contract**: Fix #706: Form "multi" lens's do not render an items field in contracts.
- **http4k-testing-chaos**: ChaoticHttpHandler disables Chaos API when reflection not available.

### v4.20.0.0

- **http4k-core**: Fix #704: Filters are recreated on every request/ H/T @hektorKS
- **http4k-core**: Fix #702: TrafficFilters.ReplayFrom doesn't correctly read from Replay.
- **http4k-server-netty**: Fix #703: Netty: null cannot be cast to non-null type java.net.InetSocketAddress
- **http4k-client-apache-async**: Remove usage of deprecated API
- **http4k-client-jetty**: Remove usage of deprecated API
- **http4k-testing-webdriver**: Remove usage of deprecated (internal) API
- **http4k-*** : Upgrade some dependency versions.

### v4.19.5.0

- **http4k-client-websocket** : Apply a timeout when creating a blocking client websocket connection

### v4.19.4.0

- **http4k-*** : Upgrade some dependency versions.

### v4.19.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-opentelemetry** : Fixes #697: Upgraded OpenTelemetry version to 1.11.0 H/T @jenarros

### v4.19.2.0

- **http4k-server-jetty** : Replace conscrypt with internal java for ALPN server

### v4.19.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Added ContentDispositionAttachment server filter. H/T @jenarros
- **http4k-core** : Fix path conversion for static routing handlers with trailing. H/T @jenarros
- **http4k-contract** : Support non-JSON schema types in request definitions.

### v4.19.0.0

- **http4k-core** : [Potential Break] Fix #693 Cookie implementation uses LocalDateTime val which is implicitly turned
  into GMT time for cookie. Break is that Cookies now run from Instant instead of LocalDateTime. Thanks to
  @maedjyuk-ghoti for alerting us to chase down this 5y+ standing bug!
- **http4k-security-oauth** : Fixes to the `InsecureCookieBasedOAuthPersistence` to make it more user-friendly.
- **http4k-server-netty** : Keep-alive for Netty when not streaming. H/T @jakubjanecek for the contrib!

### v4.18.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Fixed URLPathSegment encoding/decoding based on RFC 3986. H/T @jenarros for the thoughtful and
  through contribution!

### v4.17.9.0

- **http4k-core** : Added mapping for enum() in lenses.

### v4.17.8.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract** : Fix #687 - OpenApiV3 object serialization. H/T @lawkai

### v4.17.7.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-moshi-yaml** : Fix for serialising Maps with null values (the key should still be rendered!)
- **http4k-format-moshi-yaml** : Remove accidental stack trace dump.

### v4.17.6.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-moshi-yaml** : [New module] YAML marshalling with zero-reflection is now possible due to a combination
  of Moshi and SnakeYaml
- **http4k-core** : Fix to HttpEvent to use correct value in xUriTemplate instead of full path.
- **http4k-format-jackson-xml** : Add autoBody for ConfigurableJacksonXml. H/T @oharaandrew314

### v4.17.5.0

- **http4k-*** : Upgrade some dependency versions, including ForkHandles to 2.0.0.0.
- **http4k-core** : Fix to HttpEvent to use correct value in xUriTemplate instead of full path.

### v4.17.4.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.6.10
- **http4k-incubator** : Playing with TracerBullets... a generic interface for building TraceTrees from lists of
  MetadataEvents.

### v4.17.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-approval** : Fix #679. Approval tests delete actual when passing.

### v4.17.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract** : Added Servers to OpenApi renderer. H/T @zsambek and @MarcusDunn for making it happen.

### v4.17.1.0

- **http4k-core** : Make timeouts configurable for `Java8HttpClient`.

### v4.17.0.0

- **http4k-*** : [Careful] Upgrade some dependency versions, including Kotlin to 1.6.0.
- **http4k-*** : [Breaking] Removal of all previously deprecated methods and types. To ensure you get the smoothest
  experience, please upgrade to v4.16.3.0 first, deal with the replacements and then upgrade to 4.17.0.0

### v4.16.3.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-approval** : Check the content type after the content is checked.

### v4.16.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract** : Support for top-level enums in schema.
- **http4k-contract** : Support for enums in Header/Query/Paths. Finally!

### v4.16.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*** : Upgrade build process to Kotlin. H/T @franckrasolo

### v4.16.0.0

- **http4k-contract** : [Breaking] Added API-level tags to the contract rendering.
- **http4k-serverless-lambda** : Fix encoding of body to work with gzip filter

### v4.15.0.0

- **http4k-contract** : [Break] BearerAuthSecurity is now more typesafe when taking a lens.

### v4.14.1.4

- **http4k-serverless-lambda** : More fixing of deserialisation of SNS events.

### v4.14.1.3

- **http4k-serverless-lambda** : Fix deserialisation of SNS events.

### v4.14.1.2

- **http4k-contract** : Fix #667 - Jackson annotations being missed in FieldRetrieval.
- **http4k-undertow** : Server now handles HTTP requests gracefully when there is no HTTP handler set.

### v4.14.1.1

- **http4k-core** : ChaoticHttpHandler is now event better behaved when chaos is not enabled and respects routing
  templates when applying.
- **http4k-core** : Fix #665 - OpenAPI json is incorrect when multi string query lens with defaulted values is used. H/T
  @suyash192

### v4.14.1.0

- **http4k-core** : ChaoticHttpHandler is now better behaved when chaos is not enabled.

### v4.14.0.0

- **http4k-core** : Tidying up HttpEvents
- **http4k-graphql** : [Break] Handle null variables in calls.

### v4.13.4.0

- **http4k-core** : Added convenience HttpEvents

### v4.13.3.0

- **http4k-core** : ServerFilter request tracing now reinstates previous trace on exit instead of clearing it.

### v4.13.2.0

- **http4k-core** : Make MetadataEvent a data class.

### v4.13.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Rename AsyncHttpClient to AsyncHttpHandler (deprecation).
- **http4k-contract** : Fix #664 - Introduce OpenAPIJackson to not serialize nulls by default into OpenAPI specs. If you
  use your own Jackson instance, you can replicate this behaviour by using `.setSerializationInclusion(NON_NULL)` on
  your custom `ObjectMapper` implementation.

### v4.13.0.0

- **http4k-core** : Reverse Proxy available in both routing and non-routing version. Use reverseProxy() or
  reverseProxyRouting() accordingly

### v4.12.3.1

- **http4k-core** : Reverse Proxy router now falls back to URI host when Host header missing.

### v4.12.3.0

- **http4k-security-oauth** : Nicer OAuth client filters.

### v4.12.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract** : Fix #657 Use jackson to serialize enum models for OpenApi.

### v4.12.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Fix TrafficFilters.RecordTo eating body stream when used on a server.

### v4.12.0.1

- **http4k-*** : Fix #652 - AWS event format adapters have fields with wrong cases.

### v4.12.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.5.30.
- **http4k-testing-chaos** : [Break] Behaviour is now an abstract class instead of a typealias. Super simple to fix. :)

### v4.11.0.1

- **http4k-graphql** : Fix - Downgrade graphql-java and fix Graphql reference example. 4.11.0.0 contained an
  incompatible version of graphql-java for generate use. H/T @razvn for spotting and fixing. :)

### v4.11.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-jackson** : Fix #646 - Boolean field can escape lens check without throwing
  MissingKotlinParameterException.
- **http4k-aws** : Set the query parameter to empty string if it's value is null, instead of "null". H/T @raelg for the
  PR.
- **http4k-contract** : [Possible (small) Break] Fix #644 - Lazy init contract without path params: Type mismatch.
  Contract routes with 0 parameters are now able to be constructed lazily - which has added (for consistency) a
  secondary `to(fn: () -> HttpHandler)` function to the construction DSL. This may cause overload ambiguity when routes
  are defined withtout the request input parameter. To fix, un-ambiguate you bindings! (eg. `to { Response(OK) }`
  becomes `to { _ -> Response(OK) }`). H/T @dbacinski for the investigation.

### v4.10.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Fix #638 - Revert changes to make Uri incompatible with <J10. H/T @pwteneyck.

### v4.10.0.1

- Mistakenly released version with wrong number of digits. Re-release for clatiry

### v4.10.0.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract*** : Spec Fix: OpenAPI2 cannot contain oneOf responses as is illegal in spec.
- **http4k-opentelemetry** : [Unlikely Break] API changes and renames due to library API changes.

### v4.9.10.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-digest*** : [New module] H/T @oharaandrew314 for the contribution!

### v4.9.9.0

- **http4k-contract** : Fix #626 - Non JSON bodies do not display examples.
- **http4k-*** : Upgrade some dependency versions.

### v4.9.8.0

- **http4k-testing-chaos*** : Added `ChaoticHttpHandler` to allow easy creation of HttpHandlers which have a Kotlin API
  for creating chaos.
- **http4k-format-moshi*** : Fix to support marshalling of exceptions and added IsAnInstanceOfAdapter to capture
- **http4k-*** : Upgrade some dependency versions.

### v4.9.7.0

- **http4k-*** : Upgrade some dependency versions.

### v4.9.6.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-strikt** : [New module] Matchers for Strikt assertion library.
- **http4k-core** : no longer exposing `UriTemplate.trimSlashes()` . H/T @PaulienVa

### v4.9.5.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-lambda** : Functions can now be matched on a pattern instead of an exact match.

### v4.9.4.0

- **http4k-serverless-lambda-runtime** : [New module] Sidestep the AWS Lambda Runtime with the super lightweight http4k
  version!

### v4.9.3.1

- **http4k-format-moshi** : Fix Moshi to use nullsafe value adapters.

### v4.9.3.0

- **http4k-serverless-lambda** : Move initialisation of Moshi into loading stage for AWS Lambda functions.

### v4.9.2.0

- **http4k-contract** : Fix #622. DELETE requests not rendered with Body in OpenApi
- **http4k-serverless-lambda** : Remove requirement for dependency on AWS Events JAR.
- **http4k-*** : Upgrade some dependency versions.

### v4.9.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-*** : Allow custom automarshallers to be used for marshalling events in `FnLoader`, `FnHandler`
  construction.
- **http4k-core** : (re)fix Body behaviour for ByteBuffers shorter than the array they wrap. This was taken out due to:
  H/T (again) @npryce
- **http4k-server-jetty** - Multi-frame websocket messages are handled in Jetty. H/T @endofhome

### v4.9.0.2

- **http4k-aws** : Fix AWS request signing when using stream body.

### v4.9.0.1

- **http4k-core** : Revert body buffer "fix".

### v4.9.0.0

- **http4k-serverless-** : Reworking of Serverless infrastructure to support calling Serverless Functions using
  automarshalled event classes. New concepts of FnHandler and FnLoader (analogues to existing HttpHandler and
  AppLoader). Docs and examples coming soon!
- **http4k-serverless-lambda*** : Support for FnHandlers, with super lightweight unmarshalling of event classes via
  Moshi. Conversion of all AWS functions to use RequestStreamHandlers under the covers instead of slow marshalling via
  Jackson. New FnHandlers should extend `AwsLambdaEventFunction` for events, or the existing `ApiGateway*Function`
  classes for HTTP functions. Automarshalling support for the following AWS event types, extensible by providing own
  Moshi adapter:
    - DynamodbEvent
    - KinesisEvent
    - KinesisFirehoseEvent
    - S3Event
    - ScheduledEvent
    - SNSEvent
    - SQSEvent
- **http4k-serverless-alibaba** : [Breaking] Support for FnHandlers. Old style HTTP Handlers should now
  extend `AlibabaCloudHttpFunction`. Event functions should extend `AlibabaCloudEventFunction`. Extensible
  automarshalling support for event types using Moshi.
- **http4k-serverless-gcf*** : Support for FnHandlers. Old style HTTP Handlers should now
  extend `GoogleCloudHttpFunction`. Event functions should extend `GoogleCloudEventFunction`. Extensible automarshalling
  support for event types using Moshi.

### v4.8.2.0

- **http4k-*** : Upgrade some dependency versions. Remove excess dependency on alibaba libraries which depend on
  vulnerable libs.

### v4.8.1.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Fix Body behaviour for ByteBuffers shorter than the array they wrap. H/T @npryce

### v4.8.0.0

- **http4k-format-moshi** : [Breaking] Add mappings for Map-type and List-like classes to use default serialisers. To
  get around this, create your own Moshi configuration, omitting the `CollectionEdgeCasesAdapter`
- **http4k-websocket-*** : [Breaking] Added support for filters with `WsFilter`, which can be wrapped around
  a `WsHandler` or `WsConsumer` to decorate them with behaviour. This has involved changing `WsHandler` to always return
  a `WsConsumer` even if it doesn't match - in the case of a non-match, the socket is closed immediately.
- **http4k-sse-*** : [Breaking] Added support for filters with `SseFilter`, which can be wrapped around a `SseHandler`
  or `SseConsumer` to decorate them with behaviour. This has involved changing `SseHandler` to always return
  a `SseConsumer` even if it doesn't match - in the case of a non-match, the socket is closed immediately.
- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Repackaging of non-core classes for SSE/WebSockets into new `http4k-realtime-core` module. No action
  required unless these classes are needed without an implementation.
- **http4k-core** : Repackaging of non-core classes for Serverless into new `http4k-serverless-core` module. No action
  required unless these classes are needed without an implementation.

### v4.7.1.0

- **http4k-*** : Upgrade some dependency versions.

### v4.7.0.2

- **http4k-security-oauth** : Added adapter for AccessTokenResponse, meaning you don't need to import Kotlin Reflection
  JAR when using the OAuthServer

### v4.7.0.0

- **http4k-core** : Fix #606 - SPA routers do not respond to OPTIONS requests.
- **http4k-security-oauth** : Replace Jackson with Moshi. This has had the effect of removing any reflection from the
  module (and thus saving 2.5Mb of Kotlin-Reflection dependency). If you still need Jackson, then you need to manually
  add it as a dependency as it was probably missing from your dependency list! :)
- **http4k-*** : Upgrade some dependency versions.

### v4.6.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.4.32 and Jetty to 11.
- **http4k-server-jetty** : [Breaking] The upgrade to Jetty 11.0.X has resulted in some repackaged classes in the Jetty
  source, most notably the Servlet dependency is now based on `jakarta.servlet.http.XXX` classes instead of the
  standard `javax.servlet` package.
- **http4k-opentelemetry** : [Breaking] API changes and renames due to library API changes.

### v4.5.0.1

- **http4k-core** : Fix `SunHttp` not complaining if the entire request body is not consumed.

### v4.5.0.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-core** : [Slight break] Hide identity of `JavaHttpClient` and made the . You should be using `HttpHandler`
  anyway... ;)
- **http4k-core** : Fix #598 - Silent exception on 204 with SunHttp. H/T @ToastShaman
- **http4k-core** : Fix #594 - Conditional filter. H/T @jainsahab

### v4.4.2.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-format-*** : Add support for reading inputstreams directly in all automarshaller implementations

### v4.4.1.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-serverless-lambda** : Introduce ApiGatewayRestLambdaFunction to be used with REST Api Gateways

### v4.4.0.1

- **http4k-aws** : Add x-amz-content-sha256 to SignedHeaders (required for on-premise s3). H/T @tkint

### v4.4.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.4.31
- **http4k-opentelemetry** : [Break] OpenTelemetry has hit V1.0, so integrated API changes into filters for collecting
  data.
- **http4k-format-core** : [Break/Repackage] Format `value()` extension functions are now packaged properly.
- **http4k-server-jetty** : We have been alerted to some runtime changes around how Jetty parses paths containing .
  or /. Workaround is to use `HttpConfiguration.httpCompliance = HttpCompliance.RFC7230_LEGACY`, but this is marked as
  legacy and will be deprecated sooner or later. See details
  at: https://github.com/eclipse/jetty.project/issues/6001#issuecomment-786611040
- **http4k-format-moshi** : Moshi now supports AutoMarshallingEvents out of the box.

### v4.3.5.4

- **http4k-*** : Disable publishing of gradle module metadata files to Maven Central.

### v4.3.5.3

- **http4k-*** : Define groupId for all modules so release to Maven Central can use the value from root.

### v4.3.5.2

- **http4k-*** : Filter out irrelevant root artifact. Maven Central is very very annoying.

### v4.3.5.1

- **http4k-*** : Fix artefact signing for maven central.

### v4.3.5.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-core** : [New module] Add WebJars support. Activate WebJars with 1LOC!

### v4.3.4.1

- **http4k-bom** : Fix #588 - Maven Central version of BOM is empty

### v4.3.4.0

- **http4k-contract** : Support Array of parameters in OpenApi2/3 specs.
- **http4k-template-freemarker** : Improvements to configuration of engine.
- **http4k-*** : Upgrade some dependency versions

### v4.3.3.0

- **http4k-core** : Introduce `RequestWithRoute` and `ResponseWithRoute` to allow extending messages post-routing. H/T
  @jenarros

### v4.3.2.2

- **http4k-core** : Fix "and" logic when mixing handler + request routers.
- **http4k-core** : Extend #580 fix to cover absolute paths.

### v4.3.2.1

- **http4k-core** : Fix #580 - `ResourceLoader.Directory` can load resources outside of root directory.
- **http4k-core** : Added values4k extensions for Lenses.
- **http4k-cloudevents** : Jackson is now bundled with the JAR.

### v4.3.2.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-cloudevents** : [New module] Support for CloudEvents using Jackson and pluggable event formats.

### v4.3.0.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.4.30
- **http4k-core** : Removing dependency on JCenter for all compile dependencies.
- **http4k-core** : Add ETag filter. H/T @jshiell
- **http4k-core** : Add more useful filters for request/respons

### v4.2.0.0

- **http4k-server-undertow** : Add WebSocket and SSE support to Undertow.
- **http4k-core** : [Breaking] Related to above, `WsHandler` is now `PolyHandler`. The old type has been deprecated, but
  only API users who are implementing their own handlers may notice.

### v4.1.2.1

- (empty release for testing our automated release process)

### v4.1.2.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Added view support for WebSocket messages.

### v4.1.1.2

- **http4k-core** : Fix cookie parsing for systems using non-English locale. H/T @dzappold for spotting it.

### v4.1.1.1

- **http4k-core** : `RequestTracing` should add a new `parent_id` even if a previous one wasn't previously set.

### v4.1.1.0

- **http4k-*** : Upgrade some dependency versions.

### v4.1.0.0

- **http4k-core** : [Breaking] Remove previously deprecated AutoJsonEvents which was mistakenly left in the 4.0.0.0
  release.
- **http4k-core** : Strip body of GET request in 303 (See Other) redirections in `FollowRedirects`. H/T @dgliosca
- **http4k-core** : Fix behaviour of `FollowRedirects` for in-memory routed handlers.
- **http4k-*** : Upgrade some dependency versions.

### v4.0.0.0

- New versioning scheme! See [announcement](https://www.http4k.org/news/http4k_v4/) for details.
- **http4k-*** : Remove all previous deprecations from all modules. To upgrade cleanly, follow the simple instructions
  in the [announcement](https://www.http4k.org/news/http4k_v4/#upgrading_library_api_changes)
- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-webdriver** : [Breaking] Upgrade of APIs to match new v4 Selenium APIs. It is quite safe to continue
  to use previous versions of the `http4k-testing-webdriver` JAR if you are unable to upgrade immediately. The API is
  reasonably the same, but some of the imports have changed. The main one is that instead of
  importing `org.openqa.selenium.By` you should import `org.http4k.webdriver.By`, which is the new custom
  implementation.
- **http4k-core** : Replace `hostDemux()` with `reverseProxy()`.

### v3.285.2

- **http4k-testing-servirtium** : Fixed #553 - Servirtium storage fix for multi-line bodies.
- **http4k-security-oauth** : Fixed #552 - AccessTokenFetcher initializes all AccessToken fields. H/T @@paraseba

### v3.285.1

- **http4k-format-moshi** : Undo change relating to reading Moshi body lenses from HTTP message streams.

### v3.285.0

- **http4k-*** : Upgrade some dependency versions, including Jetty to v10.
- **http4k-server-jetty* : [Unlikely API break] Caused by Jetty API change.
- **http4k-core* : Renamed AutoJsonEvents to AutoMarshallingEvents
- **http4k-serverless-lambda* : [Unlikely API break] Remove dependency on AWS Events JAR. We now use a Map<String, Any>
  instead. This will only affect you if you needed access to the raw ApiGateway events.

### v3.284.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-servirtium** : ServirtiumServer now only changes the base Url of proxied requests instead of the
  entire path.

### v3.283.1

- **http4k-core** : Fix handling of null status descriptions. H/T @Hakky54 for report and fix.
- **http4k-contract** : Fix #536 (again) - Path encoding fixed using lens. H/T @usand for the report and sticking with
  it!

### v3.283.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Fix #536 - Path encoding fixed using lens.
- **http4k-core** : Support multiple, nested RequestContexts.
- **http4k-format-moshi** : Add support for (de)serialising Unit.
- **http4k-security-oauth** : Ability to provide custom `RedirectionUriBuilder` for non-JWT cases.
- **http4k-testing-chaos** : Ability to name Chaos API in OpenApi document.
- **http4k-opentelemetry** : **Breaking (dependency change)** Upgrade to new 0.12.0 of OpenTelemetry Java API has caused
  some API changes.
- **http4k-format-jackson** : **Breaking (dependency change)** Upgrade to new version of Jackson.
  PropertyNamingStrategies will need to be replaced as old one could cause
  deadlock: https://github.com/FasterXML/jackson-databind/issues/2715
- **http4k-format-jackson-xml** : **Breaking** We recommend that users of this lib **DO NOT UPGRADE** to this release
  due to open bug with nullable fields. See: https://github.com/FasterXML/jackson-dataformat-xml/issues/435 . There is a
  workaround which is to add default values into the nullable fields in your DTO classes. eg.

 ```kotlin
data class MyDto(val field: String? = null)
```

### v3.282.0

- **http4k-serverless-*** : Tidy implementations to be consistent.
- **http4k-testing-webdriver-*** : Fixed radio buttons submitting even when not selected.

### v3.281.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*** : Rework build to use refreshSrcVersions. Massive thanks to @jmfayard
- **http4k-serverless-lambda*** : Fix cookie handling in V2 Lambda adapter.

### v3.280.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-klaxon** : New format module for the lightweight Kotlin JSON library.

### v3.279.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.4.20
- **http4k-core** : Adding routing description to RouterMatch. Simplify Routing logic to remove duplication.
- **http4k-core** : [Breaking from Java] Improved API for Java clients for `Request` and `Response`. To fix, just
  replace `Request.Companion.create()` with `Request.create()`
- **http4k-format-*** : Add ability to override content type for auto-marshalling for JSON .
- **http4k-aws-*** : Fix AwsSdkClient to correctly pass body.

### v3.278.0

- **http4k-security-oauth** [Breaking]: extend `OAuthPersisence.assignToken` to receive an optional IdToken.

### v3.277.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Fix routing when it doesn't match both method and path.

### v3.276.0

- **http4k-graphql** : [New module] Adds integration with `GraphQL-Java` and the ability to serve/consume GQL using the
  standard routing patterns.

### v3.275.0

- **http4k-core** : Reimplemented core routing logic to be fully based on `Routers`. It is now possible to nest
  arbitrary levels of request matching in a mix-and-match way. And it's ace. :)
- **http4k-*** : Pulled out a set of core modules for the various module types (format, template). This has shrunk the
  core module by ~10% in size

### v3.274.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-format-kotlinx-serialization** : Now supports Automarshalling. H/T @zsambek for the PR.
- **http4k-core** : Added Markdown to static Mime-types. H/T @razvn for the PR.
- **http4k-security-oauth** [Breaking]: Don't store the original call that required authentication in the state as it
  runs the risk of being used in an open-redirector phishing attack, instead store it as a value in the oauth
  persistence and retrieved on successful requests H/T @tom

### v3.273.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** [Small break]: Rework of ParameterMatch to consolidate with RouterMatch as they are kind of the same
  thing. ParameterMatch methods are now floating extensions instead, so just import them.
- **http4k-metrics-micrometer** : Remove logging spam. H/T @NersesAM for tracking it down!

### v3.272.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-opentelemetry** : New module for integrating with OpenTelemetry platforms.

### v3.271.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-azure** : New serverless module for Azure Functions!

### v3.270.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-alibaba** : New serverless module for Alibaba Function Compute!
- **http4k-serverless-tencent** : New serverless module for Tencent Serverless Cloud Functions!

### v3.269.0

- **http4k-contract** : Fix #502 - OPTIONS requests not honoured for requests with body
- **http4k-contract** : Support for JavaBeans in OpenAPI descriptions.

### v3.268.0

- **http4k-core** : Add Parameter Match routing, so you can match on presence of parameters in a request
- **http4k-testing-kotest**: Re-add kotest matcher as is fixed in underlying kotest lib.

### v3.267.0

- **http4k-*** : Upgrade some dependency versions.

### v3.266.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Add CustomBasicAuth and ProxyBasicAuth filters. H/T @raymanoz for the PR
- **http4k-core** : Implemented OriginPolicy for CORS. H/T @kratostaine for the PR
- **http4k-server-netty** : Websocket support added. H/T @carbotaniuman for the PR

### v3.265.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-oauth**: Result4k changed published package structure.
  Changes made to accommodate new package `dev.forkhandles.result4k` instead of `com.natpryce`. To fix, simply
  find/replace the package names - everything else is identical.
- **http4k-serverless-lambda** : Work around various inconsistencies between the APIGateway V1 and V2.
- **http4k-core** : Lenses can now be restricted to inject/extract types. This has an effect on BodyLenses which can be
  tied to Request/Response.

### v3.264.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-serverless-lambda** : Support for ApiGateway V1 & v2 and AppLoadBalancer requests. Just extend the correct
  class. Converted functions to use the official AWS `RequestHandler` interfaces (which means that you can refer to just
  the name of the class when deploying lambda instead of `handle()`)

### v3.263.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-cloudnative** : Add support for loading config files and YAML files into Environments.

### v3.262.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.4.10
- **http4k-*** : Take advantage of Kotlin Functional Interfaces, including for Filter. Breaking change to creation of
  Filters **from Java code only** as they can just be lambdas
  eg. `Filter filter = next -> req -> next.invoke(request.header("foo", "bar"));`
- **http4k-testing-kotest - Possible Break**: DUE TO KOTLIN 1.4.10. Remove a `haveBody` matcher which
  uses `Matcher<JsonNode>` directly, because of a bug in Kotest:
  https://github.com/kotest/kotest/issues/1727
- **http4k-format-jackson - Possible Break**: DUE TO KOTLIN 1.4.10. Inline classes do not deserialise properly.
  See: https://github.com/FasterXML/jackson-module-kotlin/issues/356

### v3.261.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*** : Remove some example code which was mistakenly added to some main src dirs. No impact on anything other
  than JAR size.
- **http4k-aws*** : Add pluggable Amazon SDK client, allowing you to plug an HttpHandler into the Amazon SDK.

### v3.260.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*, Unlikely break** : Added some nicer naming and examples for when people are calling http4k via Java code.
- **http4k-core** : Fixed SunHttp server backend not setting content length, and hence responses are always chunked.

### v3.259.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-netty** : Fix #141 Http4k-netty performs really badly on all benchmarks. Massive H/T adam-arold!
- **http4k-server-ratpack** : Tweak to SO_BACKLOG size (1000).

### v3.258.0

- **http4k-testing-kotest** : [New module] A set of matchers for use with the `kotest` library. H/T @nlochschmidt for
  the
  PR.
- **http4k-*** : Upgrade some dependency versions.

### v3.257.0

- **http4k-serverless-\*** : Making the Serverless APIs consistent between flavours by ensuring that all Serverless
  functions act by class extension and not reflection based approach. Deprecated old approach. Hopefully this is
  simpler.. :)

### v3.256.1

- **http4k-core** : Fix #470. Path.of cannot decode path parameter values containing %/

### v3.256.0

- **http4k-security-oauth** : Add ability to handle form encoded responses in OAuth responses.

### v3.255.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*, Breaking (if you're not using it right!)** : - Fixed up Maven dependencies so that they are not exporting
  compileOnly libraries into POMs.
- **http4k-security-oauth** : Remove "user" from default list of GitHub scopes as it gives you write access to the
  profile. New default is empty (just public data).
- **http4k-core** : Improve defaults of SunHttp server. H/T @nlochschmidt for the PR.
- **http4k-contract** : Add description to OpenApi schema fields using Jackson annotations. H/T @env0der for the PR.

### v3.254.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Added `hostDemux()` routing for when you want to select an `HttpHandler` based on the Host header.

### v3.253.0

- **http4k-core** : Replaced implementation of `JavaHttpClient` with one from Java standard library. Should you not yet
  have access to the Java 11 SDK, we renamed the old implementation to `Java8HttpClient`. Note that some headers that
  are added by default by the old Java8 implementation will no longer be added.
- **http4k-core, Breaking** : Change `Body.binary()` lens to use an InputStream instead of a raw `Body`. To fix, just
  provide the InputStream by calling `Body.stream()` or similar.
- **http4k-client-websocket, Unlikely break** : Allow API users to pass in their own `Draft` object for custom
  protocols. If broken, simple fix is to just use named arguments in the construction call to the client.
- **http4k-*** : Upgrade some dependency versions.

### v3.252.0

- **http4k-server-apache, http4k-client-apache, http4k-client-apache-async, Breaking** : Updated to Apache HTTP 5.X.X.
  H/T to @jshiell. Note that the underlying Apache APIs have changed in the v5 release. For the clients, this should
  only break if you have customised the underlying HTTP `CloseableHttpClient` that is passed to the constructor of the
  http4k client. If you have, we have you covered with....
- **http4k-server-apache4, http4k-client-apache4, http4k-client-apache4-async** : New modules to maintain previous
  integration with Apache HTTP 4.X.X. Intended to reduce the impact on projects that are not ready to move to v5 yet. In
  these compatibility modules, renamed `ApacheClient` -> `Apache4Client` and `ApacheAsyncClient`
  to `Apache4AsyncClient` - which is the only change that should be required in end user code.
- **http4k-serverless-openwhisk** : Fixes to support binary content types and overcome issues with the request/response
  format of the OW Java runtime.
- **http4k-core** : Added some Filters for base64 encoding and decoding responses.
- **http4k-*** : Upgrade some dependency versions.

### v3.251.0

- **http4k-core** : Added support for multiple "cookie" headers. H/T @jshiell
- **http4k-serverless-openwhisk** : New serverless module!
- **http4k-serverless-*, Breaking** : - Repackage some functions to `org.http4k.serverless` package. Just change the
  package names to fix.

### v3.250.0

- **http4k-core** : Add `Request.source` to provide extra information about the request origin (address/port/scheme).
  H/T @kam1sh and @jshiell for the contributions.
- **http4k-security-oauth** : Add OAuth provider configuration for Facebook. H/T @knyttl for the PR.
- **http4k-server-netty** : Implement KeepAlive. H/T @carbotaniuman for the PR.
- **http4k-bom** : New Bill-Of-Materials module!
- **http4k-*** : Upgrade some dependency versions.

### v3.249.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-server-netty** : Add support for response streaming. H/T @carbotaniuman for the PR.
- **http4k-serverless-gcf** : New serverless module! H/T @ssijak for the PR.

### v3.248.0

- **http4k-server-ratpack** : New backend module!
- **http4k-format-jackson-yaml** : [New module]
- **http4k-*** : Upgrade some dependency versions.
- **http4k-cloudnative** : - Fix #418 - Fix separator propagation when adding values to an existing MapEnvironment. H/T
  @jshiell
- **http4k-contract** : - Add support for securing the API description endpoint. H/T @goodhoko for the PR.
- **http4k-client-websocket** : Added auto-reconnection support on blocking WsClient. H/T @alphaho for the PR.
- **http4k-format-\*** : Rename/deprecate `asXYZString(Any)` -> `asFormatString(Any)` in all modules

### v3.247.0

- **http4k-server-ktornetty** : New backend module! H/T @albertlatacz for the contribution!
- **http4k-*** : Upgrade some dependency versions.
- **http4k-security-oauth** : Fix #414 BasicAuth server filter to not throw an exception on invalid base64 input. H/T
  @Sebruck for the fix.

### v3.246.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-template-pebble** : Fix #411 - Non-root pebble templates when using CachingClasspath from a compiled JAR. H/T
  @alyphen

### v3.245.1

- **http4k-server-ktorcio** : Fix #410 - KtorCIO does not stop properly.

### v3.245.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : Factored out `Http4kServletAdapter` to allow usage of the Servlet API outside of creating a Servlet
  instance.
- **http4k-*, Breaking (prevent API abuse)** : Restricted generic `with()` method actual http4k types. Usage outside our
  API should not use this method.
- **http4k-contract** : Fix #404 - Rework of some `FieldRetrieval` classes to remove duplication and to support
  PropertyNamingStrategies set at the global level

### v3.244.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-*, Breaking (if you're not using it right!)** : Fix #397 - Fixed up Maven dependencies so that they are not
  bringing in runtime libraries.
- **http4k-core** : - Add enum StringBiDiMapping #395 - H/T @goodhoko

### v3.243.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to `1.3.72`.
- **http4k-security-oauth** : A strategy can now be passed into `AuthRequestWithRequestAuthRequestExtractor` to
  determine how to combine `AuthRequest` and `RequestObject` H/T @tom

### v3.242.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-testing-servirtium** : Improve error diagnostics. H/T @vchekan for the PR.
- **http4k-*, Unlikely Break** : Change `Router` to return `RouterMatch` instead of nullable `HttpHandler`. This allows
  us to support `METHOD_NOT_ALLOWED` (405) if we match a path but not a verb instead of just `NOT_FOUND` (404). This
  should break custom ro H/T @jshiell for the PR.

### v3.241.0

- **http4k-security-oauth, Breaking** : `client_id` along with the corresponding `TokenRequest` is passed into access
  and refresh token generators so additional validation can take place H/T @tom

### v3.240.0

- **http4k-*** : Upgrade Kotlin to `1.3.71`.
- **http4k-testing-servirtium** : Switch OkHttp client for Apache.
- **http4k-server-jetty** : Made some classes non-internal so they can be easily reused for custom `ServerConfig`
  implementations.

### v3.239.0

- **http4k-client-websocket, Breaking** : Added extra onError handler when creating a non-blocking websocket.
- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.3.70.

### v3.238.0

- **http4k-security-oauth** : Early work on supporting refresh tokens. H/T @tom

### v3.237.0

- **http4k-core** : Fix #377. `Added replaceHeaders()` method. Thanks to @bastman for the idea.
- **http4k-contract** : Fix nullability of references in OpenApi3

### v3.236.0

- **http4k-testing-servirtium** : Don't pass recording handler into non-test methods as a resolved parameter.

### v3.235.0

- **http4k-testing-chaos, Break/Rename** : ChaosEngine is now exposed when configuring API. Renamed `withChaosEngine()`
  to `withChaosApi()`, replaced `toggle()` and `update()` with `enable()/disable()`

### v3.234.0

- **http4k-testing-chaos, Break** : Tweaked API make it simpler to use the `ChaosEngine` via programmatically (as
  opposed to REST).
- **http4k-testing-servirtium, Tiny break** : Tweaks to `InteractionOptions` to make working with Servirtium tests a bit
  nicer.

### v3.233.0

- **http4k-testing-servirtium** : Upgrade ServirtiumServer to use OkHttp instead of JavaHttpClient (due to streaming
  restrictions on MiTM).
- **http4k-testing-servirtium, Break** : Rename `Github` to `GitHub`.

### v3.232.0

- **http4k-format-kotlinx-serialization** : New JSON module! H/T @joscha-alisch for the PR. :)
- **http4k-testing-servirtium** : Work around Kotlin @JvmOverloads problem in ServirtiumServer.
- **http4k-*** : Upgrade some dependency versions.

### v3.231.0

- **http4k-testing-servirtium** : Making API a bit more Java-compatible friendly. Ability to vary the Server
  implementation.
- **http4k-server-jetty** : Fix #362 - Websocket disconnect early causes lateinit reference race condition. H/T @fintara
  for the report/fix.

### v3.230.0

- **http4k-aws** : Improved efficiency of building AWS credentials (replace String.format).
- **http4k-testing-servirtium** : Making API a bit more Java-compatible friendly.
- **http4k-*** : Upgrade some dependency versions.

### v3.229.0

- **http4k-security-oauth** : Allowing for custom authenticate methods when fetching access tokens H/T @tom

### v3.228.0

- **http4k-testing-servirtium, Breaking** : API is still in beta, so moving to a more composed approach which will
  increase reuse and allow for running Servirtium infra without a dependency on http4k or Junit. Added loading from
  GitHub. :)
- **http4k-security-oauth, Breaking** : Audience on request object is now a list to support multiple audiences. H/T @tom
- **http4k-security-oauth** : Nonce is now also passed through on RequestJwts, so it can be added to request jwts. H/T
  @tom

### v3.227.0

- **http4k-core** : Implmement #340. Support SameSite cookies. H/T @danielwellman for the contribution.
- **http4k-format-jackson** : Made `JacksonJsonPropertyAnnotated` Kotlin 1.4 safe (call to superclass might return
  null). H/T @pyos for spotting this.

### v3.226.0

- **http4k-testing-servirtium** : Moved Servirtium code to new module - was previously [http4k-incubator].

### v3.225.0

- **http4k-incubator** : Rewrote Servirtium code to support manipulations.

### v3.224.0

- **http4k-security-oauth** : Fix issue where `AuthRequestWithRequestAuthRequestExtractor` doesn't take into account
  scopes not being nullable correctly. H/T @tom

### v3.223.0

- **http4k-security-oauth** : Adding `expiry` to `RequestObject`. H/T @tom
- **http4k-security-oauth** : Fixing issue where unknown fields cause extracting `RequestObject` from a jwt, fails due
  to unknown fields. H/T @tom

### v3.222.0

- **http4k-security-oauth, Breaking** : Error responses in the authorise endpoint now take into account values from
  the `request` parameter, this will require a validator for that jwt be implemented. H/T @tom
- **http4k-security-oauth, Breaking** : State is now its own type, and not just a string, so it can be validated. H/T
  @tom
- **http4k-security-oauth, Breaking** : `redirectUri` on `AuthRequest` is now nullable as it might come on a request
  jwt, this is validated to be always be present downstream. H/T @tom
- **http4k-security-oauth** : Allow parsing of request jwt. H/T @tom
- **http4k-security-oauth** : Adding `RequestObject` to `AuthRequest`. H/T @tom
- **http4k-security-oauth** : Adding `AuthRequestWithRequestAuthRequestExtractor` that will extract the request from the
  jwt, assuming the validator is implemented which can be used instead of just using `AuthRequestFromQueryParameters` if
  support for parsing a request jwt is required. H/T @tom

### v3.221.0

- **http4k-*, Unlikely break from Java only** : Make all custom http4k exceptions extend RuntimeException. This helps
  with Java compatibility so things like LensFailure inside Java Lambdas don't require catching (as they are
  caught/dealt with by other bits of http4k automatically)

### v3.220.0

- **http4k-moshi, Behaviour break** : Fix #353 Don't fail by default on unknown properties. This is the expected default
  behaviour for all JSON implementations. H/T cnusp for the report.

### v3.219.0

- **http4k-incubator** : Next iteration of Servirtium JUnit extensions. Improved API to support multiple storage
  engines.

### v3.218.0

- **http4k-incubator** : Next iteration of Servirtium JUnit extensions. Correct indexing of interactions.
- **http4k-security-oauth** : Authorisation rendering will now taking into account 'response_mode' of either query or
  fragment in responses and no longer just use the default fo the 'response_type'. H/T @tom
- **http4k-security-oauth, Breaking** : Error responses in the authorise endpoint will actually redirect back to '
  redirect_uri' assuming the validator correctly validates both the 'client_id' and 'redirect_uri' to be valid. H/T @tom

### v3.217.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-incubator** : Next iteration of Servirtium JUnit extensions. Only check content which is in the contract when
  replaying.

### v3.216.0

- **http4k-core, Breaking** : Removed clashing Events `then()` from deprecated (meaning it cannot be used as there is
  also another `then()` in that package). Use the one in `org.http4k.events` instead.
- **http4k-security-oauth** : Adding nonce to AuthorizationCodeDetails H/T @tom

### v3.215.0

- **http4k-core** : GZip client filters now send correct accept-encoding header. @jshiell
- **http4k-core** : New AcceptGZip client filter allows handling of remote GZip without compressing client requests.
  @jshiell

### v3.214.0

- **http4k-core** : Fix #344 H/T Streaming GZip encoder loses data. @jshiell

### v3.213.0

- **http4k-security-oauth** : Fixing wrong AuthRequestExtractor passed to AuthRequestTrackingFilter. H/T @tom

### v3.212.0

- **http4k-security-oauth** : allowing additional properties to be stored on auth request, if using additional
  extractors H/T @tom

### v3.211.0

- **http4k-core** : Fixes for #338 - Gzip filters send content-encoding of gzip even when body is empty. H/T @jshiell
- **http4k-security-oauth, Break** : OIDC callback urls using the ResponseType 'code id_token' will now have the
  parameters returned as a fragment not a query as per 3.3.2.5 of the OpenID Connect Core 1.0 spec H/T @tom
- **http4k-security-oauth, Break** : Initial support of nonce in OIDC requests H/T @tom

### v3.210.0

- **http4k-core** : Support for GZipping response streams. H/T @jshiell
- **http4k-security-oauth** : Adding expires_in to token endpoint response. H/T @tom

### v3.209.0

- **http4k-*** : Added `Status` to auto-marshalling JSON mappings.
- **http4k-security-oauth** : Adding token_type to token endpoint response, and strip out nulls in response. H/T @tom

### v3.208.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-core** : PR #333. Copy zipkin traces across threads. H/T @jshiell for the PR.
- **http4k-testing-approval** : Close Readers when reading from them.
- **http4k-incubator** : Next iteration of Servirtium JUnit extensions for recording and replaying.

### v3.207.0

- **http4k-*** : Upgrade some dependency versions
- **http4k-incubator** : Added first cut of Servirtium classes for recording and replaying traffic. Needs validating in
  the wild
- **http4k-format-jackson** : Fix #320. http4k-format-jackson incompatible with jackson-module-kotlin 2.10.1

### v3.206.0

- **http4k-*** : Upgrade some dependency versions.
- **http4k-contract** : Fix #323. Doc generation does not work with multipart lenses.
- **http4k-format-jackson** : Fix #313. Jackson serialization is not working properly with polymorphic types stored in a
  collection. H/T @alphaho for the PR :)
- **http4k-core, Break** : Renamed `value` on `ParamMeta` to `description`.

### v3.205.0

- **http4k-*** : Upgrade some dependency versions, including Kotlin to 1.3.61
- **http4k-security-oauth** : allowing setting scopes on AccessToken creation so they are set on the response. H/T @tom

### v3.204.0

- **http4k-core, http4k-aws** : - increase efficiency of Hex implementation for trace ids and HMAC. H/T @time4tea
- **http4k-cloudnative** : Reimplemented Environment to be more efficient. H/T @time4tea for noticing this.

### v3.203.0

- **http4k-security-oauth** : On generating tokens allowing for the client id to be based on the result of validation
  rather than just the form parameters of the request. To support client assertions. H/T @tom

### v3.202.0

- **http4k-security-oauth** : Adding new errors to support issues with client assertions. H/T @tom

### v3.201.0

- **http4k-security-oauth** : Allowing a scope to be set on AccessToken. Allowing for more low level validation of
  Authorise and Token Requests, by implementing `org.http4k.security.oauth.server.AuthoriseRequestValidator`
  and `org.http4k.security.oauth.server.accesstoken.AccessTokenRequestAuthentication` respectively. H/T @tom

### v3.200.0

- **http4k-contract** : Support multiple request bodies in OpenApi v3

### v3.199.1

- **http4k-format-jackson** : Fix #313 Part 2 - Revert default behaviour for collections of polymorphic types, but is
  now overridable by using `autoBody()` instead of `auto()`. Reopened #313.

### v3.199.0

- **http4k-format-jackson, Breaking** : Fix #313 - ConfigurableJackson.autoBody implementation would not work with
  collections of polymorphic types. This fix has the effect of blowing up auto-json behaviour when classes are defined
  inside functions (causing nasty `java.lang.reflect.GenericSignatureFormatError: Signature Parse error` exceptions). To
  remedy, just move inlined classes outside of the functions that they are defined in. H/T @alphaho for the PR.
- **http4k-*** : Update some dependency versions

### v3.198.0

- **http4k-core, Breaking** : Reworking of ContentType to support multiple directives. `directive` field is
  now `directives`, so just add the extra 's' to fix :)
- **http4k-security-oauth** : Moar options on `OAuthProviderConfig`. H/T @tom

### v3.197.0

- **http4k-*** : Update some dependency versions, including Kotlin to `1.3.60`.
- **http4k-core** : Make Query value optional when setting on a `Request`.
- **http4k-core, Breaking** : Fix #316. Optional Query lens handling is more accurate. See issue for details of change
  in behaviour.

### v3.196.0

- **http4k-*** : Update some dependency versions.
- **http4k-format-jackson, http4k-format-gson** : Add support for auto marshalling `Throwable` in a sensible way.
- **http4k-cloudnative** : Renamed badly named `UpstreamRequestFailed` to `RemoteRequestFailed`. Improved error
  handling.

### v3.195.1

- **http4k-cloudnative** : Fix adding value to overridden environment when using `set()`. H/T @jippeholwerda for the PR

### v3.195.0

- **http4k-security-oauth** : Tweak to handle Content-Type comparisons (with and without directive). H/T @jippeholwerda
  for the PR
- **http4k-multipart] - [Breaking** : Added support for setting custom headers in Multipart form fields and files. This
  has removed the `String` as the default field type (it is now `MultipartFormField`. Calls to create lenses
  using `MultipartFormField` will now require `MultipartFormField.string()` instead.

### v3.194.0

- **http4k-contract** : Useful tweaks to the contracts API

### v3.193.1

[http4k-cloudnative] Fix #304 - map `get()` does not respect fallback values in overridden environment.

### v3.193.0

- **http4k-contract** : Marking endpoints as deprecated in OpenApi3

### v3.192.0

- **http4k-template-jade4j** : [New module] H/T @RichyHBM for the contribution! :)

### v3.191.0

- **http4k-contract** : Better support for overriding of raw map definition id in JSON schema generation

### v3.190.0

- **http4k-core** : Added method to (immutably) modify status on `Response`. H/T @brandon-atkinson for the suggestion
- **http4k-core** : Added composite object support to lens system, allowing creation of simple lenses which draw from
  several different values (of the same location only - e.g Query/EnvironmentKey)
- **http4k-contract** : Support for overriding the entity definition id in JSON schema generation
- **http4k-*** : Update some dependency versions.

### v3.189.0

- **http4k-server-netty** : Fix reported port in `Netty`. H/T @fantayeneh for the PR :)
- **http4k-security-oauth** : Add `validateScopes()` to `ClientValidator`. H/T @tom

### v3.188.0

- **http4k-contract** : Support multiple-response models in OpenApi2 and 3. Note that this currently is unsupported in
  the OpenApi UI due to a bug (which doesn't display the schema for the response correctly). However, the JSON schema is
  generated correctly in these cases.
- **http4k-*** : Update some dependency versions.

### v3.187.0

- **http4k-*** : Update some dependency versions, and changes to various APIs involved (Jackson and Resilience4J)
- **http4k-core** : - Add YearMonth support to standard JSON mappings
- **http4k-format-jackson, http4k-format-gson, Possible break** : - Moved reified `NODE.asA()` method
  from `JsonLibAutoMarshallingJson` down onto the instances of the `Json` (`ConfigurableJackson`/`ConfigurableGson`).
  This is so that we can handle generified classes such as lists and maps correctly. (As per the problems fixed in
  3.181.0)

### v3.186.0

- **http4k-core** : - Rollback a couple of places which were using Java9+ APIs (for no good reason).

### v3.185.0

- **http4k-contract** : Improvements to rendering enums as their own objects in JSON Schema.

### v3.184.0

- **http4k-contract** : Add `Cookies` options to contract DSL

### v3.183.0

- **http4k-serverless-lambda** : Add ability to access Lambda context. H/T @ivoanjo for the PR.
- **http4k-contract** : Fix rendering of OrSecurity when there are more than 2 parts.

### v3.182.0

- **http4k-core** : Rename `EventsFilter` to `EventFilter` because sanity.
- **http4k-format-jackson, http4k-format-gson** : Reintroduce `autoBody()` method

### v3.181.0

- **http4k-core** : Added base events implementations for StructuredLogging.
- **http4k-core, Repackage** : Events classes are now in `org.http4k.events`.
- **http4k-core, Breaking** : `EventCategory` is no longer a field of `Event`. To fix, just remove `override` from
  your `Event` classes.
- **http4k-format-jackson, http4k-format-gson** : Fixed problem when attempting to deserialise generic Lists.

### v3.180.0

- **http4k-*** : Update various dependencies.
- **http4k-testing-hamcrest** : Improve messages of Hamkrest matchers. H/T @albertlatacz
- **http4k-cloudnative** : Fix #291 - Readiness check result when there are > 2 checks may not report the correct
  result. H/T @alfi
- **http4k-security-oauth, Possibly breaking** : Making client_secret optional in AuthorizationCodeAccessTokenRequest to
  support non client_secret flows. H/T @tom

### v3.179.1

- **http4k-client-okhttp** : Include status description in Response object.

### v3.179.0

- **http4k-contract** : Added `OpenApiExtension` interface, which allows the definition of extensions that will modify
  the OpenApi specification JSON. H/T @rgladwell for the inspiration.
- **http4k-contract** : Support composite security models using `or()` and `and()`. Once again, H/T @rgladwell :)

### v3.178.0

- **http4k-security-oauth, Possibly breaking** : Request is passed as a parameter to the ClientValidator. Just pass it
  in! :)  H/T @tom
- **http4k-contract, Behaviour change** : When specified, individual route security now replaces global security (this
  is as the security model in the OpenApi spec is specified) as opposed to both being applied.

### v3.177.0

- **http4k-security-oauth, Possibly breaking** : More support for OIDC, adding state to AuthorizationCodeDetails, and
  passing it into createForAccessToken on IdTokens. H/T @tom

### v3.176.0

- **http4k-security-oauth** : More support for OIDC. H/T @tom

### v3.175.0

- **http4k-*** : Update various dependencies, including Kotlin to 1.3.50.
- **http4k-security-oauth** : Some support for OIDC. H/T @tom

### v3.174.0

- **http4k-*** : Update various dependencies, including Jackson for a CVE.

### v3.173.0

- **http4k-core** : Fix #273 - parentSpanId trace incorrectly populated when no previous traces
- **http4k-contract, Unlikely Break** : Remodelled how Security is rendered, so it's possible that this may break
  slightly for customer implementations
- **http4k-contract** : Added support for Implicit OAuth flow, with suport for custom `googleCloudEndpoints` Security.
  H/T @rgladwell

### v3.172.0

- **http4k-core** : Added uni-directional serialization/deserialization options to JSON lib auto-conversion
  configuration.

### v3.171.0

- **http4k-core, Break (mitigation)** : Replaced default resource loader location for `singlePageApp()` to `/public`
  instead of root - this is for safety of NOT serving the root of the classpath by default.

### v3.170.0

- **http4k-core** : Add a warning when `static()` is used with no package path, thus exposing the contents of the
  classpath remotely.

### v3.169.0

- **http4k-*** : Update various dependencies.

### v3.168.0

- **http4k-contract** : Collect LensFailure causes into a single place when validating.

### v3.167.0

- **http4k-contract, Possibly Break** : Open out `ErrorResponseRenderer` interface to take LensFailure instead of the
  individual failures when rendering `badResponse()`. To fix, simply wrap the list of failures into a LensFailure.

### v3.166.1

- **http4k-core** : Tweak `singlePageApp()` routing handler, to correctly apply filters when fallback page is used.

### v3.166.0

- **http4k-core** : Added `singlePageApp()` routing handler, which matches both static content or falls back to the root
  path index file

### v3.165.0

- **http4k-contract** : Fix invalid OpenApi2 when root and base path match. H/T @rgladwell
- **http4k-contract** : `ContractRoute` is now an `HttpHandler`, so no need to wrap contract routes in a `contract {}`
  to test them. H/T @rgladwell for the inspiration.
- **http4k-contract** : Support Host/baseUri values in OpenApi2. H/T @rgladwell
- **http4k-contract** : Optionally add description route to route list H/T @rgladwell

### v3.164.0

- **http4k-*** : Update various dependencies, including Kotlin to 1.3.41.
- **http4k-testing-approval** : Upgrade of HTML library from above may have an effect on output of HTML approval tests.
- **http4k-contract** : Support for more Jackson annotations in JSON Schema rendering. H/T @tom for the PR contributing
  this.

### v3.163.0

- **http4k-testing-chaos** : Add detail to Chaos OpenApi interface.

### v3.162.0

- **http4k-testing-chaos** : Add detail to Chaos OpenApi interface.

### v3.161.0

- **http4k-cloudnative** : Added Forbidden request exception to HandleUpstreamRequestFailed.

### v3.160.1

- **http4k-testing-chaos** : Countdown chaos trigger fixed.

### v3.160.0

- **http4k-testing-chaos** : Slight fix to avoid consuming stream body when setting chaos.

### v3.159.0

- **http4k-*** : Update various dependencies.
- **http4k-client-okhttp** : Updated `OkHttp` to v4.0.0 (Kotlin edition).
- **http4k-contract** : Tweak to JSON Schema rendering to handle recursive objects better.

### v3.158.1

- **http4k-server-netty** : Fix #260 - cannot set multiple response headers with same name
- **http4k-server-undertow** : Fix #260 - cannot set multiple response headers with same name

### v3.158.0

- **http4k-contract** : POSSIBLE BEHAVIOUR CHANGE DUE TO BUG: Fix #259 - Contract blocks do not produce 400s if an
  external CatchAll is provided. This may have an effect on how errors are generated (a 400 is produced instead of the
  previous 500 from the CatchAll).

### v3.157.1

- **http4k-security-oauth** : Fix broken deprecation annotation.

### v3.157.0

- **http4k-security-oauth** : Default to JSON format response in Access Token response
- **http4k-security-oauth** : Renamed a couple of classes (AccessTokenContainer -> AccessToken), and removed `isValid`
  method from `AuthorizationCodes` because it doesn't make sense for this to be on the OAuthServer.

### v3.156.0

- **http4k-*** : Update Kotlin to 1.3.40
- **http4k-contract** : Support OAuthSecurity renderer.

### v3.155.2

- **http4k-*** : Update various dependencies.
- **http4k-*** : Dokka improvements. Does not mitigate #196 as we run the main build on OpenJdk11. H/T @ivoanjo

### v3.155.1

- DO NOT USE - broken

### v3.155.0

- DO NOT USE - broken

### v3.154.1

- **http4k-multipart** : Made the multipart header parser case-insensitive. H/T @tenniscp25

### v3.154.0

- **http4k-contract** : Add `SchemaModelNamer` to allow for custom JSON Schema model names.

### v3.153.0

- **http4k-contract** : OperationIds are generated without illegal characters `{}`.

### v3.152.0

- **http4k-contract** : Support non-string keys for "text convertible" values in maps for Auto-schema generation.

### v3.151.0

- **http4k-contract** : Fixed Auto-schema generation to detect and remove duplicate items from list schemas.

### v3.150.0

- **http4k-security-oauth** : Make authentication mechanism for grant types configurable.

### v3.149.0

- **http4k-security-oauth** : Initial support for `client_credentials` grant type.

### v3.148.0

- **http4k-contract** : Jackson property searching in OpenApi3 now searches superclasses.

### v3.147.0

- **http4k-contract** : Support custom `JsonProperty` annotation for OpenAPi3 generation
- **http4k-cloudnative** : New exception type for unuathorised. H/T @tom

### v3.146.0

- **http4k-contract** : Fix #228 - Support Map-based fields in OpenApi 3 Auto-schema generation
  as `additionalProperties`. H/T @noahbetzen-wk for the idea.

### v3.145.0

- **http4k-contract** : Reimplement Auto-schema generation using reflection. Added test cases to use
  the OpenApi generator to create valid code-based OpenApi clients using the OpenApi generator.
- **http4k-format-jackson** : Removed reflective JSON schema creator, since it was not actually OA3 compliant.

### v3.144.0

- **http4k-*** : Update various dependencies.
- **http4k-contract** : Improvements to better adhere to OA3 spec.
- **http4k-security-oauth** : Allow injecting OpenID's `request` parameter into the authorization request.
- **http4k-security-oauth** : Expose request to AuthRequestTracking.

### v3.143.1

- **http4k-core** : Replace RequestContexts with reference to Store<RequestContext>. H/T @amcghie
- **http4k-contract** : Added some missing deprecations.
- **http4k-contract** : Fix #243 - Nulls not allowed in OpenApi V3 JSON models.

### v3.143.0

- **http4k-contract** : Fix #239 - OpenApi v3 schemas for raw lists blow up when rendering.
- **http4k-*** : Update various dependencies.

### v3.142.0

- **http4k-contract** : Both OpenApi v2 and v3 are now supported, including automatic schema generation. Some classes
  for
  OpenApi2 have moved to a new package - Deprecations should provide most alternatives. See module docs for details. For
  OpenApi v3, optionally include `http4k-format-jackson` to get JSON schema models based on JVM objects.
- **http4k-format-jackson** : Added reflective JSON schema creator, to be used for generating named models from JVM
  objects.

### v3.141.0

- **http4k-core** : - Fix #233 - MemoryBody blows up with "java.nio.ReadOnlyBufferException"
- **http4k-core** : - Tighten up security on Basic and Bearer auth server filters. H/T @andymoody
- **http4k-security-oauth** : - Add filter to check bearer token is valid access token. H/T @andymoody

### v3.140.0

- **http4k-*** : Update dependencies (including Kotlin bump to 1.3.31)
- **http4k-security-oauth** : Handle user rejecting/failing authentication. H/T @andymoody

### v3.139.0

- **http4k-security-oauth** : Allow access token generation to explicitly reject an authorization code already used. H/T
  @andymoody

### v3.138.1

- **http4k-security-oauth** : Amend error responses from access token generation. H/T @andymoody

### v3.138.0

- **http4k-contracts** : Tweaks to Security model for `http4k-contracts`. (Renamed) `ApiKeySecurity` is now a proper
  class, and added `BasicAuthSecurity`. You can now also override the security model on a per-route basis.
- **http4k-contract** : Added ability to set the `Security` on each individual contract route. This overrides
  any `Security`
  set on a contract-level basis.

### v3.137.1

- **http4k-serverless** : Allow invocation of serverless functions locally. H/T @Charlyzzz
- **http4k-core** : Fix #226 - ResourceLoadingHandler not close stream

### v3.137.0

- **http4k-security-oauth** : Rename AuthRequestPersistence to AuthRequestTracking

### v3.136.0

- **http4k-security-oauth** : Allow the http request to be referenced when generating OAuth authorization codes. H/T
  @andymoody

### v3.135.0

- **http4k-core** : Change `mime.types` location so it doesn't conflic with other libraries. H/T @benusher and @dgliosca
- **http4k-testing-chaos** : Added `SnipRequestBody` behaviour.
- **http4k-core** : (Small) Breaking Fixed location of some extension files to be relevant to the particular package
  that they are referencing. This will require reimporting the new location into your source if you were using the
  imports.

### v3.134.0

- **http4k-testing-approval** : Made content-type aware approval tests check the content type after the content. This is
  friendlier for failing tests, as
  it is more important that the content is correct than the content-type (and often errors don't have content type set
  so you
  get an erroneous error message which masks the fact that the content was wrong).

### v3.133.0

- **http4k-cloudnative** : `HandleUpstreamRequestFailed` client filter now takes a predicate `(Response) -> Boolean`
  instead of a boolean. This allows for more fine grained custom control of which Responses are acceptable.
- **http4k-*** : Upgrade deps, including Kotlin to `1.3.30`.
- **http4k-contract** : Fix #221 - Contract path fixed segments cannot contain slash characters.

### v3.132.0

- **http4k-format-jackson** : Convert `Jackson` to use `readValue` instead of `convertValue`. This fixes some problems
  with type conversions.

### v3.131.0

- **http4k-core** : (Possible) Break: Made lense implementations `Query, Header etc` clear previous values by default
  instead of
  appending. This leads to a more consistent behaviour. In order to be able to set multiple values on an object
  using a lense, use the `multi` form instead - eg. `Header.required("foo")` -> `Header.multi.required("foo")`. We
  envisage the impact of this change is limited as it's only Queries that generally can have multiple possible
  values, and in the vast majority of cases a replace rather than append is expected.

### v3.130.0

- **http4k-contract** : Generify contract handling code to allow for custom `HttpMessageMeta<XYZ>`

### v3.129.0

- (Slight) Break: Collapsed `UpstreamRequestFailed` exceptions to contain the status, and thus removing non-special
  cases like `BadRequest` and `BadGateway`. This makes them much easier to use in practice as users have access
  to the the status. To migrate, simply replace previous classes with `UpstreamRequestFailed(Status.XYZ, message)`.
- **http4k-contract** : Open up `ContractRoute` API to facilitate extension when defining a custom `ContractRenderer`.
- **http4k-*** : Upgrade deps.

### v3.128.0

- **http4k-core** : Added base64 to the supported mappings for Query/Headers etc...
- **http4k-testing-approval** : Approver does not write actual output if there is none to write and there is no approved
  content

### v3.127.0

- **http4k-testing-approval** : Improved `Approver` interface to more closely match the traditional
  `assert<XYZ>` approach - this results in a more discoverable/obvious API.
- **http4k-testing-hamkrest** : Added ability to create a Hamkrest matcher directly from the `Approver` instance to be
  combined
  with other relevant matchers.

### v3.126.0

- **http4k-testing-approval** : Add support for XML and HTML approval tests.

### v3.125.0

- Added `http4k-testing-approval` module, which is compatible with JUnit5 tests and integrates with
  the [OkeyDoke](https://github.com/dmcg/okey-doke) approval testing files and IntelliJ plugin. H/T to
  @jshiell for the inspiration Gist containing the base Junit5 Extension.

### v3.124.0

- **http4k-security-oauth** : Make authentication response available when creating AuthorizationCode.

### v3.123.0

- **http4k-security-oauth** : Introduce OAuthServer to `http4k-security-oauth` to assist in the creation of
  authorization servers.

### v3.122.0

- Generified `GenerateXmlDataClasses` filter, and added default implementations for
  `http4k-format-jackson-xml` and `http4k-format-xml` modules.
- (Rename) Break: `GenerateXmlDataClasses` filter in `http4k-format-xml` is now `GsonGenerateXmlDataClasses`
- Removed superfluous `CatchLensFailure` filter from `http4k-contracts` module. This is not required
  as lens failures are already handled by the main contract handler.

### v3.121.0

- Moved Jackson XML support to new module `http4k-format-jackson-xml`. Note that this is for
  auto-marshalling of data-classes only and does not expose an XML DOM model.

### v3.120.0

- Deprecated `Body.view()` lens construction in favour of a `Body.viewModel()` call which removes the
  implicitly called `toLens()`. This allows further mapping from one `ViewModel` type to another,
  and brings the view lens construction into line with the rest of the extension functions on `Body`.
- Add auto-marshalling XML support to `http4k-format-jackson` module.
- Upgrade deps.

### v3.119.0

- Add `UpstreamRequestFailed` exceptions and `HandleUpstreamRequestFailed` filters to
  `http4k-cloudnative`. These allow apps to neatly deal with upstream failure in a sensible way.

### v3.118.0

- Tweak `contract()` DSL to add remaining options for configuration.

### v3.117.0

- Renamed `ChaosControls` (deprecated) to `ChaosEngine`.

### v3.116.0

- Added new templating module `http4k-templates-freemarker`. H/T @amcghie for the PR implementing this
- `http4k-contract` has a new DSL for construction of the contract which replaces the old one (now
  deprecated). This is consistent with the `meta` DSL used to construct individual contract routes
  and avoids repetition of the old API. We attempted to implement the standard replace-with deprecation, but IntelliJ
  didn't like it (too complex maybe), so we've hard coded the warning instead which code which should work.
- Added `PreFlightExtraction` to contract module, which adds the ability to disable body-checking for contract routes.
  This will allow refining of routes or entire contracts to be more efficient.
- Upgrade deps.

### v3.115.1

- Fix #217 - Cannot override the definitionId of a top-level array in OpenAPI
- Upgrade deps

### v3.115.0

- Chaos now do not blat `x-uri-template` when used with a `RoutingHttpHandler`
- Simplified usage of `Once` chaos trigger.
- (Slight break) Consistentified (!) construction of Chaos Behaviours, Stages and Triggers. Replaced
  singletons with function calls. Eg. `Always -> Always()`

### v3.114.0

- (Possible Break): Fix #215 - `LensFailure` does not always include target object. Only change to the API
  is that `IN` generic in Lenses is now bounded by `IN : Any`. This fix is a actually internally consistent as
  we could not always include the target otherwise (which is an `Any?`).
- Trim leading and trailing whitespace from extracted `EnvironmentKey` values.
- Secret value is now only usable once via the `use()` function.
- Upgrade to various deps.
- Removed deprecations.

### v3.113.0

- Added some common types for Environmental setup, and equivalent BiDiLens mappings
- Handle null response in Java Http client. H/T @FredNordin

### v3.112.2

- Fix #212 - allow null values in HTTP contract definitions. This does mean we lose the type definition for
  that field, but we don't blow up silently (which was the previous behaviour). H/T @xhanin

### v3.112.1

- Re-add `Path.nonEmptyString()` which was accidentally removed.

### v3.112.0

- Add support for prohibiting String unmarshalling in JSON auto-marshalling configuration.
- HTTP Contracts now use the underlying `ContractRenderer` to produce the BadRequest and NotFound responses.
  Made `OpenAPI`
  open so that these responses can be customised.

### v3.111.0

- Add support for JSON views in `Jackson` module. H/T @xhanin for the donkey work.

### v3.110.0

- Breaking: slight rearrangement of RouteMeta `receiving/returning` methods to provide consistency when defining route
  contracts.

### v3.109.0

- Moved the set of predefined String `BiDiMapping` instances to their own class. Bulked out the
  auto-mapping configuration options.

### v3.108.0

- Upgrade to various deps.
- Extracted out new `BiDiMapping` type, which encapsulates string <-> type conversions and removes a
  boatload of duplications. These conversions are now used consistently across all the various places
  (Lenses, auto-mapping).
- Improved configurability of `AutoMarshallingJson` instances.

### v3.107.0

- Upgrade to various deps.
- Fix #208 - Xml auto deserialisation incorrectly converting strings to numbers

### v3.106.1

- Fix #207 - repeating prefixes in static routes are not handled correctly. H/T @ruXlab for the PR to fix.

### v3.106.0

- Add `http4k-server-ktorcio` server backend. Note that whilst this module does allow http4k apps to plug into the
  Ktor-CIO engine, it does not provide fully front-to-back coroutine support.

### v3.105.0

- Preventing FallbackCacheControl from duplicating existing headers. H/T @leandronunes85
- Breaking: Make `Body.length` nullable instead of throwing exception when value is not available. H/T @zvozin

### v3.104.0

- Upgrade to various deps.
- Add session token support to AWS filter, and "credentials provider" to allow for rotating AWS sessions. H/T @dhobbs.
- Breaking: Moved WsClient from `org.http4k.testing` to `org.http4k.websocket`.

### v3.103.2

- Fix `access-control-allow-origin` returned when server supports multiple origins H/T @johnnorris

### v3.103.1

- (Properly) Fix #198 - Rewrote OpenApi contract to ensure it stays fixed. H/T @reik-wargaming for the help in tracking
  this down.

### v3.103.0

- "Fix" #198 - Breaking change made in `http4k-contracts` to clarify/deconfuse API. Hid `body` parameter in contract
  route meta DSL - it is now `receiving()`.
- Upgraded some dependencies, including Gradle to v5.0.
- Breaking: Resilience4j dependency upgrade causes a break when providing custom config. Simply insert the Config type
  generic to fix:
  e.g. `RetryConfig.custom()` -> `RetryConfig.custom<RetryConfig>()`

### v3.102.1

- Fix #197 - Swagger spec for form fields had incorrect description.

### v3.102.0

- Introduce interface for Environment

### v3.101.0

- Upgrades to dependencies
- Improved Client-side HTTP status descriptions
- Lenses now support Durations out of the box
- Environments now support multi-value keys (comma separated)

### v3.100.0

- Make `Undertow` API friendlier
- Fix to JsonReadinessCheckResultRenderer to actually implement the correct interface

### v3.99.0

- Enhancement of `http4k-cloudnative` - now supports extra-health check routes, and provide way to load app
  configuration via Properties files.

### v3.98.0

- Add filter allowing Gzipping based on an allowed set of content types. H/T @jshiell
- Change HttpHandler extending HttpClients to use `object invoke()` mechanism, as the individual clients have no visible
  API surface of their own. Introduced `DualSyncAsyncHttpHandler` interface.

### v3.97.0

- Webdriver checkbox handling improved. H/T @gypsydave5
- upgrade to various versions

### v3.96.0

- upgrade to Kotlin 1.3.0

### v3.95.1

- Tweak to K8S port variables.

### v3.95.0

- (Unlikely break): Change `Http4kServer` interface to return `Unit` from `stop()`. This affects all server
  implementations.
- Added DSL function for working with JSON objects (scopes JSON
  as `this`). `fun <T> Json<NODE>.invoke(Json<NODE>.() -> T)`
- New module `http4k-cloudnative` contains classes to help run http4k services inside cloud-native environments,
  including K8S.
- Upgrade some dependencies
- Deprecation: Moved `Header.Common` fields to main `Header` object. Extension properties should go there now.

### v3.94.1

- Use UTC when checking cookie expiry

### v3.94.0

- Deprecate String.toBody()
- Fix checkbox behaviour in webdriver

### ~v3.39.4~ v3.93.4

- Use Jetty latest release version (rather than RC one)

### v3.39.3

- Fix #189 - Uri toString now omits leading slash if the authority of a Uri is blank. This *could* be a potential break,
  but is actually more consistent as a Uri can currently be relative or absolute.

### v3.39.2

- Extend `SetBaseUriFrom` to support query parameters

### v3.39.1

- Added `SetBaseUriFrom` filter

### v3.39.0

- (Possible breaking change): `Json` is now only generified by a single type parameter instead of 2. For most usages,
  this type would have been identical anyway, but the upgrade of Argo has finally allowed the removal of this dead
  generic. Simply replace `Json<Node, Node>` with `Json<Node>`.
- Added Offset datetime types to all JSON auto-marshalling libraries
- Build logic for versioning is now in Kotlin. H/T @jmfayard for the PR
- Upgrade Kotlin, and various other dependencies

### v3.38.1

- Fix `withChaosControls` URL pattern so that it matches sub-routes ok on original handler

### v3.38.0

- Added `BearerAuth` and `BasicAuth` implementations which populate `RequestContexts`. Plus howto example :)

### v3.37.1

- Fix #177 - Make RequestContexts thread-safe.

### v3.37.0

- Upgrades to `http4k-testing-webdriver`. H/T @dickon for the PRs
- Added `ProxyHost` request filter which is useful for writing proxy-type apps.

### v3.36.1

- Fix #168 - Fix rest of hamkrest matchers caused by generics mishap.
- Upgrade HTTP client dependency versions.

### v3.36.0

- Added `http4k-testing-chaos` module, designed to enhance failure-mode testing for http4k apps. Massive H/T to
  @IgorPerikov for the PR which drove this module's creation.
- Added `http4k-incubator` module, for hosting developing projects and other code which might be promoted to top-level
  modules in the future.

### v3.35.2

- Fix #167 - Reintroduce `hasBody` compatibility with common matchers such as `containsString()`
- Remove deprecations.

### v3.35.1

- Fix #165 - AWS auth filter does not replace headers - it sets them (which breaks for request signing)
- Fix #164 - Webdriver internal state breaks when navigating to a full URL
- Fix #162 - `SetHostFrom` doesn't set 'Host' header correctly (missing port). H/T @elifarley

### v3.35.0

- Added some regex matchers to `http4k-testing-hamkrest`.
- Added `BearerAuth` authentication Server and Client Filters - these work similarly to `BasicAuth`.
- Added option for `defaulted()` lenses to fall back to another supplied lens in the case of missing value. Thanks to
  @dmcg for the inspiration. :)

### v3.34.3

- Fix #160 - `JavaHttpClient` does not copy body stream correctly onto URL connection.

### v3.34.2

- Fix #159 - Contracts should not have Security applied to the description route by default.

### v3.34.1

- Fix #158 - Static and contract routes filters are applied in the wrong order.

### v3.34.0

- Add default SamplingDecision param to ZipkinTraces - defaults to always sample.
- Fix #150 - StaticRoutingHandler filters being called twice.
- Fix #151 - POTENTIAL BREAK: Rework of Status objects to fix equality against the Status constant `vals` when a
  description has been overridden. This involves the following potential breaking change: The Status class is no longer
  a data class to tighten up encapsulation - user calls to copy() will have to be replaced.

### v3.33.2

- Raise SO_BACKLOG in Apache and Netty server implementations.
- Add PERMANENT_REDIRECT and UNPROCESSABLE_ENTITY Status object.

### v3.33.1

- No change from 3.33.0. Previous version couldn't be made available to maven central.

### v3.33.0

- Add convenient way to extract from as a Map from http message. H/T to @dmcg (this version is available in jcenter
  only)

### v3.32.1

- Fix #142 - Pebble templates don't load from JAR files.

### v3.32.0

- Add support for propagation of the Zipkin x-b3-sampled header

### v3.31.0

- Changes to the Netty factory to enable running http4k on GraalVM. H/T @RichyHBM

### v3.30.0

- Allow all server implementations to start on port 0 (ie. find a free port) and then report it back as a part of
  the `Http4kServer` interface

### v3.29.0

- Make HTTP clients resilient to unknown host and connection refused exceptions
- Implemented #134 - Added default (de)serialization for common JDK primitives to all Auto-marshalling JSON modules -
  eg. date times and UUIDs

### v3.28.0

- Fix #131 - Uri's created with paths that don't contain leading slashes.
- Added etag parser filter. H/T @dgliosca for the PR
- Fix #132 - Ensured that `disableDefaultTyping` is called in default Jackson implementation. This should be the default
  anyway, but has been added to ensure that we don't fall foul
  of [CVE-2017-7525](https://github.com/FasterXML/jackson-databind/issues/1723) and to surface awareness of this issue.

### v3.27.0

- OpenAPI now provides example values in the generated schema. H/T @skewwhiffy for the PR.

### v3.26.6

- Fix #126 - ResourceLoadingHandler can expose mapped resources into the root. <-- We think this is an important update,
  so please upgrade!

### v3.26.5

- Fix #125 - ApacheServer implementation now sets content length if present.

### v3.26.4

- Fix #123 - Multipart Body objects blow up when parsed after being debugged. As with all streams, care should be taken
  to not blow heap when internalising them for debugging purposes.

### v3.26.3

- Debugging filter now supports ignoring Multipart streams.

### v3.26.2

- Tweak: OpenAPI now doesn't return null values in the schema.

### v3.26.1

- Fix #124 - headers in WebSocket upgrade request are incorrectly joined.

### v3.26.0

- Removed `supportedContentTypes` field from OpenApi contract JSON, since this is a legacy field.

### v3.25.0

- Added option to Undertow to enable HTTP2 from main ServerConfig

### v3.24.0

- Upgrade various dependencies for Java 10 compatibility. H/T @tom
- Fix bug with repeated params in Websocket upgrade request. H/T @tom

### v3.23.1

- Composite LensFailures now capture (at least) the first failing cause (probably the body parameter in the case of
  an `http4k-contract` module.

### v3.23.0

- Fix #116 - Can provide a custom Response creation method for `CatchLensFailure`. H/T @elifarley for the inspiration!

### v3.22.4

- Added singleton method for Json.array, since if you pass in a single JsonNode (Jackson), it accidentally iterates over
  the fields in the node instead of using the object as an entry in the array.
- Fix #115 - Only add content-length for methods that allow content in AwsAuth filter

### v3.22.3

- Preserve routing information on request/response manipulation

### v3.22.2

- `http4k-security-oauth` module added - with support for OAuth2 Authorization Grant flow
- Replaced classes reliant on `javax.activation` package, which allows Java 9+ to not require any external dependencies.
  \o/
- Fix #112 - `ApacheClient` incorrectly sets headers on GET requests (this breaks F5 load balancers). H/T @simojenki
- PR #110 - Websocket client timeouts are incorrectly translated as seconds instead of millis. HT @anorth
- Core `JavaHttpClient` does not support streaming due to limitations with `HttpURLConnection`

### v3.21.1

- Fix #109 - Jackson treats integer values inconsistently, leading to matching errors when using hamkrest.

### v3.21.0

- Fix #107 - Killed the x-uri-template header and fixed the ReportHttpTransaction to have access to the `routingGroup`.
- Altered ordering of filters in `http4k-contract` so that the route is identified before pre-filters and security are
  applied. This allows knowledge of the path to be accessible at the time of application of those filters.

### v3.20.0

- Introduce JavaHttpClient to `http4k-core`. It provides a very basic http client without any other 3rd party
  dependencies.

### v3.19.0

- PR #104 - Add optional time/date formatters to LensSpecs so you can choose you serialisation format. H/T @elifarley
- Fix #105 - Swagger API json file: duplicate key in "definitions".

### v3.18.1

- Fixed PR #100 - URI template regex required extra escaping. This only affects Android deployments as IDE shows the
  regex escaping is redundant. H/T @privatwolke

### v3.18.0

- Breaking: converted contract pre-security filter to be a post-security filter. This means that all standard filters
  are applied before the security later, which allows for logging and monitoring and context setup. The previous filter
  mechanic applied security first, which didn't allow for this. In the unlikely event that post-security filters still
  need to be applied, use the `withPostSecurityFilter()` function when building the contract.
- Docs for contract RouteMeta function parameters, and deprecated some unused functions (missed when we introduced the
  DSL).
- PR #99 - Contract routes now support up to 10 path segments. Thanks to @scap1784 for the PR! :)

### v3.17.1

- Fix #97. Moshi does not fail when deserialise non-nullable fields correctly. Note that GSON still suffers from this
  problem

### v3.17.0

- Added a pre-security filter option to contract creation, so that you can explicitly specify behaviour to occur before
  security kicks in.

### v3.16.0

- Convert `Security` (from sealed class) and `ApiKey` to be interfaces. This allows users to implement their own
  security models.

### v3.15.0

- Introduce `HttpTransaction` and new `ReportHttpTransaction` filter provide better generic API for reporting, along
  with the ability to label transactions for this purpose.
- Breaking: Rework the metrics request counter and timer Filter API. There is now a `HttpTransactionLabeller` for you to
  add as many labels as required to the transaction. Each of these labels will be used to tag the metric.

### v3.14.1

- Fix #95 - Filters are now applied to "route not found" responses

### v3.14.0

- Fix #93 - Apache server doesn't like content-length or transfer-encoding headers present in http4k response.
- Add ability to "name" input and output contract body definitions in an OpenAPI JSON doc. This applies to only the top
  level entity. If no override is passed, the objects are named according to their hashcode.

### 3.13.4

- Fix #92 - cookie date should always use US locale

### v3.13.3

- Further tweak to Netty. H/T @FredDeschenes

### v3.13.2

- Fix #91 - large message handli
  ng in Netty

### v3.13.1

- Upgrade to Kotlin 1.2.20

### v3.13.0

- Support for `operationId` in OpenApi route metadata. H/T @danschultz for the PR.
- Removed previously deprecated methods.

### v3.12.0

- New client module `http4k-client-jetty`, which supports both sync and async models.

### v3.11.1

- Fix #84. OPTIONS requests are not detected by contract routes.
- Added option to NOT authorise OPTIONS requests in ApiKey security filter.
- Added support for Async HTTP clients and added new `AsyncHttpClient` interface, which is obviously used for HTTP
  clients only**, and not server-side calls. :)
- New client module `http4k-client-apache-async`.
- New metrics gathering module `http4k-metrics-micrometer`. Big H/T to @kirderf for the PR.
- Added support for async to `OkHttp` client module.

### v3.10.0

- P/R 81 - adding headers and timeout to websocket client.

### v3.9.0

- Added compactify and prettify to Json implementations
- Added `Json.hasBody` Hamkrest matchers for comparing bodies. Note these are extension methods and need to be
  referenced/imported as such.

### v3.8.0

- Added facility for non-blocking websocket client to react to onConnect event. This API is
  the same as the inbound, server-side API - ie. there are no explicit connection event handlers. H/T @tom for the idea.

### v3.7.0

- P/R #13 Create extension methods for Response to add caching headers. H/T @k0zakinio.

### v3.6.1

- Fix #78. Serialisation of raw lists using Moshi fails in the same way as the Jackson auto-conversions do. Added
  convenience methods to get around this.

### v3.6.0

- Added `http4k-format-moshi` to support the Square auto-marshalling library.

### v3.5.1

- Fix #76 - encoding of path segments to use URI encoding instead of URL form encoding.

### v3.5.0

- Added support for multiple HotReload template directories in `HandlebarsTemplates`. H/T @TomShacham
- Fix #74 - Request tracing span/parentSpan set too early so was shared between outgoing requests.

### v3.4.0

- New server backend `http4k-server-apache`. H/T @kirderf for the PR :)
- We now set the length of the incoming request body when it is available in the incoming request.

### v3.3.1

- Handlebars now uses combination of Class and Template name to cache templates.

### v3.3.0

- Facility to compose `TemplateRenderers` with `then()` to provide fallback behaviour.

### v3.2.3

- PR #70: Header order equality for Request/Response - H/T @gypsydave5.

### v3.2.2

- Switched out `Status` for `WsStatus` (with proper RFC code set) in Websockets.

### v3.2.1

- Typesafe Websockets! Jetty now supports websockets, using the same style of API in the main http4k routing.
- (Possible) Breaking change: Because `WsHandler` (typealias) implements the same inbound interface as `HttpHandler`,
  you now cannot declare `HttpHandlers` without specifying the input type, so any "anonymous" handlers will not compile
  as a result. The required fix is very simple, but manual:
  `{ Response(OK) } should become { _:Request -> Response(OK) }

### v3.1.3

- Fix Request.form() for streaming requests

### v3.1.2

- Remove possibility of empty message for Path Lens failure.

### v3.1.1

- New (better!) API for `http4k-contract` module. Old meta DSL has been deprecated.

### v3.0.1

- Fix #63 - Apache Client Connect. timeout exception handling.

### v3.0.0

- Added `http4k-serverless-lambda` module, allowing http4k applications to be deployed into AWS Lambda and then called
  from API Gateway. Effectively, the combination of these two services become just another Server back-end supported by
  the library. \o/

### v2.38.1

- `RequestContextKey` now follow the standardised Lens structure of required, optional, defaulted, and can now be
  removed (set to null). Replace calls
  to `RequestContextKey.of()` with `RequestContextKey.required()`
- Removed previously deprecated values. See below for details on replacements.

### v2.37.0

- Added `http4k-resilience4j` module, which adds Circuits, RateLimiters, Retrying and Bulkheading.
- Fix #60 (H/T @michaelhixson for the spot).

### v2.36.0

- Added a couple of useful `ServerFilters`.
- Upgrade various dependency versions.
- Tidying of Multipart code.

### v2.35.1

- Fix #57. Static handlers behave oddly when combined with an HTTP verb in the routing tree.

### v2.35.0

- Fix #56. Altered behaviour of `CatchLensFailure` to NOT catch errors from unmarshalling Response objects. This was
  causing BAD_REQUEST to be incorrectly generated.
- Simplification of generics around LensSpecs. This should not be a breaking change, (there were 3 generics, now the MID
  has been removed so there are just 2) but could break if signatures are used explicitly.

### v2.34.0

- Reordered generics in LensInjector to make sense. This should have no effect on most code-bases, but could break if
  signatures are used explicitly. Just flip the generic types to switch.

### v2.33.1

- Added support for unsigned AWS requests, which enables streaming content to S3.

### v2.33.0

- Added `BodyMode.Request` to configure streaming for clients.
- `ResponseBodyMode` is now `BodyMode.Response` (Breaking change. Fixable with simple find/replace).

### v2.32.0

- Added `ServerFilter.ProcessFiles` filter to stream Multipart Files, convert them into references and replace inline in
  the Form.

### v2.31.4

- Avoid realising StreamBody unless necessary, which could break common usages of streaming.

### v2.31.3

- Tweaks to Server backends to improve efficiency.

### v2.31.2

- Webdriver will keep only the final URI after redirects.

### v2.31.1

- Increased granularity of `Replay.DiskStream` and ensure that traffic is returned in exact order on all OSes.
- Add support for redirects to Webdriver.

### v2.31.0

- Multipart module tweaked to provide a more consistent API.
- Fix FollowRedirects for POST/PUT request.

### v2.30.0

- Multipart form support through new module `http4k-multipart`.
- Deprecation: Replaced `Swagger` with `OpenApi` and deprecated the former (via typealias).
- Deprecation: Replaced `FormValidator` with `Validator` and deprecated the former (via typealias).

### v2.29.4

- Refactor release.

### v2.29.3

- Fix #50 - Webdriver does not normalise relative links correctly.

### v2.29.2

- Http client modules now catch and convert Socket Timeout exceptions to HTTP 504s (with a custom message)

### v2.29.1

- Tweaks to how recorded traffic is stored on disk. Thanks to @dkandalov for the PR around this.

### v2.29.0

- Added `TrafficFilters` for recording and replaying HTTP traffic. See `org.http4k.traffic` package for details.

### v2.28.0

- Added `http4k-template-dust` for Dust template engine support. Thanks to @npryce for the PR to add this.

### v2.27.2

- Fix #44 - Use quotes around cookie values

### v2.27.1

- Raise proper Exception (instead of LensFailure) when RequestContexts are not set up correctly, so we don't
  accidentally classify developer errors as BadRequests

### v2.27.0

- Added facility to assign values into a `RequestContext` which is passed down the Filter chain.

### v2.26.3

- Fix #44 - Request cookies should not be wrapped in quotes.

### v2.26.2

- Fix #43 - AWS does not sign binary requests correctly.

### v2.26.1

- Fix #41 - Sending binary body alters the size of the payload.

### v2.26.0

- Added "catch all" routing option, which matches all methods to a handler.

### v2.25.4

- Fix #40 - GZip filters now use content-encoding headers instead of transfer-encoding.

### v2.25.3

- Fix #39 - ResponseBodyMode.Memory properly closes streams (breaks jetty + gzip).

### v2.25.2

- Ensure that streams are closed properly when consuming from an upstream client.

### v2.25.1

- Remove Apache client request streaming because it may not release connections properly.

### v2.25.0

- Add streaming support to HTTP Server and Client modules.
- Remove CatchLensFailure ClientFilter as it will never be used.

### v2.24.0

- Added CatchLensFailure for ClientFilters - which catches un-deserializable invalid responses from clients and
  generates a BAD_GATEWAY error.

### v2.23.4

- Switch XML generation to Gson over Jackson because Jackson doesn't handle uppercase field names well.
- Switch native XML parsed type to Document over Node.

### v2.23.3

- New algorithm for XML data class deserialisation, so un-deprecated XML methods.

### v2.23.2

- Deprecated methods in XML support due to limitation with underlying Jackson implementation.

### v2.23.1

- Fixed bug with GenerateXmlDataClasses filter

### v2.23.0

- Renamed `http4k-format-jackson-xml` module to `http4k-format-xml`.
- Improved XML unmarshalling support.

### v2.22.1

- Fixed 36: Form entry is too strict with content encoding.

### v2.22.0

- Added `http4k-format-jackson-xml` module, with XML parsing support.
- Upgrade several dependencies

### v2.21.2

- Fixed Hamkrest matchers to be on HttpMessage and not Http Request.

### v2.21.1

- Default body Content Negotiation strategy changed to None

### v2.21.0

- Converted Content-Negotiation strategy from an Enum to an interface, so that users can define their own strategies. We
  also now check encoding so there are 4-built in strategies to choose from: Strict, StrictNoDirective, NonStrict and
  None.

### v2.20.1

- Fixed #31 - Matching of segments in URIs is done after URLs are decoded, which results in not capturing encoded
  slashes in the path segments.

### v2.20.0

- Fixed #30 - CachingClasspath template ResourceLoader not working with non-root packages.

### v2.19.0

- Fixed #29 - webdriver submission of text area.
- Http clients now use a new instance of the default for each instantiation. Previously there was a shared instance.
- Add regex body type for parsing values out of bodies, and "None" option for content negotiation.

### v2.18.3

- Fix AWS request signing for requests containing empty path

### v2.18.2

- Fix AWS request signing for requests containing path with special characters

### v2.18.1

- Added support for newRequest() in new `RouteBinder` mechanic.

### v2.18.0

- Add support for unlimited nesting for `routes()` blocks. Removed the raw `Route` object, which can be replaced
  with `Router` or `RoutingHttpHandler` where appropriate.
- As part of above, rejigged route setup logic. Deprecated old routing structure, so now  `"/path" to GET bind`
  is `"/path" bind GET to`. To fix deprecation, simply switch the calls to "to" and "bind" in routing setup.
- Rename of `bind()` in `http4k-contract` to be `bindContract()`

### v2.17.2

- Added missing eclectic HTTP method. :)

### v2.17.1

- Added GZip filters to `http4k-core` to zip request and response bodies.

### v2.16.1

- Improved messages for `http4k-testing-hamkrest` matchers.

### v2.16.0

- Added `http4k-testing-hamkrest` which contains a set of Hamkrest matchers for Http4k objects.

### v2.15.0

- More features for `http4k-testing-webdriver`. Cookie support added.

### v2.14.0

- More features for `http4k-testing-webdriver`. We now support Form entry and submission.

### v2.13.0

- More features for `http4k-testing-webdriver`.

### v2.12.0

- Added `http4k-testing-webdriver` module, an ultralight Selenium WebDriver for **http4k** apps

### v2.11.3

- Fix #26 - GenerateDataClasses does not recurse into nested object trees

### v2.11.2

- Fix filter application on GroupRoutingHttpHandler to apply the filter when it is applied
  with `then(RoutingHttpHandler()`

### v2.11.1

- Fix static routes not defaulting to index.html when in root context

### v2.11.0

- Added `SunHttp` server implementation (for development use only)

### v2.10.1

- Fix cookie parsing when value contains '='

### v2.10.0

- Add method to set form values in the request

### v2.9.0

- Added PURGE HTTP method as it's used commonly by various caches.

### v2.8.1

- Repackage AWS classes for consistency with rest of project

### v2.7.1

- Alter AWS Auth filter creation. Now use `ClientFilters.AwsAuth`

### v2.7.0

- Add AWS module

### v2.6.0

- Newly created Zipkin traces are now populated onto incoming request in ServerFilters.

### v2.5.1

- Slight tweak to GSON auto-marshalling to allow for use of raw Arrays with auto-marshalling

### v2.5.0

- Add `Thymeleaf` templating support

### v2.4.0

- Add `Pebble` templating support

### v2.3.0

- Make Route a Router so we can nest them together.

### v2.2.1

- Remove excess "charset" from headers in Undertow.

### v2.2.0

- Rename  `by()` to `bind()` in routing for clarity.

### v2.1.2

- Fix for #24 - UriTemplate captures query parameters when the trailing path parameter is a regex.

### v2.1.0

- Added GSON full-auto functions to convert arbitrary objects to/from JSON.

### v2.0.5

- Fix #23. Contract now supports multi-part URL params (for hardcoded parts)

### v2.0.4

- Fix #22. Uri template does not parse out correct path params when URL starts with a path part.

### v2.0.3

- toString() implementations to aid debugging

### v2.0.1

- Readded missing default parameter for `newRequest()` on RouteSpec

### v2.0.0

- Breaking: Inversion of routing API. `GET to "/someUri"` is now `"/someUri" to GET` for consistency across the entire
  API.

### v1.33.1

- Reimplementation of `http4k-contract` API to match main routing API. Contracts are now nestable.

### v1.32.2

- Fix Filters being applied twice in `ContractRoutingHttpHandler`

### v1.32.1

- More work on `http4k-contract` contract API

### v1.31.0

- Rework `http4k-contract` routing to be mounted in the same way as other `RoutingHttpHandlers`

### v1.30.0

- Filters are now applied consistently to all Routers

### v1.29.0

- Tweak to DSL for defining StaticRouters

### v1.28.1

- Fix for #18: FollowRedirect will now work if location header includes charset information.

### v1.28.0

- New DSL for defining StaticRouters

### v1.27.0

- Merged StaticContent and StaticRouter and repackage of contract API into other packages

### v1.26.2

- Extend fix for #17 to request `Cookie` header.

### v1.26.1

- Fix for #17. Cookie can now parse a cookie without attributes and ending in semicolon.

### v1.26.0

- Added nestable Routers.
- Merging of Modules and Routers. `Router` is the new `Module`! `RouteModule` is now `ContractRouter`, so rename in code
  will be required.

### v1.25.1

- Fix for #15. OkHttp client handling of POSTs with no body.

### v1.25.0

- Can add custom mime types to Static Content
- GenerateDataClasses is capable of more complex object graphs

### v1.24.0

- Remove `HttpHandler.asServer` in favour of `HttpHandler.startServer` to avoid confusion.
- Introduce `Status.description()`.

### v1.23.0

- Netty sets content-length header.

### v1.22.2

- Fix for #12. Undertow not constructing response correctly.

### v1.22.0

- New module with Undertow.io support `http4k-server-undertow`
- Jackson implementation now ignores unknown properties in incoming messages
- Netty implementation tidied up

### v1.21.1

- Fix for #11. Netty implementation returns incorrect status codes.

### v1.21.0

- Add synonym methods for Lenses to aid readability. We now have `invoke(IN)/extract(IN)` and `invoke(IN, TARGET)
  /inject(IN, TARGET)

### v1.20.0

- `http4k-contracts`: Add option to change the route of the module description route

### v1.19.1

- `http4k-contracts`: Fix for contract module description routes not being authenticated via security filter

### v1.19.0

- `http4k-contracts`: Add `Swagger` module rendering with JSON schema models for messages.

### v1.18.0

- Add `nonEmptyString()` lens type to all request parts.

### v1.17.0

- General rework

### v1.16.0

- Further work on Path Lenses. They are now fully supported and consistent for both simple and contract routing
  scenarios.

### v1.15.0

- Path lenses are now bidirectional, so can be used to populate requests as well as bodies an headers etc.
- Routes can now create shell Requests for themselves, using `route.newRequest()`

### v1.14.0

- Body is now non-nullable (use `Body.EMPTY` instead)
- Rename methods `BodyLens` API for consistency and clarity. `required()` is
  now `toLens()`. `to()' binding method is now `of().

### v1.13.0

- New client module: `http4k-client-okhttp`

### v1.12.0

- Tidying

### v1.11.0

- Added option for Body content-negotiation to be strict or non-strict (the default). Always be strict in what you send,
  relaxed in what you will accept. :)

### v1.10.0

- Moved `Credentials` to `org.http4k.core` package.
- Add various filters, including `SetHostFrom` and `CatchAll`.

### v1.9.0

- Added `GenerateDataClasses` so you can generate Kotlin data classes from JSON messages.

### v1.8.0

- Added CORs support

### v1.7.0

- Added auto() to Jackson, so you can auto convert body objects into and out of Requests/Responses

### v1.6.0

- Added CachingFilters

### v1.5.0

- Removed static factory methods for Request/Response. They were confusing/incomplete and users can easily recreate them
  via extension functions.
- Merge `org.http4k.core.Body` and `org.http4k.lens.Body`.
- Add Request/Response message parsers.

### v1.4.0

- Turn Body into ByteBuffer wrapper rather than typealias. That should make .toString() behave as most people would
  expected.

### v1.3.0

- Removed non-mandatory parameters from Request and Response constructors. This is aid API clarity.
  and force users to use the API methods for properly constructing the objects.
- Regex Lens added.

### v1.0.0

- Initial major release.
