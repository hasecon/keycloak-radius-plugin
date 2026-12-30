#!/usr/bin/env bash
# Sourced by the other scripts: reads the Keycloak version from the root pom.xml,
# so the version is set in exactly one place.
kc_ver="$(sed -n 's:.*<keycloak\.version>\(.*\)</keycloak\.version>.*:\1:p' ../pom.xml | head -n 1)"
if [ -z "$kc_ver" ]; then
  echo "Could not read keycloak.version from ../pom.xml (run this script from the keycloak/ directory)" >&2
  exit 1
fi
kc_dir="target/keycloak/keycloak-$kc_ver"
