#!/usr/bin/env bash
# Explicit one-off tool, never invoked by Spring Boot, Docker or Render startup.
set -euo pipefail
orbit_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$orbit_root/backend"
if [[ $# != 3 ]]; then
  echo 'Usage: scripts/adopt-legacy-postgres.sh check|apply expected-direct-host expected-database' >&2
  exit 1
fi
./mvnw -q dependency:build-classpath -Dmdep.outputFile=target/adoption-classpath.txt -Dmdep.includeScope=runtime
exec java --class-path "$(cat target/adoption-classpath.txt)" tools/AdoptLegacySchema.java "$@"
