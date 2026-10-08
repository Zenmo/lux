#!/bin/bash
# Build (and optionally push) the LUX demo container image.

set -ex

cd "$(dirname "$0")"

source ./git-vars.sh

IMAGE=ghcr.io/zenmo/lux-demo

docker buildx build \
    --file Containerfile \
    --build-arg VITE_CARTO_KEY=$CARTO_KEY \
    --tag "$IMAGE:$TAG" \
    --progress=plain \
    --cache-to type=gha,mode=max,scope=lux-demo \
    --cache-from type=gha,scope=lux-demo \
    "$@" \
    ..
