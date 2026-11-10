LUX Compose
===

This directory contains service definitions and helper scripts to run the LUX demo containerized on your PC.

The service definitions can be run using Docker or Podman. The scripts and instructions assume Podman.

Prerequisites for Windows
---

1. Install Windows Subsystem for Linux (WSL)
    - Run as administrator: `wsl --install`
    - Update if you haven't done so in a while: `wsl --update`. Older versions will cause issues.
2. Install Podman Desktop
    - Run `winget install RedHat.Podman-Desktop`
    - Or download and install from https://podman-desktop.io/
3. Reboot
4. Setup Podman
    - In Podman Desktop: click containers and follow the instructions until you can start the demo container quay.io/podman/hello. Choose "machine with root privileges". Open the logs of the demo container and watch for the ASCII art of seals to verify that it worked.
    - Alternatively, run the commands:
      ```
      podman machine init --rootful
      podman machine start
      podman run quay.io/podman/hello
      ```

Predefined scripts
---

`up-prod`
: Start the production image and open the browser. A single webserver serves the simulation api and frontend code. This takes longer to rebuild after code changes.

`start`
: Start development containers and open the browser. The frontend has hot reloading, however the simulation engine must be restarted manually after code changes. To do this, run the script again.

`stop`
: stop all running containers.

`restart-engine`
: Compile and restart the engine server without recreating the container. This should be a bit faster than a full restart. 

### Closing windows

You can close the script window when the browser opens or container logs start showing. The containers will continue running in the background.

### Intellij integration

This repository comes with a run configuration of the `start` script so the model can be started from Intellij.

It also comes with a compose configuration. A few manual steps are required to set up Podman in Intellij for the first time.

Troubleshooting
---

A correctly running dev setup looks like this in Podman desktop:

![](./podman-desktop.jpg)

Errors originating from Podman itself: check that you have recent versions of all prerequisites and ensure the Podman machine is running. Check for details in Podman desktop.

Errors originating from the application: check the container logs in Podman desktop.

Future improvements
---

- Hot reloading of the backend
- Devcontainer setup
