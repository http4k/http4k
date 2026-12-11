<h2 class="github">http4k Distribution & Release Channels</h2>

**Last updated: 3 December 2026**

This document explains how http4k is distributed, what is changing, and what you may want to do about it. It is kept current as the situation develops.

## Summary

From **1 October 2026**, Sonatype are enforcing new publishing limits on Maven Central. http4k is
substantially over those limits, so from that date:

| | **Maven Central** | **[maven.http4k.org](https://maven.http4k.org)** |
|---|---|---|
| **Cadence** | approximately **quarterly** | every **1-2 weeks**, unchanged |
| **Signing** | PGP signatures | cosign signatures with Sigstore trusted timestamps |
| **Supply-chain evidence** | not published | SLSA Build L2 provenance, CycloneDX SBOMs and CBOMs, signed licence reports |
| **Access** | public | [http4k Enterprise Edition](https://http4k.org/enterprise/) subscribers |

Both channels are supported. The Apache-2.0 Community modules remain free and remain on Maven
Central.

Note the two rows that are not about cadence. The **supply-chain evidence has never been published
to Maven Central** and is not affected by this change - it is produced as part of the Enterprise
distribution and published only to `maven.http4k.org`. If your build needs SLSA provenance,
SBOMs, CBOMs or signed licence reports for http4k artifacts, that is a channel question rather than a
timing one.

## What is changing

Sonatype are introducing publishing limits on Maven Central, applied per publishing organisation
as a rolling three-month average. The new thresholds are (as reported to us via the Sonatype Usage Centre):

- **1,000 files** per month
- **80 MB** per month
- **7 releases** per month

A single http4k release is approximately **6,470 files** and **190 MB** across 200+ modules. One
release therefore consumes several months of the file and size allowance. The limits apply at
organisation level, so splitting publication across namespaces such as `org.http4k` and
`org.http4k.pro` does not help - they count together.

Publishers over the thresholds need an adjusted limit, an exemption, or Sonatype's paid "Maven Central
Publisher Pro" product in order to continue publishing without interruption.

Details can be found on Sonatype's own [site](https://central.sonatype.org).

## Exemption request - status

Sonatype operate an exemption process for open source projects with unusual publishing patterns. It has been confirmed that http4k does not qualify, since we
publish commercially licensed components alongside the free ones.

| Date          | Event                                                            |
|---------------|------------------------------------------------------------------|
| 17 June 2026  | Email exemption request submitted for the `org.http4k` namespace |
| 9 August 2026 | No response received                                             |
| 16 Sept 2026  | Response from Sonatype rejecting the request for exemption       |
| 1 Oct 2026    | Publishing changes come into effect                              |

Based on the above, we are planning on the basis that the limits apply to us in full.

## What this means for you

**If you consume http4k from Maven Central** - Community or Pro assets - from October, expect new
versions to appear approximately quarterly rather than every 1-2 weeks. Security fixes will reach
Maven Central on that same cadence. Everything currently published stays published; nothing is
being removed.

**If you need releases on the current cadence** - because you have a defined patching SLA, because
you are subject to regulatory obligations such as the EU Cyber Resilience Act, or simply because
you would rather not wait - `maven.http4k.org` continues to publish every 1-2 weeks.

**If you need supply-chain evidence for http4k artifacts** - SLSA Build L2 provenance, CycloneDX
SBOMs and cryptography bills of materials (CBOMs), cosign signatures or signed per-module licence reports - these are published only to
`maven.http4k.org`. They can be verified offline, and automatically at build time with
[http4k Verify](https://verify.http4k.org), a single Gradle plugin that fails the build if any
http4k artifact does not match what we signed.

Both of the above are included with [http4k Enterprise Edition](https://http4k.org/enterprise/),
along with LTS support of up to 24 months per major version, priority support, and source access.

**If you mirror or proxy dependencies** through Artifactory, Nexus or any other repository manager, both channels work without infrastructure changes.

## Source branches and licences

The http4k repository has three long-lived branches. Each carries its own `LICENSE` file, which is
the authoritative statement of the terms for that branch.

| Branch   | Licence | Published to |
|----------|---------|--------------|
| `master` | Mixed: modules under `pro/` are under the [http4k Commercial License](https://http4k.org/commercial-license/), everything else is Apache-2.0 | Maven Central (quarterly) and `maven.http4k.org` |
| `ee`     | Commercial: modules under `pro/`, plus all other changes until they are included in a Community release | `maven.http4k.org`, for Enterprise Edition subscribers |
| `lts`    | Commercial: modules under `pro/`, plus all changes made after the LTS baseline release | `maven.http4k.org`, for LTS subscribers |

On `master` the split is per module. On `ee` and `lts` it is per change: code inherited from a
Community release stays Apache-2.0 on every branch, and only the changes made on that branch are
commercially licensed. Changes on `ee` become Apache-2.0 (or stay commercial, if under `pro/`)
when they are included in a Community release on `master`.

Contributions should be made as pull requests against `master`, where they are accepted under
Apache-2.0.

## A briefing for your leadership team

If you need to put this in front of engineering, platform or security leadership, there is a one-page
briefing that covers the dates, the difference between the two repositories, and the options with their
costs: **[http4k distribution and regulatory readiness (PDF)](https://http4k.org/pdf/http4k-distribution-briefing.pdf)**.

## Questions

- Community Slack: [http4k on Kotlin Slack](https://kotlinlang.slack.com/messages/http4k/)
- Commercial: [enterprise@http4k.org](mailto:enterprise@http4k.org)
