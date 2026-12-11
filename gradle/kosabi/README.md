# Kosabi source-only ABIs in http4k (experimental, opt-in)

[Kosabi](https://github.com/meta/buck2/tree/main/prelude/toolchains/android/src/com/facebook/buck/jvm/kotlin/compilerplugins/kosabi)
generates JVM source-only ABIs for Kotlin modules so downstream modules can compile against upstream ABIs
instead of waiting for full upstream compilations.

This integration is **off by default**. Without `-Phttp4k.kosabi.plugin=...`, `settings.gradle.kts` loads
nothing from `gradle/kosabi/` and the build is completely unchanged.

For an architectural walkthrough (build waves, single-module pipeline, stub generation, tiny lexer & lazy FIR,
fail-closed guards, Gradle/KSP2 wiring, and free GitHub Actions sharding), see
[`kosabi-architecture.pdf`](kosabi-architecture.pdf).

## Quick start

1. Download and verify the prebuilt Kosabi jars (pinned to `meta/buck2` `0e8e582249b6`):
   ```bash
   gradle/kosabi/fetch-kosabi.sh /tmp/kosabi
   ```
2. Full-repo build (default hubs-only mode: 40 high-fanout hubs + KSP2 ABI consumption):
   ```bash
   ./gradlew classes \
     -Phttp4k.kosabi.plugin="$(cat /tmp/kosabi/plugin-classpath.txt)" \
     -Pkosabi.pluginDir=/tmp/kosabi
   ```
3. Targeted deep-chain build (all 119/119 non-leaf modules, skipping upstream `compileKotlin`):
   ```bash
   ./gradlew :http4k-ai-mcp-testing:compileKotlin :http4k-connect-amazon-s3-fake:compileKotlin \
     -Phttp4k.kosabi.plugin="$(cat /tmp/kosabi/plugin-classpath.txt)" \
     -Pkosabi.pluginDir=/tmp/kosabi \
     -Pkosabi.modesFile=gradle/kosabi/kosabi-modes.all-flat.properties
   ```

## Modes

- **Default (`kosabi-modes.hubs.properties` + `kosabi.standInSelection=lazy` + `kosabi.kspUseAbi=true`):**
  enables Kosabi on the 40 highest-fanout hub modules (`http4k-core=abidep` + 39 `flat` hubs, including
  `http4k-ai-mcp-core` and `http4k-format-kondor-json`) with **zero Kotlin source edits**. Optimal for
  full-repo builds (`classes`, **1.57x** exec on 16 cores).
- **All non-leaf flat (`kosabi-modes.all-flat.properties`):** enables all 119/119 non-leaf modules
  (`http4k-core=abidep` + 118 `flat`). Optimal for targeted leaf builds where upstream `compileKotlin`
  tasks are skipped entirely (**2.30x** exec on 16 cores, **1.95x** exec on 4 cores).
- **Pure Buck-first chained (`kosabi-modes.chained.properties`):** all 119/119 non-leaf modules using
  the core `com.facebook.k2.jvm.abi.gen` API with `-Pkosabi.standInSelection=none` (**1.55x** full-repo
  exec and **2.03x** deep-chain exec on 16 cores).

## Tuning & notes

- **Worker isolation (`kosabi.isolation=worker`, `kosabi.workerHeap=1g`):** isolates Kosabi workers from
  http4k's in-daemon KSP2 tasks. `kosabi.settings.gradle` auto-scales `kosabi.maxParallelAbis` from
  CPU count (`2` on 4-core runners, `4` on 8-core laptops, `6` on 16-core laptops).
- **KSP2 ABI consumption (`kosabi.kspUseAbi=true`):** allows http4k's 50 KSP2 tasks (`kotshi`,
  `http4k-connect-ksp-generator`) to consume upstream Kosabi ABIs instead of waiting for full
  `compileKotlin` jars.
- **Kotlin compiler version:** http4k pins Kotlin `2.4.0`, while prebuilt Kosabi releases target
  `2.4.20` (`kosabi.compilerClasspath=2.4.20`, affecting only `kosabiAbi` tasks). Matching both versions
  removes the `@Metadata(xi)` flag difference on `$$inlined$` classes as well.
- **macOS laptops:** pass `-Dkosabi.abiJarArtifact=true` to publish ABIs as jars rather than class
  directories (avoids APFS directory-tree snapshotting overhead).
