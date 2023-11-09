#!/bin/bash

set -euo pipefail

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" &>/dev/null && pwd)

IP=$(ipconfig getifaddr en0)

echo "Running Chrome tests..."
"$SCRIPT_DIR"/runChromeTests.sh "$IP"

echo "Running Firefox tests..."
"$SCRIPT_DIR"/runFirefoxTests.sh "$IP"

#echo "Running Brave tests..."
#"$SCRIPT_DIR"/runBraveTests.sh "$IP"

echo "Finished running tests."
