#!/usr/bin/env bash

set -e

rm -rf results

# Start the server first (separate shell), then run this:
#   ../../../../gradlew :http4k-ai-mcp-stateless-conformance:runMcpConformanceServer

# 2026-07-28 suite plus the extension scenarios (tasks, skills), with the known-failure baseline.
# No --spec-version: naming one leaves out every extension scenario.
npx -y @modelcontextprotocol/conformance@0.2.0 server \
  --url http://localhost:4001/mcp \
  --suite all \
  --expected-failures conformance-baseline.yml

## a single scenario, verbose:
# npx -y @modelcontextprotocol/conformance@0.2.0 server --url http://localhost:4001/mcp \
#   --spec-version 2026-07-28 --scenario server-stateless --verbose
