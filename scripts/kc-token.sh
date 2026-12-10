#!/usr/bin/env bash
# Lab 06 helper: get tokens from the local Keycloak (docker compose) for a seeded test user.
#   scripts/kc-token.sh alice alice            -> prints the access token
#   scripts/kc-token.sh alice alice refresh    -> prints the refresh token
#   scripts/kc-token.sh alice alice json       -> prints the whole token response
set -euo pipefail
user=${1:?username}; pass=${2:?password}; what=${3:-access}
resp=$(curl -sf -X POST http://localhost:8180/realms/commerce/protocol/openid-connect/token \
  -d grant_type=password -d client_id=commerce-cli \
  --data-urlencode "username=$user" --data-urlencode "password=$pass")
case $what in
  access)  echo "$resp" | python3 -c 'import sys,json; print(json.load(sys.stdin)["access_token"])' ;;
  refresh) echo "$resp" | python3 -c 'import sys,json; print(json.load(sys.stdin)["refresh_token"])' ;;
  json)    echo "$resp" ;;
  *) echo "third argument must be access, refresh or json" >&2; exit 1 ;;
esac
