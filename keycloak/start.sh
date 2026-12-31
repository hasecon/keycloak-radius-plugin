#!/usr/bin/env bash
set -e

. ./kc-version.sh

# The distribution ships no radius.config. For development one is made here, with a random
# shared secret, for RADIUS clients on this machine only. They may use every realm ("*"),
# which suits a development machine; a real configuration lists the realms of each device.
radius_config="${kc_dir}/config/radius.config"
if [ ! -f "$radius_config" ]; then
  secret="$(openssl rand -base64 24)"
  mkdir -p "${kc_dir}/config"
  cat > "$radius_config" <<JSON
{
  "authPort": 1812,
  "accountPort": 1813,
  "useUdpRadius": true,
  "clients": [
    {
      "name": "localhost",
      "addresses": ["127.0.0.1", "::1"],
      "sharedSecret": "$secret",
      "realms": ["*"]
    }
  ],
  "radsec": { "useRadSec": false },
  "coa": { "port": 3799, "useCoA": false }
}
JSON
  chmod 600 "$radius_config"
  echo "Created $radius_config for RADIUS clients on this machine."
  echo "The shared secret is in that file (\"sharedSecret\")."
fi

cd "${kc_dir}"
bin/kc.sh --debug 8190 start-dev --http-port=8090 \
  --spi-theme-static-max-age=-1 --spi-theme-cache-themes=false --spi-theme-cache-templates=false
