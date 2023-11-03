#!/bin/bash

set -euo pipefail

PROJECT_ID="1454"

# Ensure the required environment variable is set
if [ -z "$ANDROID_PASS_ACCESS_TOKEN" ]; then
  echo "ANDROID_PASS_ACCESS_TOKEN is not set."
  exit 1
fi

# Find the latest build job
JOB_ID=$(curl --header "PRIVATE-TOKEN: $ANDROID_PASS_ACCESS_TOKEN" "https://gitlab.protontech.ch/api/v4/projects/$PROJECT_ID/jobs/" | jq '.[] | select(.name == "build:e2e:release") | .id' | head -n 1)
echo "JOB_ID: $JOB_ID"

if [ -z "$JOB_ID" ]; then
  echo "JOB_ID is empty"
  exit 1
fi

# Download the artifact
curl --header "PRIVATE-TOKEN: $ANDROID_PASS_ACCESS_TOKEN" "https://gitlab.protontech.ch/api/v4/projects/$PROJECT_ID/jobs/$JOB_ID/artifacts" --output artifact.zip

# Unzip the artifact
echo y | unzip -j artifact.zip
rm artifact.zip

echo "Artifact downloaded and unzipped successfully."
