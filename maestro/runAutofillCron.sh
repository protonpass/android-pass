#!/bin/bash

set -euo pipefail

export JAVA_HOME=$(/usr/libexec/java_home -v17)
export ANDROID_HOME=/Users/administrator/Library/Android/sdk
export PATH=${PATH}:${ANDROID_HOME}/emulator:${ANDROID_HOME}/cmdline-tools/bin:${ANDROID_HOME}/tools/bin:${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/build-tools/34.0.0
export PATH=${PATH}:/Users/administrator/.rbenv/shims:/opt/homebrew/bin:/opt/homebrew/sbin:/usr/local/bin:/System/Cryptexes/App/usr/bin:/usr/bin:/bin:/usr/sbin:/sbin:/var/run/com.apple.security.cryptexd/codex.system/bootstrap/usr/local/bin:/var/run/com.apple.security.cryptexd/codex.system/bootstrap/usr/bin:/var/run/com.apple.security.cryptexd/codex.system/bootstrap/usr/appleinternal/bin:/Library/Apple/usr/bin:/Users/administrator/.cargo/bin
export PATH=${PATH}:$HOME/.maestro/bin

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" &>/dev/null && pwd)
REPORTS_DIR="${SCRIPT_DIR}/../../autofill-reporter/public/reports"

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

echo "Uploading reports..."
pushd "$REPORTS_DIR" || exit 1
git add -A
git commit -m "ci: Update reports (automatic commit)"
git push
popd || exit 1

echo "Done"
