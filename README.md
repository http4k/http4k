<span class="github">
<blockquote>
<p>
<strong>This is the http4k Enterprise Edition early access branch</strong> - changes on this branch are commercially licensed until they are included in an http4k Community release, and use requires an http4k Enterprise Edition subscription. See <a href="LICENSE">LICENSE</a>. The open source Community edition is on the <a href="https://github.com/http4k/http4k/tree/master">master</a> branch.</p>
</blockquote>
</span>

<span class="github">
<blockquote>
<p>
<strong>Distribution notice</strong> - from 1 October 2026, new releases of http4k will be published to Maven Central quarterly. Publication to <a href="https://maven.http4k.org">maven.http4k.org</a> continues on the normal 1-2 week cadence. Both channels are supported. Background and current status can be found <strong><a href="https://www.http4k.org/distribution/">here</a></strong>.</p>
</blockquote>
</span>

<hr/>
<img src="https://http4k.org/images/logo-http4k.png" alt="http4k logo">
<hr/>

<a href="https://github.com/http4k/http4k/actions/workflows/build-http4k.yml"><img alt="build" src="https://github.com/http4k/http4k/actions/workflows/build-http4k.yml/badge.svg"></a>
<a href="https://mvnrepository.com/artifact/org.http4k"><img alt="download" src="https://img.shields.io/maven-central/v/org.http4k/http4k-core"></a>
<a href="https://codecov.io/gh/http4k/http4k"><img src="https://codecov.io/gh/http4k/http4k/branch/master/graph/badge.svg" /></a>
<a href="http://www.apache.org/licenses/LICENSE-2.0"><img alt="GitHub license" src="https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg?style=flat"></a>
<a href="https://www.bestpractices.dev/projects/13771"><img alt="OpenSSF Best Practices" src="https://www.bestpractices.dev/projects/13771/badge"></a>
<a href="https://plugins.jetbrains.com/plugin/25243-http4k-toolbox"><img alt="intellij-badge" src="https://img.shields.io/jetbrains/plugin/v/25243-http4k-toolbox?label=intellij%20plugin"></a>
<a href="https://kotlin.link"><img alt="awesome kotlin" src="https://kotlin.link/awesome-kotlin.svg"></a>
<a href="https://opencollective.com/http4k"><img alt="Kotlin Slack" src="https://img.shields.io/badge/chat-kotlin%20slack-orange.svg"></a>
<a href="https://opencollective.com/http4k"><img alt="back us!" src="https://opencollective.com/http4k/backers/badge.svg"></a>
<a href="https://opencollective.com/http4k"><img alt="sponsor us!" src="https://opencollective.com/http4k/sponsors/badge.svg"></a>

[http4k] is a lightweight but fully-featured HTTP toolkit written in pure [Kotlin](https://kotlinlang.org/) that enables the serving and consuming of HTTP
services in a functional and consistent way. [http4k] applications are *just* Kotlin functions. For example, here's a simple echo server:

```kotlin
val app: HttpHandler = { request: Request -> Response(OK).body(request.body) }
val server = app.asServer(SunHttp(8000)).start()
```

You can read about the rationale and ethos of http4k [here](https://http4k.org/rationale)

The [http4k] platform consists of the following main ecosystems, all released under a single version:

- [http4k-core](./core) consists of a lightweight core library providing a base HTTP implementation and Server/Client implementations based on the JDK classes. Further servers, clients, serverless, templating, websockets capabilities are then implemented in add-on modules. [http4k] apps can be simply mounted into a running Server, Serverless platform, or compiled to GraalVM and run as a super-lightweight binary.
- [http4k-connect](./connect) is a lightweight API Client toolkit which includes libraries for connecting to popular third-party cloud
  services and AI backends using [http4k] compatible APIs, along with Fake implementations for usage during local
  testing.
- [http4k-ai](./ai) provides universal **LLM adapters** for **OpenAI**, **Anthropic**, **Gemini**, and **Azure**, along with **LangChain4J** integration and an **agent framework** - all testable in-memory with Fake implementations.
- [http4k-pro](./pro) is a set of premium, commercially licensed modules that solve recurring enterprise problems - including **X402/MPP** (machine-to-machine payment protocols), **Hot Reload**, and pro-tier **MCP** and **A2A** integrations. Distributed under the `org.http4k.pro` Maven group.
- [http4k-aether](./aether) holds complete products, each with its own name and docs, built on top of the other ecosystems. They include **Fanbelt** (live, testable, multi-user web apps on [http4k] and Datastar), and the commercially licensed **Verify** (build-time supply-chain verification) and **Wiretap** (OpenTelemetry capture and developer console), distributed under the `org.http4k.pro` Maven group.
- [http4k Enterprise](https://http4k.org/enterprise) delivers **long-term stability** (up to 24-month LTS), **supply-chain security** (SLSA provenance, signed SBOMs, cosign signatures), **priority support**, **license reporting**, and **source access** - everything organisations need to run [http4k] in regulated, mission-critical environments.

<h2>Sounds cool! Where can I find out more?</h2>

You can find out all about the project on the [http4k] site.

## Installation
```kotlin
dependencies {
    // install the platform...
    implementation(platform("org.http4k:http4k-bom:<LATEST_VERSION>"))

    // ...then choose any moduless but at least the core
    implementation("org.http4k:http4k-core")
}
```

### Release channels

http4k is published to Maven Central and to [maven.http4k.org](https://maven.http4k.org). From 1 October
2026, Sonatype publishing limits will mean releases reach Maven Central approximately quarterly, while
maven.http4k.org continues on the normal 1-2 week cadence. Both channels are supported, and the Community
Edition remains free, Apache-2.0 and on Maven Central.

For details, see [http4k.org/distribution](https://www.http4k.org/distribution/).

## Acknowledgments

* [Dan Bodart](https://twitter.com/DanielBodart)'s **utterlyidle**
* Ivan Moore for pairing on the original hackday project - Barely Magical.
* You can see the amazing people and companies who have helped us to make http4k [here](https://http4k.org/community).

[http4k]: https://http4k.org 

<img src="https://static.scarf.sh/a.png?x-pxid=90ad22e8-2304-4739-a487-3be143207ba8" alt="scarf"/>

