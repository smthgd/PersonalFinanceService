#!/usr/bin/env bash
set -euo pipefail

log_file="$(mktemp)"
trap 'rm -f "$log_file"' EXIT

retry_delays=(15 45)
maven_flags=(--batch-mode --no-transfer-progress)

for attempt in 0 1 2; do
  if mvn "${maven_flags[@]}" org.cyclonedx:cyclonedx-maven-plugin:2.9.1:makeBom \
      -DincludeTestScope=true -DoutputFormat=json 2>&1 | tee "$log_file"; then
    test -s target/bom.json
    exit 0
  else
    status=$?
  fi

  if [[ "$attempt" -eq 2 ]] || ! grep -Eq 'status code: 429|429[^[:digit:]]+Too Many Requests' "$log_file"; then
    exit "$status"
  fi

  delay="${retry_delays[$attempt]}"
  printf 'Maven Central rate limited SBOM generation. Retrying in %s seconds.\n' "$delay" >&2
  sleep "$delay"
  maven_flags=(--batch-mode --no-transfer-progress -U)
done
