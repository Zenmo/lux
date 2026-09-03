#!/bin/bash
# This script is for use outside of GitHub Actions.
#
# Deploy the current branch to main.demo.lux.energy as if it were the main branch: build + push the
# image, generate the Quadlet and Kubernetes files, and restart the service on the Podman host.

set -ex
cd "$(dirname "$0")"

source ./git-vars.sh

export ENVIRONMENT=main
export DOMAIN=main.demo.lux.energy
export TAG=main-$VERSION
export SSH_HOST=${SSH_HOST:-testpods.zenmo.com}

./build.sh --push
./quadlets/deploy.sh
