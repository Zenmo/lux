#!/usr/bin/env bash

set -ex

cd "$(dirname "$0")/.."

npm install --include dev
npm run package --workspace frontend
npm run check --workspace demo/frontend
npm run check --workspace frontend
npm run test --workspace frontend
