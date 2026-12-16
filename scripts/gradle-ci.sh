#!/usr/bin/env bash
# Csak igazolt átmeneti HTTP-hiba esetén próbálkozunk újra.
set -euo pipefail
log="$(mktemp)"
trap 'rm -f "$log"' EXIT
for attempt in 1 2 3; do
    set +e
    ./gradlew --no-daemon "$@" 2>&1 | tee "$log"
    result=${PIPESTATUS[0]}
    set -e
    if [[ "$result" -eq 0 ]]; then exit 0; fi
    if [[ "$attempt" -eq 3 ]] || ! grep -Eq 'Received status code (429|502|503|504) from server' "$log"; then
        exit "$result"
    fi
    echo "Átmeneti csomagtárhiba; következő próbálkozás."
    sleep "$((attempt * 30))"
done
