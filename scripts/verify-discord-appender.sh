#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
[[ -f target/logging-profile-demo.jar ]] || { echo 'Run mvn clean package first' >&2; exit 1; }
exec python3 scripts/local-verification.py
