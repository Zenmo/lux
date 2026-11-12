#!/bin/bash
# Build (and optionally push) the LUX demo container image.

set -ex

cd "$(dirname "$0")"

source ./git-vars.sh

IMAGE=ghcr.io/zenmo/lux-demo

# Buildah mounts an overlay filesystem over the build context inside $TMPDIR (default /var/tmp).
# When running Podman inside a container whose root filesystem is already overlayfs, Linux rejects
# mounting an overlay upperdir/workdir on top of another overlayfs with EINVAL. Pointing TMPDIR to
# the container storage volume (which is an ext4 bind mount) allows nested Podman builds to succeed.
if [[ -z "${TMPDIR:-}" ]] && [[ "$(df --output=fstype /var/tmp | tail --lines=1)" == "overlay" ]]; then
    export TMPDIR="${HOME}/.local/share/containers/tmp"
    mkdir --parents "${TMPDIR}"
fi

if command -v docker >/dev/null 2>&1; then
    docker buildx build \
        --file Containerfile \
        --build-arg VITE_CARTO_KEY="${CARTO_KEY:-}" \
        --tag "$IMAGE:$TAG" \
        --tag "$IMAGE:latest" \
        --progress=plain \
        --cache-to type=gha,mode=max,scope=lux-demo \
        --cache-from type=gha,scope=lux-demo \
        "$@" \
        ..
else
    podman build \
        --file Containerfile \
        --build-arg VITE_CARTO_KEY="${CARTO_KEY:-}" \
        --tag "$IMAGE:$TAG" \
        --tag "$IMAGE:latest" \
        --tag "localhost/lux-demo:latest" \
        "$@" \
        ..
fi
