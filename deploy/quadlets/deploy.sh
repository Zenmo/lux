#!/bin/bash
# Generate the Quadlet .kube + Kubernetes YAML for one environment, copy them to the Podman host,
# and restart the service.

set -ex
cd "$(dirname "$0")"

source ../git-vars.sh
export TAG

OUTPUT_DIR=lux-demo-$ENVIRONMENT
mkdir -p "$OUTPUT_DIR"

# Prepare the Quadlet + Kubernetes files, substituting ENVIRONMENT/DOMAIN/TAG.
for filename in lux-demo.kube lux-demo.yaml; do
    newfilename=${filename%.*}-$ENVIRONMENT.${filename##*.}
    envsubst < "$filename" > "$OUTPUT_DIR/$newfilename"
done

# Copy files to the Podman host
scp -r "$OUTPUT_DIR" root@"$SSH_HOST":/etc/containers/systemd/

# Restart the service generated from the .kube file
ssh root@"$SSH_HOST" "\
    systemctl daemon-reload \
    && systemctl restart lux-demo-$ENVIRONMENT"
