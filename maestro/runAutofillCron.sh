#!/bin/bash

set -euo pipefail

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" &>/dev/null && pwd)

docker stop pass-fathom || true

echo "Starting docker container..."
docker run -d --rm --name pass-fathom -p 7890:80 gitlab.protontech.ch:4567/web-team/pass/protonpass-fathom:latest

echo "Starting emulator..."
maestro start-device --os-version=31 --platform=android

echo "Setting up device..."
"$SCRIPT_DIR"/setupDevice.sh arm --skip-build --skip-chrome-installation

echo "Running autofill tests..."
"$SCRIPT_DIR"/runTests.sh || true

echo "Stopping docker container..."
docker stop pass-fathom || true

# Stop all running emulators
adb devices | grep emulator | cut -f1 | while read line; do adb -s $line emu kill; done

echo "Processing reports..."
"$SCRIPT_DIR"/processReports.sh
