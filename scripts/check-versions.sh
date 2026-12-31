#!/usr/bin/env bash
# The Keycloak version is set once, in the root pom.xml. This script fails when another
# file names a different one.
#
#   scripts/check-versions.sh                      # consistency
#   scripts/check-versions.sh --release v2.0.0-26.8.4   # and: does this tag match the source?
#
# A version that is not a SNAPSHOT also needs its release notes, docs/release/<version>.md.
set -euo pipefail

cd "$(dirname "$0")/.."

property() {
  sed -n "s:.*<$1>\(.*\)</$1>.*:\1:p" pom.xml | head -n 1
}

keycloak="$(property keycloak.version)"
plugin="$(sed -n 's:.*<version>\(.*\)</version>.*:\1:p' pom.xml | head -n 1)"
failed=0

fail() {
  echo "check-versions: $*" >&2
  failed=1
}

[ -n "$keycloak" ] || fail "no <keycloak.version> in pom.xml"

# the image the release is built on
grep -q "^ARG KEYCLOAK_IMAGE=quay.io/keycloak/keycloak:${keycloak}@sha256:[0-9a-f]\{64\}$" docker/Dockerfile \
  || fail "docker/Dockerfile does not pin quay.io/keycloak/keycloak:${keycloak} by digest"

# no other Keycloak image tag or release download anywhere in the documentation and examples
others="$(grep -rnoE 'quay\.io/keycloak/keycloak:[0-9]+\.[0-9]+\.[0-9]+|keycloak-[0-9]+\.[0-9]+\.[0-9]+\.zip' \
    --include='*.md' --include='*.yaml' --include='*.yml' --include='Dockerfile' --include='*.sh' \
    --exclude-dir=node_modules --exclude-dir=target --exclude-dir=.git . \
  | grep -v "keycloak:${keycloak}$" | grep -v "keycloak-${keycloak}\.zip$" || true)"
[ -z "$others" ] || fail "another Keycloak version than ${keycloak} is named in:
$others"

# every module carries the version of the root
modules="$(grep -L "<version>${plugin}</version>" keycloak-plugins/pom.xml keycloak-plugins/*/pom.xml keycloak/pom.xml || true)"
[ -z "$modules" ] || fail "these POMs do not carry version ${plugin}:
$modules"

if [ "${1:-}" = "--release" ]; then
  tag="${2:?usage: check-versions.sh --release v<plugin>-<keycloak>}"
  [ "$tag" = "v${plugin}-${keycloak}" ] \
    || fail "tag ${tag} does not match the source, which is v${plugin}-${keycloak}"
  case "$plugin" in
    *-SNAPSHOT) fail "a release cannot be made from a SNAPSHOT version (${plugin})" ;;
  esac
fi

# a version that can be released has the text of its GitHub release
case "$plugin" in
  *-SNAPSHOT) ;;
  *) [ -s "docs/release/${plugin}.md" ] \
       || fail "no release notes: docs/release/${plugin}.md is missing or empty" ;;
esac

[ "$failed" -eq 0 ] || exit 1
echo "Keycloak ${keycloak}, plugin ${plugin}: consistent"
