#!/usr/bin/env bash

set -e

cd -- "$(dirname -- "${BASH_SOURCE[0]}")"

# The UI is published on LUX_FRONTEND_PORT from .env
source .env

podman compose --file compose.yaml \
    up --wait --force-recreate \
    engine-dev ui-dev

xdg-open "http://localhost:$LUX_FRONTEND_PORT"

podman compose logs --follow engine-dev ui-dev
