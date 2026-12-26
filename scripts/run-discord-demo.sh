#!/usr/bin/env bash
# Run interactively in a private local terminal. Never enable shell tracing.
set -euo pipefail
set +x
cd "$(dirname "$0")/.."
[[ -t 0 && -t 1 ]] || { echo 'Run in a private interactive terminal.' >&2; exit 1; }
[[ -f target/logging-profile-demo.jar ]] || { echo 'Run mvn clean package first.' >&2; exit 1; }
read -r appport mgmtport < <(python3 - <<'PY'
import socket
s=[socket.socket(),socket.socket()]
for x in s:x.bind(('127.0.0.1',0))
print(*(x.getsockname()[1] for x in s))
for x in s:x.close()
PY
)
read -r -s -p 'Dedicated Discord webhook URL (hidden): ' DISCORD_WEBHOOK_URL </dev/tty
printf '\n'
case "$DISCORD_WEBHOOK_URL" in
  https://discord.com/api/webhooks/*|https://discordapp.com/api/webhooks/*) ;;
  *) unset DISCORD_WEBHOOK_URL; echo 'Invalid Discord webhook URL.' >&2; exit 1;;
esac
unset DISCORD_WEBHOOK_CONNECT_TIMEOUT_MS DISCORD_WEBHOOK_REQUEST_TIMEOUT_MS
work=$(mktemp -d); chmod 700 "$work"; pid=''
export DISCORD_WEBHOOK_URL DISCORD_ALERTS_ENABLED=true DISCORD_WEBHOOK_TEST_MODE=false DISCORD_DEMO_LOGGER_ONLY=true
cleanup() { if [[ -n "$pid" ]]; then kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; fi; unset DISCORD_WEBHOOK_URL DISCORD_ALERTS_ENABLED DISCORD_WEBHOOK_TEST_MODE DISCORD_DEMO_LOGGER_ONLY; rm -rf "$work"; }
trap cleanup EXIT INT TERM
java -jar target/logging-profile-demo.jar --spring.profiles.active=prod --server.port="$appport" --management.server.port="$mgmtport" --demo.startup-probe.enabled=false --demo.rotation.log-dir="$work/logs" > "$work/console" 2>&1 & pid=$!
unset DISCORD_WEBHOOK_URL DISCORD_ALERTS_ENABLED DISCORD_WEBHOOK_TEST_MODE DISCORD_DEMO_LOGGER_ONLY
for i in {1..60}; do
  curl -fsS "http://127.0.0.1:$mgmtport/actuator/health" >/dev/null 2>&1 && break
  kill -0 "$pid" 2>/dev/null || { echo 'Application failed to start; no notification intentionally sent.' >&2; exit 1; }
  sleep 1
done
identity=$(curl -fsS "http://127.0.0.1:$appport/api/verification/instance")
[[ "$(printf '%s' "$identity" | python3 -c 'import sys,json;print(json.load(sys.stdin)["pid"])')" == "$pid" ]] || exit 1
if ! grep -q 'Discord notifications enabled' "$work/console"; then echo 'Appender unavailable; no notification intentionally sent.' >&2; exit 1; fi
# Exactly one controlled ERROR event; no retries.
status=$(curl -sS -o /dev/null -w '%{http_code}' -X POST "http://127.0.0.1:$appport/api/notifications/test/error")
[[ "$status" == 200 ]] || { echo 'Probe request failed; inspect the dedicated app locally.' >&2; exit 1; }
for i in {1..120}; do
  if grep -q 'Discord delivery accepted: HTTP ' "$work/console"; then
    line=$(grep 'Discord delivery accepted: HTTP ' "$work/console" | tail -1)
    code=${line##*HTTP }
    printf 'Real Discord webhook HTTP status: %s\n' "$code" | tee docs/evidence/real-discord-delivery-status.txt
    printf 'Check the dedicated Discord test channel for one red ERROR embed containing Lỗi DB.\n'
    printf 'Capture only that notification, without unrelated messages or webhook settings.\n'
    exit 0
  fi
  if grep -q 'Discord delivery failed:' "$work/console"; then
    printf 'Real Discord delivery failed (sanitized diagnostic); inspect the local app status.\n' | tee docs/evidence/real-discord-delivery-status.txt
    exit 1
  fi
  sleep .1
done
printf 'Real Discord delivery outcome not confirmed within the wait period.\n' | tee docs/evidence/real-discord-delivery-status.txt
exit 1
