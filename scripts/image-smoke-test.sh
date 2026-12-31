#!/usr/bin/env bash
# Checks an image built from docker/Dockerfile:
#   1. without radius.config Keycloak must refuse to start;
#   2. with one, a RADIUS login of the example realm must be accepted and a wrong password
#      rejected. FreeRADIUS' radclient is the client.
#
#   scripts/image-smoke-test.sh keycloak-radius-plugin:ci
set -euo pipefail

image="${1:?usage: image-smoke-test.sh <image>}"
radclient_image="freeradius/freeradius-server:3.2.11@sha256:41846934e7c38c17ac43be6a9e66413849a63d76d6457c1683822063f8392219"
repo="$(cd "$(dirname "$0")/.." && pwd)"
work="$(mktemp -d)"
network="krp-smoke-$$"
secret="$(openssl rand -base64 24)"
admin_password="$(openssl rand -base64 18)"

# The log of a container, in a file: "docker logs | grep -q" would fail under pipefail
# when grep stops reading at the first match.
logs() {
  docker logs "$1" > "$work/$1.log" 2>&1 || true
  echo "$work/$1.log"
}

cleanup() {
  docker rm -f "krp-smoke-noconfig-$$" "krp-smoke-kc-$$" >/dev/null 2>&1 || true
  docker network rm "$network" >/dev/null 2>&1 || true
  rm -rf "$work"
}
trap cleanup EXIT

echo "== 1. start without radius.config"
docker run -d --name "krp-smoke-noconfig-$$" \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD="$admin_password" \
  "$image" start-dev >/dev/null
for _ in $(seq 1 90); do
  [ "$(docker inspect -f '{{.State.Running}}' "krp-smoke-noconfig-$$")" = "true" ] || break
  sleep 2
done
if [ "$(docker inspect -f '{{.State.Running}}' "krp-smoke-noconfig-$$")" = "true" ]; then
  echo "FAILED: Keycloak is still running without radius.config" >&2
  exit 1
fi
if [ "$(docker inspect -f '{{.State.ExitCode}}' "krp-smoke-noconfig-$$")" = "0" ]; then
  echo "FAILED: Keycloak ended without an error" >&2
  exit 1
fi
grep -q "radius.config does not exist" "$(logs "krp-smoke-noconfig-$$")" || {
  echo "FAILED: the log does not say that radius.config is missing" >&2
  grep ERROR "$(logs "krp-smoke-noconfig-$$")" | tail -n 20 >&2
  exit 1
}
echo "ok: Keycloak refused to start"

echo "== 2. start with radius.config and log in over RADIUS"
docker network create "$network" >/dev/null
cat > "$work/radius.config" <<JSON
{
  "authPort": 1812,
  "accountPort": 1813,
  "useUdpRadius": true,
  "clients": [
    { "name": "smoke-test", "addresses": ["0.0.0.0/0"], "sharedSecret": "$secret",
      "realms": ["Radius-Realm-example"] }
  ],
  "radsec": { "useRadSec": false },
  "coa": { "port": 3799, "useCoA": false }
}
JSON
chmod 644 "$work/radius.config"
docker create --name "krp-smoke-kc-$$" --network "$network" --network-alias keycloak \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD="$admin_password" \
  "$image" start-dev --import-realm >/dev/null
# copied, not mounted: works the same with a remote Docker daemon
docker cp "$work/radius.config" "krp-smoke-kc-$$:/opt/keycloak/radius-config/radius.config"
mkdir "$work/import"
cp "$repo/docker/config/realm-example.json" "$work/import/"
docker cp "$work/import" "krp-smoke-kc-$$:/opt/keycloak/data/"
docker start "krp-smoke-kc-$$" >/dev/null

for _ in $(seq 1 120); do
  grep -q "Listening on:" "$(logs "krp-smoke-kc-$$")" && break
  [ "$(docker inspect -f '{{.State.Running}}' "krp-smoke-kc-$$")" = "true" ] || break
  sleep 2
done
grep -q "Listening on:" "$(logs "krp-smoke-kc-$$")" || {
  echo "FAILED: Keycloak did not start" >&2
  tail -n 60 "$(logs "krp-smoke-kc-$$")" >&2
  exit 1
}

radclient() {
  docker run --rm --network "$network" --entrypoint sh "$radclient_image" -c \
    "echo 'User-Name=testUser,User-Password=$1' | radclient -x -t 5 -r 2 keycloak:1812 auth '$secret' 2>&1"
}

output="$(radclient testUser || true)"
case "$output" in *"Received Access-Accept"*) ;; *)
  echo "FAILED: the right password was not accepted" >&2
  echo "$output" >&2
  tail -n 40 "$(logs "krp-smoke-kc-$$")" >&2
  exit 1 ;;
esac
echo "ok: Access-Accept for the right password"

output="$(radclient wrong-password || true)"
case "$output" in *"Received Access-Reject"*) ;; *)
  echo "FAILED: a wrong password was not rejected" >&2
  echo "$output" >&2
  exit 1 ;;
esac
echo "ok: Access-Reject for a wrong password"
echo "The image passed."
